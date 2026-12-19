package local.macremote

import android.content.Context
import android.os.SystemClock
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Shared by the app screen and the bubble: saved host/token plus the last state the Mac reported. */
class Remote(ctx: Context, private val scope: CoroutineScope) {
    private val prefs = ctx.getSharedPreferences("cfg", Context.MODE_PRIVATE)
    var host by mutableStateOf(prefs.getString("host", "") ?: ""); private set
    var token by mutableStateOf(prefs.getString("token", "") ?: ""); private set
    var volume by mutableStateOf<Int?>(null); private set
    var muted by mutableStateOf(false); private set
    var error by mutableStateOf<String?>(null); private set
    /** Mac audio output running. Flipped at once on a tap; the Mac's value wins again after 2.5s (pause lags ~1.5s there). */
    var playing by mutableStateOf(false); private set
    private var toggledAt = 0L

    val connected get() = error == null && volume != null
    val configured get() = host.isNotBlank()

    fun save(h: String, t: String) {
        host = h.trim(); token = t.trim()
        prefs.edit().putString("host", host).putString("token", token).apply()
        call()
    }

    /** GET /volume when path is null, else POST path. */
    fun call(path: String? = null) = scope.launch {
        if (host.isBlank()) return@launch
        runCatching { withContext(Dispatchers.IO) { Api.call(host, token, path) } }
            .onSuccess { (code, j) ->
                if (code == 200) {
                    volume = j.getInt("volume"); muted = j.getBoolean("muted"); error = null
                    if (SystemClock.elapsedRealtime() - toggledAt > 2500) playing = j.optBoolean("playing", playing)
                }
                else error = "HTTP $code: ${j.optString("error")}"
            }
            .onFailure { error = it.message ?: it.toString() }
    }

    fun playPause() { playing = !playing; toggledAt = SystemClock.elapsedRealtime(); call("/playpause") }
}
