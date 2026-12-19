package local.macremote

import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.view.KeyEvent
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.lifecycleScope

class MainActivity : ComponentActivity() {
    private val remote by lazy { Remote(this, lifecycleScope) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val bars = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
        enableEdgeToEdge(bars, bars)
        pair(intent)
        setContent { MacTapScreen(remote, BubbleService.running, ::toggleBubble) }
    }

    override fun onNewIntent(intent: Intent) { super.onNewIntent(intent); pair(intent) }

    /** macremote://pair?h=<host:port>&t=<token> from the QR / adb made by server/pair.sh */
    private fun pair(intent: Intent?) {
        val uri = intent?.data ?: return
        if (uri.scheme != "macremote") return
        remote.save(uri.getQueryParameter("h") ?: remote.host, uri.getQueryParameter("t") ?: remote.token)
    }

    private fun toggleBubble() {
        val svc = Intent(this, BubbleService::class.java)
        when {
            BubbleService.running -> stopService(svc)
            !Settings.canDrawOverlays(this) ->
                startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
            else -> startForegroundService(svc)
        }
    }

    // Hardware volume keys control the Mac while the app is in front.
    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean = when {
        !remote.configured -> super.onKeyDown(keyCode, event)
        keyCode == KeyEvent.KEYCODE_VOLUME_UP -> { remote.call("/volume/up"); true }
        keyCode == KeyEvent.KEYCODE_VOLUME_DOWN -> { remote.call("/volume/down"); true }
        else -> super.onKeyDown(keyCode, event)
    }
}
