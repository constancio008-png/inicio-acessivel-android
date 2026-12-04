package br.com.arquivosacessiveis.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool
import android.util.Log

/** Motor semântico de sons curtos. Não usa o clique padrão das Views Android. */
class UiSoundEffects(context: Context) : AutoCloseable {
    enum class Event(val asset: String) {
        CLICK("click.mp3"), TOGGLE_ON("toggle-on.mp3"), TOGGLE_OFF("toggle-off.mp3"),
        SWIPE("swipe.mp3"), MENU_OPEN("menu-open.mp3"), MENU_CLOSE("menu-close.mp3"),
        DIALOG("dialog.mp3"), NOTIFICATION("notification.mp3"), CONFIRM("confirm.mp3"),
        SUCCESS("success.mp3"), ERROR("error.mp3"), ALERT("alert.mp3")
    }

    private val appContext = context.applicationContext
    private val pool = SoundPool.Builder().setMaxStreams(4).setAudioAttributes(
        AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()
    ).build()
    private val sounds = mutableMapOf<Event, Int>()
    private val loaded = mutableSetOf<Int>()
    private var enabled = true
    private var volume = 0.65f

    init {
        pool.setOnLoadCompleteListener { _, sampleId, status ->
            if (status == 0) synchronized(loaded) { loaded.add(sampleId) }
        }
        Event.values().forEach { event ->
            runCatching {
                appContext.assets.openFd("ui-sounds/" + event.asset).use { fd ->
                    sounds[event] = pool.load(fd, 1)
                }
            }.onFailure { Log.i(TAG, "Asset de som ainda não incluído: " + event.asset) }
        }
    }

    fun setEnabled(value: Boolean) { enabled = value }
    fun setVolume(value: Float) { volume = value.coerceIn(0f, 1f) }

    fun play(event: Event) {
        if (!enabled) return
        val sample = sounds[event] ?: return
        if (synchronized(loaded) { sample in loaded }) pool.play(sample, volume, volume, 1, 0, 1f)
    }

    override fun close() {
        sounds.clear()
        synchronized(loaded) { loaded.clear() }
        pool.release()
    }

    private companion object { const val TAG = "AndroidSpaceSfx" }
}
