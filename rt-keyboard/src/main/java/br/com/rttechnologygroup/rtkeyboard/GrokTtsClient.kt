package br.com.rttechnologygroup.rtkeyboard

import android.content.Context
import android.util.Base64
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

object GrokTtsClient {
    fun test(context: Context): String {
        val key = RTTTSKeyStore.read(context) ?: error("Cadastre sua chave xAI primeiro.")
        val c = (URL("https://api.x.ai/v1/tts/voices").openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"; connectTimeout = 15000; readTimeout = 20000
            setRequestProperty("Authorization", "Bearer " + key); setRequestProperty("Accept", "application/json")
        }
        try {
            val status = c.responseCode
            val body = (if (status in 200..299) c.inputStream else c.errorStream)?.bufferedReader()?.use { it.readText() }.orEmpty()
            if (status !in 200..299) error("Falha na xAI (HTTP " + status + "). " + body.take(300))
            return "Conexão com a xAI confirmada."
        } finally { c.disconnect() }
    }
    fun synthesize(context: Context, text: String, voice: String, speed: Float): ByteArray {
        val key = RTTTSKeyStore.read(context) ?: error("Configure a chave xAI nas configurações do RT TTS.")
        val body = JSONObject().apply {
            put("text", text.take(60000)); put("voice_id", voice); put("language", "pt-BR"); put("speed", speed.toDouble())
            put("output_format", JSONObject().put("codec", "pcm").put("sample_rate", 24000))
        }.toString()
        val c = (URL("https://api.x.ai/v1/tts").openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"; connectTimeout = 20000; readTimeout = 90000; doOutput = true; useCaches = false
            setRequestProperty("Authorization", "Bearer " + key); setRequestProperty("Content-Type", "application/json")
            setRequestProperty("Accept", "application/json")
        }
        try {
            c.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
            val status = c.responseCode
            val response = (if (status in 200..299) c.inputStream else c.errorStream)?.bufferedReader()?.use { it.readText() }.orEmpty()
            if (status !in 200..299) error("Falha na xAI (HTTP " + status + "). " + response.take(400))
            val encoded = JSONObject(response).optString("audio")
            if (encoded.isBlank()) error("A API xAI não retornou áudio.")
            return Base64.decode(encoded, Base64.DEFAULT)
        } finally { c.disconnect() }
    }
    fun addContext(context: Context, text: String, mode: String): String {
        val key = RTTTSKeyStore.read(context) ?: return text
        val system = "Prepare o texto para síntese de voz em português brasileiro. Preserve integralmente sentido, nomes, números e instruções. Não invente, resuma ou explique. Devolva somente o texto original com tags expressivas xAI usadas com moderação, como <soft>, <emphasis>, <slow>, <loud> e [pause]. Para controles, mantenha tom neutro. Perfil: " + mode
        val messages = org.json.JSONArray().put(JSONObject().put("role", "system").put("content", system))
            .put(JSONObject().put("role", "user").put("content", text))
        val body = JSONObject().put("model", "grok-4-fast").put("temperature", 0.2).put("messages", messages).toString()
        val c = (URL("https://api.x.ai/v1/chat/completions").openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"; connectTimeout = 12000; readTimeout = 20000; doOutput = true
            setRequestProperty("Authorization", "Bearer " + key); setRequestProperty("Content-Type", "application/json")
        }
        try {
            c.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
            if (c.responseCode !in 200..299) return text
            return JSONObject(c.inputStream.bufferedReader().use { it.readText() }).optJSONArray("choices")
                ?.optJSONObject(0)?.optJSONObject("message")?.optString("content")?.takeIf { it.isNotBlank() } ?: text
        } catch (_: Exception) { return text } finally { c.disconnect() }
    }
}