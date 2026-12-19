package local.macremote

import android.animation.ValueAnimator
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.pm.ServiceInfo
import android.graphics.PixelFormat
import android.os.Build
import android.view.Gravity
import android.view.WindowManager
import android.view.animation.DecelerateInterpolator
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.ComposeView
import androidx.lifecycle.LifecycleService
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import kotlin.math.hypot

/** Foreground service hosting the Compose bubble in an overlay window over other apps. */
class BubbleService : LifecycleService(), SavedStateRegistryOwner {
    companion object { var running by mutableStateOf(false) }

    private val ssrc = SavedStateRegistryController.create(this)
    override val savedStateRegistry: SavedStateRegistry get() = ssrc.savedStateRegistry
    private val wm by lazy { getSystemService(WINDOW_SERVICE) as WindowManager }
    private lateinit var view: ComposeView
    private lateinit var params: WindowManager.LayoutParams
    private var target: ComposeView? = null
    private var hot by mutableStateOf(false)
    private var left by mutableStateOf(false) // which screen edge the bubble sticks to
    private var snap: ValueAnimator? = null
    private val dp by lazy { resources.displayMetrics.density }

    override fun onCreate() {
        ssrc.performRestore(null) // must happen before the lifecycle reaches CREATED
        super.onCreate()
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel("bubble", "Bubble", NotificationManager.IMPORTANCE_MIN))
        val n = Notification.Builder(this, "bubble").setContentTitle("MacTap bubble")
            .setSmallIcon(R.drawable.ic_snowflake).build()
        if (Build.VERSION.SDK_INT >= 34) startForeground(1, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        else startForeground(1, n)

        params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT, WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE, PixelFormat.TRANSLUCENT
        ).apply { gravity = Gravity.BOTTOM or Gravity.END; x = 0; y = (140 * dp).toInt() }

        val remote = Remote(this, lifecycleScope)
        view = ComposeView(this).apply {
            setViewTreeLifecycleOwner(this@BubbleService)
            setViewTreeSavedStateRegistryOwner(this@BubbleService)
            setContent {
                BubbleOverlay(remote, this@BubbleService.left,
                    onDragStart = { snap?.cancel(); showTarget() },
                    onDrag = { dx, dy ->
                        // x counts from the stuck edge (START or END gravity), y from the bottom
                        params.x += if (this@BubbleService.left) dx.toInt() else -dx.toInt(); params.y -= dy.toInt()
                        wm.updateViewLayout(this, params)
                        hot = overTarget()
                    },
                    onDragEnd = { hideTarget(); if (hot) stopSelf() else snapToEdge(); hot = false },
                    onQuit = { stopSelf() })
            }
        }
        wm.addView(view, params)
        running = true
    }

    /** Slide to the nearer side edge; the 10dp padding around the bubble is the gap to the edge. */
    private fun snapToEdge() {
        val m = resources.displayMetrics
        val w = view.width
        val centerX = if (left) params.x + w / 2 else m.widthPixels - params.x - w / 2
        val toLeft = centerX < m.widthPixels / 2
        if (toLeft != left) { // same spot, measured from the other edge
            params.x = m.widthPixels - w - params.x
            params.gravity = Gravity.BOTTOM or (if (toLeft) Gravity.START else Gravity.END)
            left = toLeft
        }
        val fromX = params.x
        val fromY = params.y
        val toY = fromY.coerceIn(0, m.heightPixels - view.height - (48 * dp).toInt())
        snap = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 280
            interpolator = DecelerateInterpolator(2f)
            addUpdateListener {
                val f = it.animatedValue as Float
                params.x = (fromX * (1 - f)).toInt()
                params.y = (fromY + (toY - fromY) * f).toInt()
                if (view.isAttachedToWindow) wm.updateViewLayout(view, params)
            }
            start()
        }
    }

    private fun showTarget() {
        if (target != null) return
        target = ComposeView(this).apply {
            setViewTreeLifecycleOwner(this@BubbleService)
            setViewTreeSavedStateRegistryOwner(this@BubbleService)
            setContent { DismissTarget(hot) }
        }
        wm.addView(target, WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT, WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE,
            PixelFormat.TRANSLUCENT
        ).apply { gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL; y = (40 * dp).toInt() })
    }

    private fun hideTarget() { target?.let { wm.removeView(it) }; target = null }

    /** Bubble centre (bottom-right of its window: 10dp padding + 28dp radius) near the target centre? */
    private fun overTarget(): Boolean {
        val m = resources.displayMetrics
        val bx = if (left) params.x + 38 * dp else m.widthPixels - params.x - 38 * dp
        val by = m.heightPixels - params.y - 38 * dp
        val tx = m.widthPixels / 2f
        val ty = m.heightPixels - (40 + 42) * dp
        return hypot(bx - tx, by - ty) < 90 * dp
    }

    override fun onDestroy() {
        snap?.cancel()
        hideTarget()
        running = false
        wm.removeView(view)
        super.onDestroy()
    }
}
