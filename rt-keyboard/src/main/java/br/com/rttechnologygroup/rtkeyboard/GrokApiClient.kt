package br.com.rttechnologygroup.rtkeyboard

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import org.json.JSONObject
import java.io.DataOutputStream
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/** Cliente nativo xAI. A chave é cifrada por uma chave não exportável do Android Keystore. */
object GrokApiClient {
    private const val PREFS = "rt_grok_secure"
    private const val KEY_ALIAS = "rt_keyboard_grok_api_key_v1"
    private const val BASE_URL = "https://api.x.ai/v1"

    fun hasKey(context: Context): Boolean = !readKey(context).isNullOrBlank()

    fun saveKey(context: Context, apiKey: String) {
        require(apiKey.length >= 20) {
            "A chave informada está muito curta. Confira se você copiou a chave completa do Console xAI."
        }
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, getSecretKey())
        val encrypted = cipher.doFinal(apiKey.toByteArray(Charsets.UTF_8))
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putString("encrypted_key", Base64.encodeToString(cipher.iv + encrypted, Base64.NO_WRAP))
            .apply()
    }

    fun clearKey(context: Context) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().remove("encrypted_key").apply()
        try {
            KeyStore.getInstance("AndroidKeyStore").apply { load(null) }.deleteEntry(KEY_ALIAS)
        } catch (_: Exception) {}
    }

    private fun readKey(context: Context): String? {
        return try {
            val encoded = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .getString("encrypted_key", null) ?: return null
            val packed = Base64.decode(encoded, Base64.NO_WRAP)
            require(packed.size > 12)
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, getSecretKey(),
                GCMParameterSpec(128, packed.copyOfRange(0, 12)))
            String(cipher.doFinal(packed.copyOfRange(12, packed.size)), Charsets.UTF_8)
        } catch (_: Exception) { null }
    }

    private fun getSecretKey(): SecretKey {
        val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (store.getKey(KEY_ALIAS, null) as? SecretKey)?.let { return it }
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        generator.init(KeyGenParameterSpec.Builder(
            KEY_ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        ).setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setRandomizedEncryptionRequired(true).build())
        return generator.generateKey()
    }

    fun testSavedConnection(context: Context): String {
        val apiKey = readKey(context)
            ?: throw IllegalStateException("Nenhuma chave Grok foi salva neste aparelho.")
        return testConnection(apiKey)
    }

    fun testConnection(apiKey: String): String {
        val payload = JSONObject()
            .put("model", "grok-4.7")
            .put("input", "Responda somente: conexão RT Keyboard estabelecida.")
            .put("store", false)
        val (status, body) = requestJson("$BASE_URL/responses", apiKey, payload.toString())
        if (status !in 200..299) throw IllegalStateException(apiError(status, body))
        val json = JSONObject(body)
        if (json.optString("status") != "completed") {
            throw IllegalStateException("A API recebeu a chave, mas não concluiu o teste. Status: ${json.optString("status", "desconhecido")}.")
        }
        return "Conexão confirmada com a API Grok."
    }

    fun transcribeAudio(context: Context, audioFile: File): String {
        val apiKey = readKey(context)
            ?: throw IllegalStateException("Configure sua chave de API Grok nas configurações do RT Keyboard.")
        val boundary = "RTGrok-${System.currentTimeMillis()}"
        val connection = (URL("$BASE_URL/stt").openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = 20000
            readTimeout = 60000
            doOutput = true
            useCaches = false
            setRequestProperty("Authorization", "Bearer $apiKey")
            setRequestProperty("Content-Type", "multipart/form-data; boundary=$boundary")
            setRequestProperty("Accept", "application/json")
        }
        try {
            DataOutputStream(connection.outputStream).use { out ->
                fun field(name: String, value: String) {
                    out.writeBytes("--$boundary\r\n")
                    out.writeBytes("Content-Disposition: form-data; name=\"$name\"\r\n\r\n")
                    out.write(value.toByteArray(Charsets.UTF_8))
                    out.writeBytes("\r\n")
                }
                field("model", "grok-voice-transcribe-2.0")
                field("language", "pt")
                field("format", "true")
                out.writeBytes("--$boundary\r\n")
                out.writeBytes("Content-Disposition: form-data; name=\"file\"; filename=\"rt-dictation.m4a\"\r\n")
                out.writeBytes("Content-Type: audio/mp4\r\n\r\n")
                audioFile.inputStream().use { it.copyTo(out) }
                out.writeBytes("\r\n--$boundary--\r\n")
                out.flush()
            }
            val status = connection.responseCode
            val body = (if (status in 200..299) connection.inputStream else connection.errorStream)
                ?.bufferedReader()?.use { it.readText() }.orEmpty()
            if (status !in 200..299) throw IllegalStateException(apiError(status, body))
            val transcript = JSONObject(body).optString("text").trim()
            if (transcript.isBlank()) throw IllegalStateException("O Grok não encontrou fala nesse áudio. Tente novamente.")
            return transcript
        } finally {
            connection.disconnect()
            audioFile.delete()
        }
    }

    private fun requestJson(url: String, apiKey: String, payload: String): Pair<Int, String> {
        val connection = (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = 15000
            readTimeout = 30000
            doOutput = true
            setRequestProperty("Authorization", "Bearer $apiKey")
            setRequestProperty("Content-Type", "application/json; charset=utf-8")
            setRequestProperty("Accept", "application/json")
        }
        return try {
            connection.outputStream.use { it.write(payload.toByteArray(Charsets.UTF_8)) }
            val status = connection.responseCode
            val body = (if (status in 200..299) connection.inputStream else connection.errorStream)
                ?.bufferedReader()?.use { it.readText() }.orEmpty()
            status to body
        } finally { connection.disconnect() }
    }

    private fun apiError(status: Int, body: String): String {
        val detail = try {
            val json = JSONObject(body)
            json.optJSONObject("error")?.optString("message")
                ?: json.optString("message").takeIf { it.isNotBlank() }
                ?: json.optString("detail").takeIf { it.isNotBlank() }
        } catch (_: Exception) { null }
        return when (status) {
            401 -> "A xAI recusou a chave. Confira se ela está correta e ativa."
            402 -> "A conta xAI não tem créditos ou faturamento habilitado."
            429 -> "Limite de uso da API atingido. Confira os limites da sua conta."
            else -> "Falha na API Grok (HTTP $status).${detail?.let { " $it" } ?: ""}"
        }
    }
}
