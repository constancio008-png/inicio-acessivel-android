package br.com.rttechnologygroup.rtkeyboard

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import com.nimbusds.jose.JWSVerifier
import com.nimbusds.jose.crypto.ECDSAVerifier
import com.nimbusds.jose.crypto.RSASSAVerifier
import com.nimbusds.jose.jwk.ECKey
import com.nimbusds.jose.jwk.JWKSet
import com.nimbusds.jose.jwk.RSAKey
import com.nimbusds.jwt.SignedJWT
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.InetAddress
import java.net.ServerSocket
import java.net.URL
import java.net.URLEncoder
import java.security.KeyStore
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Date
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Open-source Sign in with ChatGPT flow for RT Keyboard.
 * Uses the documented loopback callback; no public domain or client secret is needed.
 */
object OpenAICodexAuth {
    private const val PREFS = "rt_codex_secure"
    private const val KEY_ALIAS = "rt_codex_credentials_v1"
    private const val HOST_KEY_ALIAS = "rt_codex_host_identity_v1"
    private const val REDIRECT_URI = "http://127.0.0.1:1455/auth/callback"
    private const val AUTH_ENDPOINT = "https://auth.openai.com/api/accounts/authorize"
    private const val TOKEN_ENDPOINT = "https://auth.openai.com/api/accounts/oauth/token"
    private const val RESOURCE = "https://api.openai.com/v1"
    private const val SCOPES = "openid profile email offline_access resource.invoke chatgpt.tokens.use.direct"

    data class Result(val email: String, val scopes: String, val clientId: String)

    fun authorize(context: Context, openBrowser: (String) -> Unit): Result {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val hostId = getOrCreateHostId(prefs)
        val previous = readEncrypted(context)
        val previousClientId = prefs.getString("registered_client_id", null)
            ?.takeIf { it.isNotBlank() }
            ?: previous?.optString("client_id").orEmpty().takeIf { it.isNotBlank() }
        val verifier = randomUrlSafe(32)
        val challenge = Base64.encodeToString(
            MessageDigest.getInstance("SHA-256").digest(verifier.toByteArray(Charsets.US_ASCII)),
            Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING
        )
        val state = randomUrlSafe(32)
        val nonce = randomUrlSafe(32)

        val server = ServerSocket(1455, 1, InetAddress.getByName("127.0.0.1"))
        server.soTimeout = 180_000
        try {
            val authBuilder = android.net.Uri.parse(AUTH_ENDPOINT).buildUpon()
                .appendQueryParameter("client_id", previousClientId ?: "dynamic_agent_client")
                .appendQueryParameter("ext_agent_host_id", hostId)
            if (previousClientId == null) {
                authBuilder.appendQueryParameter("agent_name_hint", "RT Keyboard")
            } else {
                previous?.optString("id_token")?.takeIf { it.isNotBlank() }?.let {
                    authBuilder.appendQueryParameter("id_token_hint", it)
                }
                previous?.optString("email")?.takeIf { it.isNotBlank() }?.let {
                    authBuilder.appendQueryParameter("login_hint", it)
                }
            }
            val authUri = authBuilder
                .appendQueryParameter("response_type", "code")
                .appendQueryParameter("redirect_uri", REDIRECT_URI)
                .appendQueryParameter("scope", SCOPES)
                .appendQueryParameter("resource", RESOURCE)
                .appendQueryParameter("state", state)
                .appendQueryParameter("nonce", nonce)
                .appendQueryParameter("code_challenge_method", "S256")
                .appendQueryParameter("code_challenge", challenge)
                .build().toString()

            openBrowser(authUri)
            val callback = receiveCallback(server)
            if (callback.getQueryParameter("state") != state) {
                throw IllegalStateException("A validação de segurança state falhou.")
            }
            val oauthError = callback.getQueryParameter("error")
            if (!oauthError.isNullOrBlank()) {
                throw IllegalStateException(
                    if (oauthError == "access_denied") "A autorização foi cancelada ou negada."
                    else "A OpenAI retornou um erro de autorização: $oauthError"
                )
            }
            val code = callback.getQueryParameter("code")
                ?: throw IllegalStateException("A resposta de autorização não trouxe o código.")
            val returnedClientId = callback.getQueryParameter("client_id")
            val clientId = previousClientId ?: returnedClientId
                ?: throw IllegalStateException("A OpenAI não retornou o identificador do cliente registrado.")
            if (previousClientId != null && returnedClientId != null && returnedClientId != previousClientId) {
                throw IllegalStateException("A OpenAI retornou um identificador de cliente diferente do cadastro selecionado.")
            }
            // Preserve the issued registration before exchanging the one-time code.
            // If the code expires or the exchange fails, the next attempt must reuse this client ID.
            prefs.edit().putString("registered_client_id", clientId).commit()

            val tokens = exchangeCode(clientId, code, verifier)
            val grantedScopes = tokens.optString("scope")
            if (!grantedScopes.split(" ").contains("chatgpt.tokens.use.direct")) {
                throw IllegalStateException("A conta autorizou o login, mas não concedeu a permissão de uso do plano ChatGPT.")
            }
            val idToken = tokens.optString("id_token")
            if (idToken.isBlank()) throw IllegalStateException("A resposta não trouxe o ID token.")
            val identity = validateIdToken(idToken, clientId, nonce)

            val credential = JSONObject().apply {
                put("client_id", clientId)
                put("email", identity.first)
                put("subject", identity.second)
                put("id_token", idToken)
                put("access_token", tokens.getString("access_token"))
                put("refresh_token", tokens.getString("refresh_token"))
                put("token_type", tokens.optString("token_type", "Bearer"))
                put("scope", grantedScopes)
                put("expires_at", System.currentTimeMillis() + tokens.optLong("expires_in", 3600L) * 1000L)
                put("ext_agent_host_id", hostId)
            }
            saveEncrypted(context, credential)
            return Result(identity.first, grantedScopes, clientId)
        } finally {
            try { server.close() } catch (_: Exception) {}
        }
    }

    fun status(context: Context): String? {
        val data = readEncrypted(context) ?: return null
        val email = data.optString("email", "Conta conectada")
        val expiresAt = data.optLong("expires_at", 0L)
        val state = if (expiresAt > System.currentTimeMillis()) "Sessão salva" else "Token expirado; será necessário renovar"
        return "$email\n$state\nPermissão do plano: " +
            if (data.optString("scope").split(" ").contains("chatgpt.tokens.use.direct")) "concedida" else "não concedida"
    }

    fun disconnect(context: Context) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .remove("credential_iv").remove("credential_data").apply()
        try {
            val keyStore = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
            keyStore.deleteEntry(KEY_ALIAS)
        } catch (_: Exception) {}
    }

    private fun receiveCallback(server: ServerSocket): android.net.Uri {
        server.use { listener ->
            while (true) {
                val socket = listener.accept()
                socket.use { client ->
                    client.soTimeout = 15000
                    val reader = BufferedReader(InputStreamReader(client.getInputStream(), Charsets.US_ASCII))
                    val request = reader.readLine() ?: return@use
                    while (true) {
                        val header = reader.readLine() ?: break
                        if (header.isEmpty()) break
                    }
                    val parts = request.split(" ")
                    val target = parts.getOrNull(1) ?: "/"
                    val validCallback = target == "/auth/callback" || target.startsWith("/auth/callback?")
                    val response = if (validCallback) {
                        """<!doctype html><html lang="pt-BR"><head><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1"><title>RT Connect</title></head><body><main><h1>Autorização recebida</h1><p>O RT Keyboard recebeu o retorno da OpenAI e está concluindo a conexão.</p><p>Se o aplicativo não abrir automaticamente, use o botão abaixo.</p><p><a href="rtkeyboard://oauth/return">Voltar ao RT Keyboard</a></p></main><script>setTimeout(function(){window.location.href='rtkeyboard://oauth/return';},350);</script></body></html>"""
                    } else {
                        """<!doctype html><html lang="pt-BR"><meta charset="utf-8"><title>RT Connect</title><body><p>RT Connect está aguardando o retorno de autorização.</p></body></html>"""
                    }
                    val bytes = response.toByteArray(Charsets.UTF_8)
                    val status = if (validCallback) "200 OK" else "404 Not Found"
                    val output = client.getOutputStream()
                    output.write(("HTTP/1.1 $status\r\nContent-Type: text/html; charset=utf-8\r\nCache-Control: no-store\r\nContent-Length: ${bytes.size}\r\nConnection: close\r\n\r\n").toByteArray(Charsets.US_ASCII))
                    output.write(bytes)
                    output.flush()
                    if (validCallback) return android.net.Uri.parse("http://127.0.0.1$target")
                }
            }
        }
    }

    private fun exchangeCode(clientId: String, code: String, verifier: String): JSONObject {
        val fields = linkedMapOf(
            "grant_type" to "authorization_code",
            "client_id" to clientId,
            "code" to code,
            "code_verifier" to verifier,
            "redirect_uri" to REDIRECT_URI,
            "resource" to RESOURCE
        )
        return postForm(TOKEN_ENDPOINT, fields)
    }

    private fun postForm(endpoint: String, fields: Map<String, String>): JSONObject {
        val body = fields.entries.joinToString("&") {
            "${enc(it.key)}=${enc(it.value)}"
        }.toByteArray(Charsets.UTF_8)
        val connection = (URL(endpoint).openConnection() as HttpURLConnection).apply {
            connectTimeout = 20000
            readTimeout = 20000
            requestMethod = "POST"
            doOutput = true
            setRequestProperty("Content-Type", "application/x-www-form-urlencoded")
            setRequestProperty("Accept", "application/json")
        }
        try {
            connection.outputStream.use { it.write(body) }
            val stream = if (connection.responseCode in 200..299) connection.inputStream else connection.errorStream
            val text = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
            if (connection.responseCode !in 200..299) {
                val errorBody = try { JSONObject(text) } catch (_: Exception) { JSONObject() }
                val errorCode = errorBody.optString("error")
                val errorDescription = errorBody.optString("error_description")
                val status = connection.responseCode
                val detail = if (errorCode == "invalid_grant") {
                    "invalid_grant (HTTP $status): ${errorDescription.ifBlank { "o código expirou, já foi utilizado ou não corresponde ao verificador desta tentativa" }}. Inicie uma nova autorização; o cadastro da aplicação será reutilizado."
                } else {
                    "${errorDescription.ifBlank { errorCode.ifBlank { "Erro HTTP" } }} (HTTP $status)"
                }
                throw IllegalStateException("Falha na autorização OpenAI: $detail")
            }
            return JSONObject(text)
        } finally {
            connection.disconnect()
        }
    }

    private fun validateIdToken(idToken: String, expectedClientId: String, expectedNonce: String): Pair<String, String> {
        val discovery = JSONObject(URL("https://auth.openai.com/.well-known/openid-configuration")
            .readText())
        val issuer = discovery.getString("issuer")
        val jwksUrl = discovery.getString("jwks_uri")
        val jwt = SignedJWT.parse(idToken)
        val jwks = JWKSet.load(URL(jwksUrl))
        val jwk = jwks.getKeyByKeyId(jwt.header.keyID)
            ?: throw IllegalStateException("A chave de assinatura do ID token não foi encontrada.")
        val verifier: JWSVerifier = when (jwk) {
            is RSAKey -> RSASSAVerifier(jwk.toRSAPublicKey())
            is ECKey -> ECDSAVerifier(jwk.toECPublicKey())
            else -> throw IllegalStateException("Algoritmo de assinatura do ID token não suportado.")
        }
        if (!jwt.verify(verifier)) throw IllegalStateException("Assinatura do ID token inválida.")
        val claims = jwt.jwtClaimsSet
        if (claims.issuer != issuer) throw IllegalStateException("Emissor do ID token inválido.")
        if (!claims.audience.contains(expectedClientId)) throw IllegalStateException("Destinatário do ID token inválido.")
        if (claims.expirationTime == null || claims.expirationTime.before(Date())) {
            throw IllegalStateException("O ID token expirou.")
        }
        if (claims.getStringClaim("nonce") != expectedNonce) throw IllegalStateException("Nonce do ID token não corresponde à tentativa.")
        val subject = claims.subject ?: throw IllegalStateException("Identidade da conta ausente.")
        val email = claims.getStringClaim("email") ?: "Conta ChatGPT conectada"
        return email to subject
    }

    private fun saveEncrypted(context: Context, data: JSONObject) {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKey())
        val encrypted = cipher.doFinal(data.toString().toByteArray(Charsets.UTF_8))
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putString("credential_iv", Base64.encodeToString(cipher.iv, Base64.NO_WRAP))
            .putString("credential_data", Base64.encodeToString(encrypted, Base64.NO_WRAP))
            .apply()
    }

    private fun readEncrypted(context: Context): JSONObject? {
        return try {
            val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            val iv = Base64.decode(prefs.getString("credential_iv", null), Base64.NO_WRAP)
            val data = Base64.decode(prefs.getString("credential_data", null), Base64.NO_WRAP)
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, getOrCreateKey(), GCMParameterSpec(128, iv))
            JSONObject(String(cipher.doFinal(data), Charsets.UTF_8))
        } catch (_: Exception) { null }
    }

    private fun getOrCreateKey(): SecretKey {
        val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        val existing = store.getKey(KEY_ALIAS, null) as? SecretKey
        if (existing != null) return existing
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        generator.init(KeyGenParameterSpec.Builder(
            KEY_ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        ).setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setRandomizedEncryptionRequired(true).build())
        return generator.generateKey()
    }


    /**
     * Create a stable host identifier from an Android Keystore P-256 public key.
     * RFC 7638 canonical EC JWK thumbprint, encoded as the RFC 9278 URI form.
     */
    private fun getOrCreateHostId(prefs: android.content.SharedPreferences): String {
        prefs.getString("host_id", null)?.takeIf {
            it.startsWith("urn:ietf:params:oauth:jwk-thumbprint:sha-256:")
        }?.let { return it }

        val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        if (!store.containsAlias(HOST_KEY_ALIAS)) {
            val generator = java.security.KeyPairGenerator.getInstance("EC", "AndroidKeyStore")
            generator.initialize(
                KeyGenParameterSpec.Builder(
                    HOST_KEY_ALIAS,
                    KeyProperties.PURPOSE_SIGN or KeyProperties.PURPOSE_VERIFY
                )
                    .setAlgorithmParameterSpec(java.security.spec.ECGenParameterSpec("secp256r1"))
                    .setDigests(KeyProperties.DIGEST_SHA256)
                    .build()
            )
            generator.generateKeyPair()
        }
        val publicKey = store.getCertificate(HOST_KEY_ALIAS).publicKey as java.security.interfaces.ECPublicKey
        val x = base64Url(fixedUnsigned(publicKey.w.affineX, 32))
        val y = base64Url(fixedUnsigned(publicKey.w.affineY, 32))
        val canonicalJwk = """{"crv":"P-256","kty":"EC","x":"$x","y":"$y"}"""
        val thumbprint = base64Url(
            MessageDigest.getInstance("SHA-256").digest(canonicalJwk.toByteArray(Charsets.UTF_8))
        )
        val hostId = "urn:ietf:params:oauth:jwk-thumbprint:sha-256:$thumbprint"
        prefs.edit().putString("host_id", hostId).apply()
        return hostId
    }

    private fun fixedUnsigned(value: java.math.BigInteger, size: Int): ByteArray {
        val raw = value.toByteArray()
        val unsigned = if (raw.size == size + 1 && raw[0] == 0.toByte()) raw.copyOfRange(1, raw.size) else raw
        require(unsigned.size <= size) { "Coordenada EC inválida para o identificador do host." }
        return ByteArray(size - unsigned.size) + unsigned
    }

    private fun base64Url(bytes: ByteArray): String =
        Base64.encodeToString(bytes, Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING)

    private fun randomUrlSafe(size: Int): String {
        val bytes = ByteArray(size)
        SecureRandom().nextBytes(bytes)
        return Base64.encodeToString(bytes, Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING)
    }

    private fun enc(value: String) = URLEncoder.encode(value, "UTF-8")
}
