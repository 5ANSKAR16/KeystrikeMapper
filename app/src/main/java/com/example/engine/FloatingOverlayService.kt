package com.example.engine

import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.IBinder
import android.view.Gravity
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.PointerIcon
import android.view.View
import android.view.WindowManager
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.app.NotificationCompat
import com.example.MainActivity
import com.example.R
import com.example.data.model.ControlType
import com.example.data.model.NodeAccent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

class FloatingOverlayService : Service() {
  private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
  private lateinit var windowManager: WindowManager

  private var pillView: LinearLayout? = null
  private var pillParams: WindowManager.LayoutParams? = null
  private var captureView: View? = null
  private var captureParams: WindowManager.LayoutParams? = null
  private var labelsOverlayView: KeycapOverlayView? = null
  private var expanded = false

  private var pillStatusDot: View? = null
  private var pillTitle: TextView? = null
  private var expandedRow: LinearLayout? = null
  private var captureToggleBtn: TextView? = null
  private var pauseToggleBtn: TextView? = null

  companion object {
    const val ACTION_STOP = "com.example.action.STOP_OVERLAY"
    private const val CHANNEL_ID = "keystrike_overlay_channel"
    private const val NOTIFICATION_ID = 7001

    fun start(context: Context) {
      val intent = Intent(context, FloatingOverlayService::class.java)
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        context.startForegroundService(intent)
      } else {
        context.startService(intent)
      }
    }

    fun stop(context: Context) {
      context.stopService(Intent(context, FloatingOverlayService::class.java))
    }
  }

  override fun onBind(intent: Intent?): IBinder? = null

  override fun onCreate() {
    super.onCreate()
    windowManager = getSystemService(Context.WINDOW_SERVICE) as WindowManager
    createNotificationChannel()
    startForeground(NOTIFICATION_ID, buildNotification())
    EngineRuntimeBridge.setOverlayRunning(true)

    attachLabelsOverlay()
    attachFloatingPill()
    observeRuntimeState()
  }

  override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
    if (intent?.action == ACTION_STOP) {
      stopSelf()
      return START_NOT_STICKY
    }
    return START_STICKY
  }

  override fun onDestroy() {
    serviceScope.cancel()
    removeCaptureLayer()
    pillView?.let { runCatching { windowManager.removeView(it) } }
    labelsOverlayView?.let { runCatching { windowManager.removeView(it) } }
    pillView = null
    labelsOverlayView = null
    EngineRuntimeBridge.setOverlayRunning(false)
    super.onDestroy()
  }

  private fun observeRuntimeState() {
    serviceScope.launch {
      var seenSignal = EngineRuntimeBridge.stopOverlaySignal.value
      EngineRuntimeBridge.stopOverlaySignal.collect { signal ->
        if (signal > seenSignal) {
          seenSignal = signal
          stopSelf()
        }
      }
    }

    serviceScope.launch {
      combine(
        EngineRuntimeBridge.activeProfile,
        EngineRuntimeBridge.overlaySettings,
        EngineRuntimeBridge.isPaused,
        EngineRuntimeBridge.isCursorHidden,
        EngineRuntimeBridge.isGameInForeground
      ) { profile, settings, paused, cursorHidden, inGame ->
        OverlayVisualState(
          profile = profile,
          opacity = settings.overlayOpacity,
          showLabels = settings.showKeyLabels,
          scopedOnly = settings.scopedGameOnly,
          paused = paused,
          cursorHidden = cursorHidden,
          inGame = inGame,
          serviceReady = EngineRuntimeBridge.isAccessibilityConnected.value
        )
      }.collect { state ->
        val showOverlayNow = !state.scopedOnly || state.inGame
        pillView?.visibility = if (showOverlayNow) View.VISIBLE else View.GONE
        labelsOverlayView?.visibility = if (showOverlayNow) View.VISIBLE else View.GONE

        labelsOverlayView?.applyState(state.profile, state.showLabels, state.opacity, state.paused)
        pillView?.alpha = state.opacity.coerceIn(0.45f, 1.0f)

        val dotColor = when {
          !state.serviceReady -> Color.parseColor("#FF4D5E")
          state.paused -> Color.parseColor("#8A96A8")
          state.cursorHidden -> Color.parseColor("#00E5FF")
          else -> Color.parseColor("#22E58B")
        }
        (pillStatusDot?.background as? GradientDrawable)?.setColor(dotColor)

        pillTitle?.text = when {
          state.paused -> "PAUSED"
          state.cursorHidden -> "CURSOR OFF"
          else -> (EngineRuntimeBridge.armedGameName.value ?: state.profile?.name)
            ?.take(10)?.uppercase() ?: "KEYSTRIKE"
        }
        captureToggleBtn?.text = if (state.cursorHidden) "SHOW" else "HIDE"
        pauseToggleBtn?.text = if (state.paused) "PLAY" else "PAUSE"

        if (showOverlayNow && state.cursorHidden && !state.paused) {
          attachCaptureLayer()
          captureView?.let { v ->
            v.pointerIcon = PointerIcon.getSystemIcon(this@FloatingOverlayService, PointerIcon.TYPE_NULL)
          }
        } else {
          EngineRuntimeBridge.currentService()?.inputEngine?.releaseMouseLook()
          captureView?.let { v ->
            v.pointerIcon = PointerIcon.getSystemIcon(this@FloatingOverlayService, PointerIcon.TYPE_ARROW)
          }
          removeCaptureLayer()
        }
      }
    }
  }

  private data class OverlayVisualState(
    val profile: com.example.data.model.MappingProfile?,
    val opacity: Float,
    val showLabels: Boolean,
    val scopedOnly: Boolean,
    val paused: Boolean,
    val cursorHidden: Boolean,
    val inGame: Boolean,
    val serviceReady: Boolean
  )

  private fun overlayWindowType(): Int =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
      WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
    } else {
      @Suppress("DEPRECATION")
      WindowManager.LayoutParams.TYPE_PHONE
    }

  private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

  private fun applyImmersiveFlags(params: WindowManager.LayoutParams) {
    params.flags = params.flags or WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
      params.layoutInDisplayCutoutMode =
        WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
    }
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
      params.fitInsetsTypes = 0
    }
  }

  @Suppress("DEPRECATION")
  private fun applyImmersiveViewUi(view: View) {
    view.systemUiVisibility = (
      View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
        or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
        or View.SYSTEM_UI_FLAG_FULLSCREEN
        or View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
        or View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
        or View.SYSTEM_UI_FLAG_LAYOUT_STABLE
      )
  }

  private fun attachLabelsOverlay() {
    val view = KeycapOverlayView(this)
    applyImmersiveViewUi(view)
    val params = WindowManager.LayoutParams(
      WindowManager.LayoutParams.MATCH_PARENT,
      WindowManager.LayoutParams.MATCH_PARENT,
      overlayWindowType(),
      WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
        WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
        WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
        WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
      PixelFormat.TRANSLUCENT
    )
    applyImmersiveFlags(params)
    runCatching {
      windowManager.addView(view, params)
      labelsOverlayView = view
    }
  }

  @SuppressLint("ClickableViewAccessibility")
  private fun attachFloatingPill() {
    val container = LinearLayout(this).apply {
      orientation = LinearLayout.VERTICAL
      background = GradientDrawable().apply {
        setColor(Color.parseColor("#E6131822"))
        cornerRadius = dp(18).toFloat()
        setStroke(dp(1), Color.parseColor("#88FFB300"))
      }
      setPadding(dp(10), dp(6), dp(10), dp(6))
    }

    val topRow = LinearLayout(this).apply {
      orientation = LinearLayout.HORIZONTAL
      gravity = Gravity.CENTER_VERTICAL
    }

    val dot = View(this).apply {
      background = GradientDrawable().apply {
        shape = GradientDrawable.OVAL
        setColor(Color.parseColor("#22E58B"))
      }
    }
    pillStatusDot = dot
    topRow.addView(dot, LinearLayout.LayoutParams(dp(9), dp(9)).apply {
      rightMargin = dp(7)
    })

    val title = TextView(this).apply {
      text = "KEYSTRIKE"
      setTextColor(Color.parseColor("#F5F7FA"))
      textSize = 11f
      typeface = Typeface.MONOSPACE
      setSingleLine()
    }
    pillTitle = title
    topRow.addView(title)

    container.addView(topRow)

    val actions = LinearLayout(this).apply {
      orientation = LinearLayout.HORIZONTAL
      visibility = View.GONE
      setPadding(0, dp(6), 0, 0)
    }

    captureToggleBtn = makePillChip("HIDE", "#00E5FF") {
      EngineRuntimeBridge.toggleCursorHidden()
    }
    pauseToggleBtn = makePillChip("PAUSE", "#FFB300") {
      EngineRuntimeBridge.togglePaused()
    }
    val editBtn = makePillChip("EDIT", "#F5F7FA") {
      val launch = Intent(this, MainActivity::class.java).apply {
        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
        putExtra("open_tab", "editor")
      }
      startActivity(launch)
    }
    val closeBtn = makePillChip("OFF", "#FF4D5E") {
      EngineRuntimeBridge.disarmSession(stopOverlay = true)
    }

    actions.addView(captureToggleBtn)
    actions.addView(pauseToggleBtn)
    actions.addView(editBtn)
    actions.addView(closeBtn)
    expandedRow = actions
    container.addView(actions)

    val params = WindowManager.LayoutParams(
      WindowManager.LayoutParams.WRAP_CONTENT,
      WindowManager.LayoutParams.WRAP_CONTENT,
      overlayWindowType(),
      WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
        WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
      PixelFormat.TRANSLUCENT
    ).apply {
      gravity = Gravity.TOP or Gravity.START
      x = dp(18)
      y = dp(72)
    }
    applyImmersiveFlags(params)

    var startX = 0
    var startY = 0
    var touchX = 0f
    var touchY = 0f
    var moved = false

    container.setOnTouchListener { _, event ->
      when (event.action) {
        MotionEvent.ACTION_DOWN -> {
          startX = params.x
          startY = params.y
          touchX = event.rawX
          touchY = event.rawY
          moved = false
          true
        }
        MotionEvent.ACTION_MOVE -> {
          val dx = (event.rawX - touchX).toInt()
          val dy = (event.rawY - touchY).toInt()
          if (kotlin.math.abs(dx) > dp(6) || kotlin.math.abs(dy) > dp(6)) {
            moved = true
            params.x = startX + dx
            params.y = startY + dy
            runCatching { windowManager.updateViewLayout(container, params) }
          }
          true
        }
        MotionEvent.ACTION_UP -> {
          if (!moved) {
            expanded = !expanded
            expandedRow?.visibility = if (expanded) View.VISIBLE else View.GONE
            runCatching { windowManager.updateViewLayout(container, params) }
          }
          true
        }
        else -> false
      }
    }

    runCatching {
      windowManager.addView(container, params)
      pillView = container
      pillParams = params
    }
  }

  private fun makePillChip(label: String, colorHex: String, onClick: () -> Unit): TextView {
    return TextView(this).apply {
      text = label
      textSize = 10f
      typeface = Typeface.MONOSPACE
      setTextColor(Color.parseColor(colorHex))
      background = GradientDrawable().apply {
        setColor(Color.parseColor("#FF1C2331"))
        cornerRadius = dp(8).toFloat()
        setStroke(dp(1), Color.parseColor(colorHex))
      }
      setPadding(dp(8), dp(5), dp(8), dp(5))
      layoutParams = LinearLayout.LayoutParams(
        LinearLayout.LayoutParams.WRAP_CONTENT,
        LinearLayout.LayoutParams.WRAP_CONTENT
      ).apply { rightMargin = dp(4) }
      setOnClickListener { onClick() }
    }
  }

  private fun attachCaptureLayer() {
    if (captureView != null) return
    val useTinyCaptureWindow = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O

    val params = WindowManager.LayoutParams(
      if (useTinyCaptureWindow) 1 else WindowManager.LayoutParams.MATCH_PARENT,
      if (useTinyCaptureWindow) 1 else WindowManager.LayoutParams.MATCH_PARENT,
      overlayWindowType(),
      WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
        WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or
        WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
      PixelFormat.TRANSLUCENT
    ).apply {
      gravity = Gravity.TOP or Gravity.START
      x = 0
      y = 0
    }
    applyImmersiveFlags(params)

    val view = object : View(this) {
      private var lastMouseX = Float.NaN
      private var lastMouseY = Float.NaN
      private var activeButtons = 0

      private fun resizeCaptureWindow(tiny: Boolean) {
        val lp = captureParams ?: return
        val targetSize = if (tiny) 1 else WindowManager.LayoutParams.MATCH_PARENT
        if (lp.width != targetSize || lp.height != targetSize) {
          lp.width = targetSize
          lp.height = targetSize
          runCatching { windowManager.updateViewLayout(this, lp) }
        }
      }

      override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        applyImmersiveViewUi(this)
        pointerIcon = PointerIcon.getSystemIcon(context, PointerIcon.TYPE_NULL)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
          isFocusable = true
          isFocusableInTouchMode = true
          requestFocus()
          post {
            applyImmersiveViewUi(this)
            runCatching { requestPointerCapture() }.onFailure {
              resizeCaptureWindow(tiny = false)
            }
          }
        }
      }

      override fun onWindowFocusChanged(hasWindowFocus: Boolean) {
        super.onWindowFocusChanged(hasWindowFocus)
        if (hasWindowFocus && Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
          EngineRuntimeBridge.isCursorHidden.value && !EngineRuntimeBridge.isPaused.value
        ) {
          post {
            if (isAttachedToWindow && EngineRuntimeBridge.isCursorHidden.value) {
              runCatching { requestPointerCapture() }
            }
          }
        }
      }

      override fun onPointerCaptureChange(hasCapture: Boolean) {
        super.onPointerCaptureChange(hasCapture)
        if (hasCapture) {
          lastMouseX = Float.NaN
          lastMouseY = Float.NaN
          resizeCaptureWindow(tiny = true)
        } else if (EngineRuntimeBridge.isCursorHidden.value && !EngineRuntimeBridge.isPaused.value) {
          // If the system denied/dropped pointer capture while user wants cursor hidden,
          // expand fallback layer so mouse look still works via generic motion events.
          resizeCaptureWindow(tiny = false)
        }
      }

      override fun dispatchKeyEvent(event: KeyEvent?): Boolean {
        if (event == null) return false
        return EngineRuntimeBridge.currentService()?.inputEngine?.handleKeyEvent(event) ?: false
      }

      override fun onCapturedPointerEvent(event: MotionEvent?): Boolean {
        if (event == null) return false
        return processPointerMotion(event, relative = true)
      }

      override fun onGenericMotionEvent(event: MotionEvent?): Boolean {
        if (event == null) return false
        return processPointerMotion(event, relative = false)
      }

      override fun dispatchTouchEvent(event: MotionEvent?): Boolean {
        if (event == null) return false
        val isMouse = (event.source and android.view.InputDevice.SOURCE_MOUSE) == android.view.InputDevice.SOURCE_MOUSE ||
          (event.source and android.view.InputDevice.SOURCE_MOUSE_RELATIVE) == android.view.InputDevice.SOURCE_MOUSE_RELATIVE
        if (!isMouse) return false
        return processPointerMotion(event, relative = false)
      }

      private fun processPointerMotion(event: MotionEvent, relative: Boolean): Boolean {
        val engine = EngineRuntimeBridge.currentService()?.inputEngine ?: return false
        when (event.actionMasked) {
          MotionEvent.ACTION_MOVE, MotionEvent.ACTION_HOVER_MOVE -> {
            val dx: Float
            val dy: Float
            if (relative) {
              val relX = event.getAxisValue(MotionEvent.AXIS_RELATIVE_X)
              val relY = event.getAxisValue(MotionEvent.AXIS_RELATIVE_Y)
              if (event.x != 0f || event.y != 0f) {
                dx = event.x
                dy = event.y
              } else {
                dx = relX
                dy = relY
              }
            } else {
              if (lastMouseX.isNaN()) {
                lastMouseX = event.x
                lastMouseY = event.y
                return true
              }
              dx = event.x - lastMouseX
              dy = event.y - lastMouseY
              lastMouseX = event.x
              lastMouseY = event.y
            }
            if (dx != 0f || dy != 0f) {
              engine.handleMouseDelta(dx, dy)
            }
            return true
          }
          MotionEvent.ACTION_BUTTON_PRESS, MotionEvent.ACTION_DOWN -> {
            val state = event.buttonState
            val actionBtn = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M &&
              event.actionMasked == MotionEvent.ACTION_BUTTON_PRESS
            ) event.actionButton else 0
            val effectiveState = state or actionBtn
            val pressed = effectiveState and activeButtons.inv()
            activeButtons = effectiveState
            listOf(
              MotionEvent.BUTTON_PRIMARY,
              MotionEvent.BUTTON_SECONDARY,
              MotionEvent.BUTTON_TERTIARY,
              MotionEvent.BUTTON_BACK,
              MotionEvent.BUTTON_FORWARD
            ).forEach { btn ->
              if ((pressed and btn) != 0) engine.handleMouseButton(btn, true)
            }
            return true
          }
          MotionEvent.ACTION_BUTTON_RELEASE, MotionEvent.ACTION_UP -> {
            val state = event.buttonState
            val actionBtn = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M &&
              event.actionMasked == MotionEvent.ACTION_BUTTON_RELEASE
            ) event.actionButton else 0
            val released = (activeButtons and state.inv()) or actionBtn
            activeButtons = state and actionBtn.inv()
            listOf(
              MotionEvent.BUTTON_PRIMARY,
              MotionEvent.BUTTON_SECONDARY,
              MotionEvent.BUTTON_TERTIARY,
              MotionEvent.BUTTON_BACK,
              MotionEvent.BUTTON_FORWARD
            ).forEach { btn ->
              if ((released and btn) != 0) engine.handleMouseButton(btn, false)
            }
            return true
          }
          MotionEvent.ACTION_SCROLL -> {
            val vScroll = event.getAxisValue(MotionEvent.AXIS_VSCROLL)
            return engine.handleScroll(vScroll)
          }
        }
        return false
      }
    }

    runCatching {
      windowManager.addView(view, params)
      captureView = view
      captureParams = params
    }
  }

  private fun removeCaptureLayer() {
    captureView?.let { v ->
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        runCatching { v.releasePointerCapture() }
      }
      runCatching { windowManager.removeView(v) }
    }
    captureView = null
    captureParams = null
  }

  private fun createNotificationChannel() {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
      val manager = getSystemService(NotificationManager::class.java)
      val channel = NotificationChannel(
        CHANNEL_ID,
        getString(R.string.overlay_channel_name),
        NotificationManager.IMPORTANCE_LOW
      ).apply {
        description = getString(R.string.overlay_channel_desc)
      }
      manager.createNotificationChannel(channel)
    }
  }

  private fun buildNotification(): Notification {
    val openIntent = PendingIntent.getActivity(
      this,
      0,
      Intent(this, MainActivity::class.java),
      PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
    )
    val stopIntent = PendingIntent.getService(
      this,
      1,
      Intent(this, FloatingOverlayService::class.java).apply { action = ACTION_STOP },
      PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
    )
    return NotificationCompat.Builder(this, CHANNEL_ID)
      .setSmallIcon(R.mipmap.ic_launcher)
      .setContentTitle(getString(R.string.overlay_notification_title))
      .setContentText(getString(R.string.overlay_notification_text))
      .setContentIntent(openIntent)
      .addAction(0, "Stop Overlay", stopIntent)
      .setOngoing(true)
      .build()
  }

  private class KeycapOverlayView(context: Context) : View(context) {
    private var profile: com.example.data.model.MappingProfile? = null
    private var showLabels = true
    private var overlayAlpha = 0.8f
    private var paused = false

    private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      style = Paint.Style.STROKE
      strokeWidth = 3f
    }
    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      style = Paint.Style.FILL
    }
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = Color.WHITE
      textAlign = Paint.Align.CENTER
      typeface = Typeface.MONOSPACE
      textSize = 26f
    }

    fun applyState(
      newProfile: com.example.data.model.MappingProfile?,
      show: Boolean,
      opacity: Float,
      isPaused: Boolean
    ) {
      profile = newProfile
      showLabels = show
      overlayAlpha = opacity
      paused = isPaused
      invalidate()
    }

    override fun onDraw(canvas: Canvas) {
      super.onDraw(canvas)
      if (!showLabels || paused) return
      val p = profile ?: return
      val density = resources.displayMetrics.density
      val w = width.toFloat()
      val h = height.toFloat()

      p.nodes.forEach { node ->
        val cx = node.xFraction * w
        val cy = node.yFraction * h
        val radius = (node.sizeDp * density) / 2f
        val accentColor = when (node.accent) {
          NodeAccent.AMBER -> Color.parseColor("#FFB300")
          NodeAccent.CYAN -> Color.parseColor("#00E5FF")
          NodeAccent.EMERALD -> Color.parseColor("#22E58B")
          NodeAccent.CRIMSON -> Color.parseColor("#FF4D5E")
        }
        val a = (overlayAlpha * node.opacity * 170).toInt().coerceIn(25, 220)
        fillPaint.color = Color.argb(a / 3, 11, 14, 20)
        strokePaint.color = Color.argb(a, Color.red(accentColor), Color.green(accentColor), Color.blue(accentColor))
        if (node.type == ControlType.MOUSE_LOOK) {
          val rectL = p.mouseConfig.regionLeft * w
          val rectT = p.mouseConfig.regionTop * h
          val rectR = p.mouseConfig.regionRight * w
          val rectB = p.mouseConfig.regionBottom * h
          strokePaint.alpha = a / 3
          canvas.drawRect(rectL, rectT, rectR, rectB, strokePaint)
        } else {
          canvas.drawCircle(cx, cy, radius, fillPaint)
          canvas.drawCircle(cx, cy, radius, strokePaint)
        }
        textPaint.alpha = a
        val text = if (node.type == ControlType.JOYSTICK) "WASD" else node.primaryBinding.label
        canvas.drawText(text, cx, cy + 9f, textPaint)
      }
    }
  }
}
