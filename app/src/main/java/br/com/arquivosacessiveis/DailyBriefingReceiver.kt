package br.com.arquivosacessiveis

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver as AndroidBroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.location.Geocoder
import android.location.LocationManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import org.json.JSONObject
import org.xmlpull.v1.XmlPullParser
import android.util.Xml
import java.net.HttpURLConnection
import java.net.URL
import java.util.Calendar
import java.util.Locale

/** Daily news and local weather briefing, scheduled at the time chosen by the user. */
class DailyBriefingReceiver : AndroidBroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        if (intent?.action == Intent.ACTION_BOOT_COMPLETED) {
            DailyBriefingScheduler.schedule(context)
            return
        }
        val pending = goAsync()
        Thread {
            try {
                val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                val parts = mutableListOf<String>()
                if (prefs.getBoolean(KEY_NEWS_ENABLED, true)) {
                    fetchNews()?.let {
                        prefs.edit().putString(KEY_LAST_NEWS, it).putLong(KEY_NEWS_UPDATED, System.currentTimeMillis()).apply()
                        parts += "Notícias de hoje:\n$it"
                    }
                }
                if (prefs.getBoolean(KEY_WEATHER_ENABLED, false)) {
                    val weather = fetchWeather(context)
                    if (weather != null) {
                        prefs.edit().putString(KEY_LAST_WEATHER, weather).putLong(KEY_WEATHER_UPDATED, System.currentTimeMillis()).apply()
                        parts += "Previsão do tempo:\n$weather"
                    } else {
                        prefs.edit().putString(KEY_LAST_WEATHER, "Não foi possível consultar a previsão. Verifique a permissão e a localização do aparelho.").apply()
                    }
                }
                if (parts.isNotEmpty()) publish(context, parts.joinToString("\n\n"))
            } catch (_: Exception) {
                // The launcher remains usable even when a remote source is unavailable.
            } finally {
                try { DailyBriefingScheduler.schedule(context) } finally { pending.finish() }
            }
        }.start()
    }

    private fun fetchNews(): String? {
        var connection: HttpURLConnection? = null
        return try {
            connection = (URL(NEWS_RSS_URL).openConnection() as HttpURLConnection).apply {
                connectTimeout = 12000
                readTimeout = 12000
                setRequestProperty("User-Agent", "AndroidSpace/4.0")
            }
            if (connection.responseCode !in 200..299) return null
            val parser = Xml.newPullParser()
            parser.setInput(connection.inputStream, "UTF-8")
            val headlines = mutableListOf<String>()
            var event = parser.eventType
            var inItem = false
            var inTitle = false
            while (event != XmlPullParser.END_DOCUMENT && headlines.size < 5) {
                when (event) {
                    XmlPullParser.START_TAG -> when (parser.name.lowercase(Locale.ROOT)) {
                        "item" -> inItem = true
                        "title" -> if (inItem) inTitle = true
                    }
                    XmlPullParser.TEXT -> if (inItem && inTitle) {
                        parser.text?.trim()?.takeIf { it.isNotBlank() }?.let(headlines::add)
                        inTitle = false
                    }
                    XmlPullParser.END_TAG -> if (parser.name.equals("item", true)) inItem = false
                }
                event = parser.next()
            }
            headlines.distinct().take(5).mapIndexed { index, title -> "${index + 1}. $title" }
                .joinToString("\n").takeIf { it.isNotBlank() }
        } catch (_: Exception) { null }
        finally { connection?.disconnect() }
    }

    private fun fetchWeather(context: Context): String? {
        val fine = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        val coarse = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
        if (!fine && !coarse) return null
        val manager = context.getSystemService(Context.LOCATION_SERVICE) as LocationManager
        val location = try {
            val providers = manager.getProviders(true)
            providers.mapNotNull { provider ->
                try { manager.getLastKnownLocation(provider) } catch (_: SecurityException) { null }
            }.maxByOrNull { it.time }
        } catch (_: Exception) { null } ?: return null
        val city = try {
            @Suppress("DEPRECATION")
            Geocoder(context, Locale("pt", "BR")).getFromLocation(location.latitude, location.longitude, 1)
                ?.firstOrNull()?.let { item ->
                    listOfNotNull(item.locality, item.subAdminArea, item.adminArea).distinct().joinToString(", ")
                }
        } catch (_: Exception) { null }.orEmpty().ifBlank { "sua localização" }
        var connection: HttpURLConnection? = null
        return try {
            val url = "$WEATHER_URL?latitude=${location.latitude}&longitude=${location.longitude}&current=temperature_2m,relative_humidity_2m,weather_code&daily=temperature_2m_max,temperature_2m_min&timezone=auto"
            connection = (URL(url).openConnection() as HttpURLConnection).apply {
                connectTimeout = 12000
                readTimeout = 12000
                setRequestProperty("User-Agent", "AndroidSpace/4.0")
            }
            if (connection.responseCode !in 200..299) return null
            val json = JSONObject(connection.inputStream.bufferedReader().use { it.readText() })
            val current = json.optJSONObject("current") ?: return null
            val daily = json.optJSONObject("daily") ?: return null
            val temperature = current.optDouble("temperature_2m", Double.NaN)
            val humidity = current.optInt("relative_humidity_2m", -1)
            val maximum = daily.optJSONArray("temperature_2m_max")?.optDouble(0, Double.NaN) ?: Double.NaN
            val minimum = daily.optJSONArray("temperature_2m_min")?.optDouble(0, Double.NaN) ?: Double.NaN
            if (temperature.isNaN()) return null
            "Em $city: agora ${temperature.toInt()} °C, umidade ${if (humidity >= 0) "$humidity%" else "indisponível"}. " +
                "Hoje: mínima ${if (minimum.isNaN()) "indisponível" else "${minimum.toInt()} °C"} e máxima ${if (maximum.isNaN()) "indisponível" else "${maximum.toInt()} °C"}."
        } catch (_: Exception) { null }
        finally { connection?.disconnect() }
    }

    private fun publish(context: Context, message: String) {
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) return
        val manager = context.getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(NotificationChannel(CHANNEL_ID, "Resumo diário", NotificationManager.IMPORTANCE_DEFAULT))
        val open = PendingIntent.getActivity(
            context, 413, Intent(context, ComposeLauncherActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle("Android Space: seu resumo diário")
            .setStyle(NotificationCompat.BigTextStyle().bigText(message))
            .setContentText("Notícias e previsão do tempo atualizadas.")
            .setContentIntent(open)
            .setAutoCancel(true)
            .build()
        manager.notify(NOTIFICATION_ID, notification)
    }

    companion object {
        const val PREFS = "android_space_briefing"
        const val KEY_NEWS_ENABLED = "news_enabled"
        const val KEY_WEATHER_ENABLED = "weather_enabled"
        const val KEY_NEWS_HOUR = "news_hour"
        const val KEY_NEWS_MINUTE = "news_minute"
        const val KEY_LAST_NEWS = "last_news"
        const val KEY_LAST_WEATHER = "last_weather"
        const val KEY_NEWS_UPDATED = "news_updated"
        const val KEY_WEATHER_UPDATED = "weather_updated"
        private const val CHANNEL_ID = "android_space_daily_briefing"
        private const val NOTIFICATION_ID = 414
        private const val NEWS_RSS_URL = "https://news.google.com/rss?hl=pt-BR&gl=BR&ceid=BR:pt-419"
        private const val WEATHER_URL = "https://api.open-meteo.com/v1/forecast"
    }
}

object DailyBriefingScheduler {
    fun schedule(context: Context) {
        val prefs = context.getSharedPreferences(DailyBriefingReceiver.PREFS, Context.MODE_PRIVATE)
        val news = prefs.getBoolean(DailyBriefingReceiver.KEY_NEWS_ENABLED, true)
        val weather = prefs.getBoolean(DailyBriefingReceiver.KEY_WEATHER_ENABLED, false)
        if (!news && !weather) {
            cancel(context)
            return
        }
        val hour = prefs.getInt(DailyBriefingReceiver.KEY_NEWS_HOUR, 8).coerceIn(0, 23)
        val minute = prefs.getInt(DailyBriefingReceiver.KEY_NEWS_MINUTE, 0).coerceIn(0, 59)
        val calendar = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, minute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            if (timeInMillis <= System.currentTimeMillis()) add(Calendar.DAY_OF_YEAR, 1)
        }
        val alarm = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val pending = pendingIntent(context)
        alarm.setInexactRepeating(AlarmManager.RTC_WAKEUP, calendar.timeInMillis, AlarmManager.INTERVAL_DAY, pending)
    }

    fun cancel(context: Context) {
        val alarm = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        alarm.cancel(pendingIntent(context))
    }

    private fun pendingIntent(context: Context): PendingIntent =
        PendingIntent.getBroadcast(
            context, 415, Intent(context, DailyBriefingReceiver::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
}
