package app.reelmonster

import android.annotation.SuppressLint
import android.app.AlertDialog
import android.app.AppOpsManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.content.res.Configuration
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
import android.hardware.display.DisplayManager
import android.os.Build
import android.os.IBinder
import android.provider.Settings
import android.view.Display
import android.view.GestureDetector
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowInsets
import android.view.WindowManager
import android.widget.Toast
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

enum class OverlayState { OFF, VISIBLE, HIDDEN }

class MonsterService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private lateinit var store: ReelStore
    private lateinit var manager: WindowManager
    private lateinit var windowContext: Context
    private lateinit var notifications: NotificationManager
    private lateinit var appOps: AppOpsManager
    private lateinit var dateObserver: LocalDateObserver
    private val permissionListener = AppOpsManager.OnOpChangedListener { _, _ ->
        scope.launch { verifyPermission() }
    }
    private var bubble: MonsterBubble? = null
    private var layout: WindowManager.LayoutParams? = null
    private var menu: AlertDialog? = null
    private var windowAdded = false

    override fun onCreate() {
        super.onCreate()
        store = ReelStore.get(this)
        windowContext = if (Build.VERSION.SDK_INT >= 30) {
            val display = getSystemService(DisplayManager::class.java).getDisplay(Display.DEFAULT_DISPLAY)
            createDisplayContext(display)
                .createWindowContext(WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY, null)
        } else this
        manager = windowContext.getSystemService(WindowManager::class.java)
        notifications = getSystemService(NotificationManager::class.java)
        notifications.createNotificationChannel(
            NotificationChannel(CHANNEL, "Floating monster", NotificationManager.IMPORTANCE_LOW)
        )
        appOps = getSystemService(AppOpsManager::class.java)
        appOps.startWatchingMode(AppOpsManager.OPSTR_SYSTEM_ALERT_WINDOW, packageName, permissionListener)
        scope.launch {
            store.snapshots.collect { snapshot ->
                bubble?.let { view ->
                    val previousSize = view.snapshot.preferences.bubble
                    view.snapshot = snapshot
                    if (previousSize != snapshot.preferences.bubble) placeBubble()
                }
                if (status.value != OverlayState.OFF) notifications.notify(NOTIFICATION, notification())
            }
        }
        dateObserver = LocalDateObserver(this) {
            if (verifyPermission()) store.refresh()
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == STOP) {
            stopMonster()
            return START_NOT_STICKY
        }
        if (!verifyPermission()) return START_NOT_STICKY
        if (status.value == OverlayState.OFF) {
            if (Build.VERSION.SDK_INT >= 34) {
                startForeground(NOTIFICATION, notification(), ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
            } else {
                startForeground(NOTIFICATION, notification())
            }
        }
        if (intent?.action == HIDE) {
            hideBubble()
        } else if (bubble == null) {
            showBubble()
        }
        return START_NOT_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        placeBubble()
        bubble?.post { placeBubble() }
    }

    override fun onDestroy() {
        scope.cancel()
        dateObserver.close()
        appOps.stopWatchingMode(permissionListener)
        removeBubble()
        status.value = OverlayState.OFF
        stopForeground(STOP_FOREGROUND_REMOVE)
        super.onDestroy()
    }

    private fun verifyPermission(): Boolean {
        val allowed = Settings.canDrawOverlays(this)
        if (!allowed) stopMonster()
        return allowed
    }

    private fun stopMonster() {
        removeBubble()
        status.value = OverlayState.OFF
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    @SuppressLint("RtlHardcoded")
    private fun showBubble() {
        val view = MonsterBubble(windowContext, store.snapshots.value)
        val params = WindowManager.LayoutParams(
            0, 0, WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            // MotionEvent.rawX and the stored position use the physical left edge.
            gravity = Gravity.TOP or Gravity.LEFT
            if (Build.VERSION.SDK_INT >= 30) setFitInsetsTypes(0)
            title = "ReelMonster counter"
        }
        bubble = view
        layout = params
        fillPosition(view, params)
        try {
            manager.addView(view, params)
            windowAdded = true
            status.value = OverlayState.VISIBLE
            notifications.notify(NOTIFICATION, notification())
        } catch (error: WindowManager.BadTokenException) {
            overlayUnavailable()
        } catch (error: SecurityException) {
            overlayUnavailable()
        } catch (error: WindowManager.InvalidDisplayException) {
            overlayUnavailable()
        }
    }

    private fun overlayUnavailable() {
        Toast.makeText(this, "Couldn’t show the monster. Check overlay permission.", Toast.LENGTH_SHORT).show()
        stopMonster()
    }

    private fun removeBubble() {
        menu?.dismiss()
        menu = null
        if (windowAdded) bubble?.let { manager.removeViewImmediate(it) }
        windowAdded = false
        bubble = null
        layout = null
    }

    private fun hideBubble() {
        removeBubble()
        status.value = OverlayState.HIDDEN
        notifications.notify(NOTIFICATION, notification())
    }

    private fun showMenu() {
        if (!verifyPermission() || menu?.isShowing == true) return
        val dialog = AlertDialog.Builder(windowContext)
            .setTitle("Floating monster")
            .setItems(arrayOf("Hide until resumed", "Stop monster")) { _, action ->
                if (action == 0) hideBubble() else stopMonster()
            }
            .setNegativeButton("Cancel", null)
            .create()
        dialog.window?.setType(WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY)
        try {
            dialog.show()
            menu = dialog
        } catch (error: WindowManager.BadTokenException) {
            overlayUnavailable()
        } catch (error: SecurityException) {
            overlayUnavailable()
        }
    }

    private fun notification(): Notification {
        val hidden = status.value == OverlayState.HIDDEN
        val open = PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE)
        fun action(label: String, command: String, request: Int) = Notification.Action.Builder(
            null, label, PendingIntent.getService(
                this, request, Intent(this, MonsterService::class.java).setAction(command),
                PendingIntent.FLAG_IMMUTABLE
            )
        ).build()
        return Notification.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(if (hidden) "ReelMonster is hidden" else "ReelMonster is active")
            .setContentText("${store.snapshots.value.today} counted today")
            .setContentIntent(open)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .addAction(if (hidden) action("Show", SHOW, 1) else action("Hide", HIDE, 2))
            .addAction(action("Stop", STOP, 3))
            .build()
    }

    private fun safeBounds(): Rect {
        if (Build.VERSION.SDK_INT >= 30) {
            val metrics = manager.currentWindowMetrics
            val bounds = Rect(metrics.bounds)
            bounds.offsetTo(0, 0)
            val inset = metrics.windowInsets.getInsetsIgnoringVisibility(
                WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout()
            )
            return Rect(bounds.left + inset.left, bounds.top + inset.top,
                bounds.right - inset.right, bounds.bottom - inset.bottom)
        }
        @Suppress("DEPRECATION")
        val display = manager.defaultDisplay
        val total = android.graphics.Point()
        val usable = android.graphics.Point()
        @Suppress("DEPRECATION")
        display.getRealSize(total)
        @Suppress("DEPRECATION")
        display.getSize(usable)
        val insets = bubble?.let(ViewCompat::getRootWindowInsets)?.getInsetsIgnoringVisibility(
            WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout()
        )
        return Rect(
            insets?.left ?: 0,
            insets?.top ?: 0,
            total.x - (insets?.right ?: (total.x - usable.x)),
            total.y - (insets?.bottom ?: (total.y - usable.y))
        )
    }

    private fun movement(params: WindowManager.LayoutParams): Rect {
        val bounds = safeBounds()
        return Rect(bounds.left, bounds.top, (bounds.right - params.width).coerceAtLeast(bounds.left),
            (bounds.bottom - params.height).coerceAtLeast(bounds.top))
    }

    private fun fillPosition(view: MonsterBubble, params: WindowManager.LayoutParams) {
        val bounds = safeBounds()
        val requested = (view.snapshot.preferences.bubble.dp * view.resources.displayMetrics.density).roundToInt()
        params.width = requested.coerceAtMost(bounds.width().coerceAtLeast(1))
        params.height = requested.coerceAtMost(bounds.height().coerceAtLeast(1))
        val range = movement(params)
        val (x, y) = store.position()
        params.x = range.left + (range.width() * x.coerceIn(0f, 1f)).roundToInt()
        params.y = range.top + (range.height() * y.coerceIn(0f, 1f)).roundToInt()
    }

    private fun placeBubble() {
        val view = bubble ?: return
        val params = layout ?: return
        val previous = Rect(params.x, params.y, params.x + params.width, params.y + params.height)
        fillPosition(view, params)
        val changed = previous.left != params.x || previous.top != params.y ||
            previous.width() != params.width || previous.height() != params.height
        if (view.isAttachedToWindow && changed) manager.updateViewLayout(view, params)
    }

    private inner class MonsterBubble(context: Context, initial: Snapshot) : View(context) {
        private val art = MonsterArt()
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val badge = RectF()
        private var downX = 0f
        private var downY = 0f
        private var startX = 0
        private var startY = 0
        private var dragging = false
        private var held = false
        private val slop = android.view.ViewConfiguration.get(context).scaledTouchSlop
        private val gesture = GestureDetector(context, object : GestureDetector.SimpleOnGestureListener() {
            override fun onDown(event: MotionEvent) = true
            override fun onLongPress(event: MotionEvent) {
                if (!dragging) {
                    held = true
                    performLongClick()
                }
            }
        })

        var snapshot = initial
            set(value) {
                field = value
                contentDescription = "ReelMonster, ${value.today} counted today. Tap to add one. Hold for options."
                invalidate()
            }

        init {
            isClickable = true
            isLongClickable = true
            importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_YES
            snapshot = initial
        }

        override fun onAttachedToWindow() {
            super.onAttachedToWindow()
            post { if (bubble === this) placeBubble() }
        }

        override fun onApplyWindowInsets(insets: WindowInsets): WindowInsets {
            if (Build.VERSION.SDK_INT < 30) post { if (bubble === this && !dragging) placeBubble() }
            return super.onApplyWindowInsets(insets)
        }

        override fun onDraw(canvas: Canvas) {
            val size = minOf(width, height).toFloat()
            paint.color = 0xF42E194A.toInt()
            canvas.drawCircle(size / 2, size / 2, size * .48f, paint)
            art.draw(canvas, size * .05f, -size * .01f, size * .90f, Stage.forCount(snapshot.today))
            val count = snapshot.today.toString()
            paint.typeface = Typeface.DEFAULT_BOLD
            paint.textSize = size * if (count.length > 6) .14f else .23f
            paint.textAlign = Paint.Align.CENTER
            val half = (paint.measureText(count) / 2 + size * .10f).coerceAtLeast(size * .21f)
            badge.set(size / 2 - half, size * .68f, size / 2 + half, size * .97f)
            paint.color = 0xFFFADDF0.toInt()
            canvas.drawRoundRect(badge, size * .15f, size * .15f, paint)
            paint.color = 0xFF301B4D.toInt()
            canvas.drawText(count, size / 2, badge.centerY() - (paint.ascent() + paint.descent()) / 2, paint)
        }

        override fun performClick(): Boolean {
            super.performClick()
            if (!verifyPermission()) return false
            val count = store.add()
            val feedback = store.snapshots.value.preferences
            if (feedback.vibration) vibrate(context)
            if (feedback.messages) Stage.milestone(count)?.let {
                Toast.makeText(context, it, Toast.LENGTH_SHORT).show()
            }
            return true
        }

        override fun performLongClick(): Boolean {
            showMenu()
            return true
        }

        override fun onTouchEvent(event: MotionEvent): Boolean {
            val params = layout ?: return false
            gesture.onTouchEvent(event)
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    downX = event.rawX
                    downY = event.rawY
                    startX = params.x
                    startY = params.y
                    dragging = false
                    held = false
                }
                MotionEvent.ACTION_MOVE -> if (!held) {
                    val dx = event.rawX - downX
                    val dy = event.rawY - downY
                    if (dragging || dx * dx + dy * dy > slop.toFloat() * slop) {
                        dragging = true
                        val range = movement(params)
                        params.x = (startX + dx).roundToInt().coerceIn(range.left, range.right)
                        params.y = (startY + dy).roundToInt().coerceIn(range.top, range.bottom)
                        manager.updateViewLayout(this, params)
                    }
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    if (dragging) {
                        val range = movement(params)
                        store.savePosition((params.x - range.left).toFloat() / range.width().coerceAtLeast(1),
                            (params.y - range.top).toFloat() / range.height().coerceAtLeast(1))
                    } else if (event.actionMasked == MotionEvent.ACTION_UP && !held) {
                        performClick()
                    }
                }
            }
            return true
        }
    }

    companion object {
        const val SHOW = "app.reelmonster.SHOW"
        const val HIDE = "app.reelmonster.HIDE"
        const val STOP = "app.reelmonster.STOP"
        private const val CHANNEL = "monster_overlay"
        private const val NOTIFICATION = 150
        private val status = MutableStateFlow(OverlayState.OFF)
        val state = status.asStateFlow()
    }
}
