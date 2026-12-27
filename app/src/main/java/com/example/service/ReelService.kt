package com.example.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.graphics.PixelFormat
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.Build
import android.os.IBinder
import android.os.VibrationEffect
import android.os.Vibrator
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.FrameLayout
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.layout.onSizeChanged
import com.example.data.ReelBudget
import com.example.data.VesperMood
import com.example.ui.theme.*

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.HourglassTop
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RadialGradientShader
import androidx.compose.ui.graphics.Shader
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.app.NotificationCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.example.MainActivity
import com.example.ReelGuardApplication
import com.example.data.ReelRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/* Aurora palette constants (services can't reference @Composable theme). */
private val SvcInk = Color(0xFF07070C)
private val SvcSurface = Color(0xFF171726)
private val SvcViolet = Color(0xFFA78BFA)
private val SvcAqua = Color(0xFF22D3EE)
private val SvcRose = Color(0xFFFB7185)
private val SvcTextBright = Color(0xFFF4F4F8)
private val SvcTextMuted = Color(0xFF9B9BB0)
private val SvcTextFaint = Color(0xFF5C5C74)

/**
 * Foreground service that owns the two overlay windows:
 *  • floating counter bubble (draggable, edge-snapping)
 *  • full-screen cooldown lock overlay
 *
 * Fixes vs. previous revision:
 *  • Cooldown overlay resumes remaining time after process restarts
 *    instead of restarting the full duration.
 *  • Biometric-override setting is respected: when disabled the
 *    override happens directly, without launching the prompt.
 *  • Cooldown is started via repository.startCooldown() so the
 *    duration is consistently sourced from settings.
 */
class ReelService : Service(), LifecycleOwner {

    private lateinit var lifecycleRegistry: LifecycleRegistry
    override val lifecycle: Lifecycle get() = lifecycleRegistry

    private val job = SupervisorJob()
    private val scope = CoroutineScope(Dispatchers.Main + job)

    private lateinit var windowManager: WindowManager
    private lateinit var repository: ReelRepository

    private var bubbleView: View? = null
    private var overlayView: View? = null
    private lateinit var bubbleParams: WindowManager.LayoutParams
    private lateinit var overlayParams: WindowManager.LayoutParams

    private var burnInJob: Job? = null
    private var isBubbleShowing = false
    private var isOverlayShowing = false
    private var toneGenerator: ToneGenerator? = null

    companion object {
        private const val CHANNEL_ID = "reelguard_service_channel"
        private const val NOTIFICATION_ID = 4040

        fun start(context: Context) {
            val intent = Intent(context, ReelService::class.java)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, ReelService::class.java))
        }
    }

    override fun onCreate() {
        lifecycleRegistry = LifecycleRegistry(this)
        lifecycleRegistry.currentState = Lifecycle.State.CREATED

        super.onCreate()
        if (!ReelGuardApplication.isInitialized()) {
            stopSelf()
            return
        }
        windowManager = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        repository = ReelGuardApplication.instance.repository
        toneGenerator = try {
            ToneGenerator(AudioManager.STREAM_NOTIFICATION, 100)
        } catch (_: Exception) { null }

        createNotificationChannel()
        if (Build.VERSION.SDK_INT >= 34) {
            startForeground(
                NOTIFICATION_ID,
                createNotification("Guard active"),
                android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            )
        } else {
            startForeground(NOTIFICATION_ID, createNotification("Guard active"))
        }

        lifecycleRegistry.currentState = Lifecycle.State.RESUMED
        setupWindowParams()

        // Render only in the foreground tracked app. The active cooldown
        // is persisted; leaving a feed hides its window, not its timer.
        scope.launch {
            combine(
                repository.isTrackingActive,
                repository.activeApp,
                repository.isServiceEnabled,
                repository.appPreferencesRevision,
                repository.cooldownEndTime
            ) { tracking, app, enabled, _, end -> Triple(tracking && enabled, app, end) }
                .collect { (tracking, app, end) ->
                    if (!tracking || app == null || !repository.isAppEnabled(app) || !canOverlay()) {
                        hideBubble()
                        removeLimitEnforcementOverlay()
                        // No foreground work remains. Android's accessibility listener
                        // can start a fresh overlay service on the next supported app.
                        stopSelf()
                    } else {
                        if (end > System.currentTimeMillis() &&
                            (repository.cooldownApp.value == app || repository.isAppExceededToday(app))) {
                            hideBubble()
                            triggerLimitEnforcement(resume = true)
                        } else {
                            removeLimitEnforcementOverlay()
                            showBubble()
                        }
                    }
                }
        }

        scope.launch {
            repository.todayCounts.collect { counts ->
                val activePkg = repository.activeApp.value ?: return@collect
                if (repository.isTrackingActive.value && repository.isServiceEnabled.value &&
                    repository.isAppEnabled(activePkg) && counts.any { it.appPackageName == activePkg && it.exceeded } &&
                    !repository.isInCooldown() && canOverlay()) {
                    repository.startCooldown(activePkg)
                }
            }
        }
        // One cancellable wake-up at the persisted deadline, never a one-second poll.
        scope.launch {
            repository.cooldownEndTime.collectLatest { end ->
                if (end > 0L) {
                    delay((end - System.currentTimeMillis()).coerceAtLeast(0L))
                    if (repository.cooldownEndTime.value == end) repository.setCooldownEnd(0L)
                }
            }
        }
    }

    /* ─────────────── Window setup ─────────────── */

    private fun setupWindowParams() {
        val windowType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_SYSTEM_ALERT
        }

        bubbleParams = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            windowType,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = 100
            y = 300
        }

        overlayParams = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            windowType,
            WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        )
    }

    private fun startBurnInWorker() {
        burnInJob = scope.launch {
            while (true) {
                delay(5 * 60_000)
                if (isBubbleShowing && bubbleView != null) {
                    bubbleParams.x += (-3..3).random()
                    bubbleParams.y += (-3..3).random()
                    updateBubbleLayout()
                }
            }
        }
    }

    private fun canOverlay(): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.M || Settings.canDrawOverlays(this)

    /* ─────────────── Bubble ─────────────── */

    private fun showBubble() {
        if (isBubbleShowing || isOverlayShowing || !canOverlay()) return

        val host = HostComposeLayout(this)
        val composeView = ComposeView(this).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            setContent { FloatingBubbleContent() }
        }
        host.addView(composeView)
        bubbleView = host

        try {
            windowManager.addView(bubbleView, bubbleParams)
            isBubbleShowing = true
        } catch (e: Exception) {
            host.handleDestroy()
            bubbleView = null
            e.printStackTrace()
        }
    }

    private fun hideBubble() {
        if (!isBubbleShowing) return
        bubbleView?.let { view ->
            try {
                windowManager.removeView(view)
            } catch (e: Exception) {
                e.printStackTrace()
            } finally {
                (view as? HostComposeLayout)?.handleDestroy()
            }
        }
        bubbleView = null
        isBubbleShowing = false
    }

    private fun updateBubbleLayout(snap: Boolean = false) {
        bubbleView?.let {
            val metrics = resources.displayMetrics
            val margin = (8 * metrics.density).roundToInt()
            val maxX = (metrics.widthPixels - it.width - margin).coerceAtLeast(0)
            val maxY = (metrics.heightPixels - it.height - 56 * metrics.density).roundToInt().coerceAtLeast(0)
            bubbleParams.x = if (snap) {
                if (bubbleParams.x + it.width / 2 < metrics.widthPixels / 2) minOf(margin,maxX) else maxX
            } else bubbleParams.x.coerceIn(0,maxX)
            bubbleParams.y = bubbleParams.y.coerceIn(0,maxY)
            try {
                windowManager.updateViewLayout(it, bubbleParams)
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }

    /* ─────────────── Cooldown overlay ─────────────── */

    private fun triggerLimitEnforcement(resume: Boolean = false) {
        if (isOverlayShowing || !canOverlay()) return
        isOverlayShowing = true

        if (!resume) {
            scope.launch(Dispatchers.Default) {
                toneGenerator?.startTone(ToneGenerator.TONE_PROP_BEEP, 150)
                vibrateDevice(300L)
            }
        }

        val host = HostComposeLayout(this)
        val composeView = ComposeView(this).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            setContent { CooldownOverlayContent(resume) }
        }
        host.addView(composeView)
        overlayView = host

        try {
            windowManager.addView(overlayView, overlayParams)
            hideBubble()
        } catch (e: Exception) {
            isOverlayShowing = false
            host.handleDestroy()
            overlayView = null
            e.printStackTrace()
        }
    }

    private fun removeLimitEnforcementOverlay() {
        if (!isOverlayShowing) return
        isOverlayShowing = false
        overlayView?.let { view ->
            try {
                windowManager.removeView(view)
            } catch (e: Exception) {
                e.printStackTrace()
            } finally {
                (view as? HostComposeLayout)?.handleDestroy()
            }
        }
        overlayView = null
    }

    @Suppress("DEPRECATION")
    private fun vibrateDevice(timeMs: Long) {
        val vibrator = getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            vibrator.vibrate(VibrationEffect.createOneShot(timeMs, VibrationEffect.DEFAULT_AMPLITUDE))
        } else {
            vibrator.vibrate(timeMs)
        }
    }

    /* ─────────────── Bubble UI ─────────────── */

    @Composable
    private fun FloatingBubbleContent() {
        val appPkg by repository.activeApp.collectAsState()
        val counts: List<com.example.data.DailyCountEntity>? by repository.todayCounts.collectAsState(initial = null)
        val appearance by repository.appearance.collectAsState()
        val mascot by repository.mascotEnabled.collectAsState()
        val revision by repository.appPreferencesRevision.collectAsState()
        val tracking by repository.isServiceEnabled.collectAsState()
        val pkg = appPkg ?: return
        val app = repository.targetApps.find { it.packageName == pkg } ?: return
        val count = (counts ?: return).find { it.appPackageName == pkg }?.reelCount ?: 0
        val budget = remember(pkg, count, revision) { ReelBudget(count,repository.getAppLimit(pkg),repository.isAppEnabled(pkg)) }
        val mood = budget.mood(tracking)
        val p = guardPalette(appearance)
        var expanded by remember(pkg) { mutableStateOf(false) }
        if (!budget.enabled || !tracking) return
        val warning = mood == VesperMood.LAST || mood == VesperMood.LIMIT
        GuardTheme(appearance) {
            Column(
                modifier = Modifier.wrapContentSize()
                    .onSizeChanged { bubbleView?.post { updateBubbleLayout() } }
                    .pointerInput(pkg) {
                        detectDragGestures(onDragEnd = { updateBubbleLayout(snap = true) },
                            onDrag = { change, amount ->
                                change.consume()
                                bubbleParams.x = (bubbleParams.x + amount.x).roundToInt()
                                bubbleParams.y = (bubbleParams.y + amount.y).roundToInt()
                                updateBubbleLayout()
                            })
                    }
                    .clip(RoundedCornerShape(14.dp))
                    .background(p.surface)
                    .border(1.dp,if(warning)p.warning else p.line,RoundedCornerShape(14.dp))
            ) {
                Row(
                    modifier=Modifier.heightIn(min=52.dp).clickable { expanded = !expanded }.padding(horizontal=9.dp,vertical=5.dp)
                        .semantics { contentDescription = "${app.appName}: $count of ${budget.limit} counted, ${budget.remaining} remaining" },
                    verticalAlignment=Alignment.CenterVertically
                ) {
                    if(mascot) {
                        Image(painterResource(vesperAsset(appearance,mood)),null,Modifier.size(40.dp))
                        Spacer(Modifier.width(7.dp))
                    }
                    Column(horizontalAlignment=Alignment.Start) {
                        Row(verticalAlignment=Alignment.CenterVertically) {
                            Text("$count",fontFamily=GuardMono,color=p.text,fontSize=16.sp)
                            Text("/${budget.limit}",fontFamily=GuardMono,color=p.muted,fontSize=11.sp)
                        }
                        Text("${budget.remaining} reels left",fontFamily=GuardSans,color=if(warning)p.warning else p.muted,fontSize=11.sp)
                        Box(Modifier.padding(top=4.dp).width(72.dp).height(2.dp).background(p.line)) {
                            Box(Modifier.fillMaxWidth(budget.fraction).fillMaxHeight().background(if(warning)p.warning else p.accent))
                        }
                    }
                }
                if(expanded) {
                    HorizontalDivider(color=p.line)
                    Column(Modifier.width(208.dp).padding(12.dp)) {
                        Text("VESPER · ${app.appName.uppercase()}",fontFamily=GuardMono,color=p.muted,fontSize=10.sp)
                        Text("${budget.remaining}",fontFamily=p.display,fontSize=43.sp,color=p.accent,lineHeight=45.sp)
                        Text(when(mood){VesperMood.LIMIT->"Daily allowance reached.";VesperMood.LAST->"A little room to pause.";VesperMood.NEAR->"Near your allowance.";else->"Make the next scroll a choice."},
                            fontFamily=GuardSans,color=p.text,fontSize=12.sp)
                        Spacer(Modifier.height(8.dp))
                        Text("$count counted · ${budget.limit} daily limit",fontFamily=GuardMono,color=p.muted,fontSize=10.sp)
                        androidx.compose.material3.TextButton(onClick={expanded=false},modifier=Modifier.align(Alignment.End)){ Text("Dismiss",color=p.accent,fontSize=12.sp) }
                    }
                }
            }
        }
    }

    @Composable
    private fun CooldownOverlayContent(resume: Boolean) {
        val appearance by repository.appearance.collectAsState()
        val p=guardPalette(appearance)
        val active by repository.activeApp.collectAsState()
        val locked by repository.cooldownApp.collectAsState()
        val biometric by repository.biometricOverrideEnabled.collectAsState()
        val counts by repository.todayCounts.collectAsState(initial=emptyList())
        val pkg=locked ?: active
        val name=repository.targetApps.find{it.packageName==pkg}?.appName ?: "This feed"
        val budget=ReelBudget(counts.find{it.appPackageName==pkg}?.reelCount?:0, pkg?.let{repository.getAppLimit(it)}?:0)
        var seconds by remember{mutableLongStateOf((repository.cooldownRemainingMs()+999)/1000)}
        LaunchedEffect(Unit) {
            while(true){
                seconds=(repository.cooldownRemainingMs()+999)/1000
                if(seconds<=0){removeLimitEnforcementOverlay();break}
                delay(1000)
            }
        }
        val time=String.format(java.util.Locale.ROOT,"%02d:%02d",seconds/60,seconds%60)
        GuardTheme(appearance) {
            Box(Modifier.fillMaxSize().background(p.background),contentAlignment=Alignment.Center) {
                Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(28.dp),
                    horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.Center) {
                    Text("REELGUARD / ${appearance.name}",color=p.accent,fontFamily=GuardMono,letterSpacing=2.sp,fontSize=11.sp)
                    Image(painterResource(vesperAsset(appearance,VesperMood.LIMIT)),contentDescription=null,modifier=Modifier.padding(vertical=20.dp).size(158.dp))
                    Text("ALLOWANCE REACHED",color=p.muted,fontFamily=GuardMono,letterSpacing=1.sp,fontSize=10.sp)
                    Text(if(appearance==com.example.data.GuardAppearance.TRACERY)"Time to\ntake a pause." else "Look up.\nLet it rest.",
                        fontFamily=p.display,fontSize=48.sp,lineHeight=49.sp,textAlign=TextAlign.Center,color=p.text,modifier=Modifier.padding(vertical=12.dp))
                    Text("$name: ${budget.used} of ${budget.limit} counted today.",fontFamily=GuardSans,fontSize=13.sp,textAlign=TextAlign.Center,color=p.muted)
                    Text(time,fontFamily=GuardMono,fontSize=42.sp,color=p.accent,modifier=Modifier.padding(top=22.dp,bottom=8.dp))
                    Text("Until the cooldown ends",fontFamily=GuardSans,fontSize=12.sp,color=p.muted)
                    Spacer(Modifier.height(24.dp))
                    Button(onClick={
                        repository.stopSession()
                        removeLimitEnforcementOverlay()
                        val intent=Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        try{startActivity(intent)}catch(_:Exception){}
                    },modifier=Modifier.fillMaxWidth().heightIn(min=48.dp),shape=RoundedCornerShape(9.dp)) { Text("Leave feed",fontFamily=GuardSans,fontWeight=FontWeight.Bold) }
                    Spacer(Modifier.height(9.dp))
                    if(pkg!=null) androidx.compose.material3.OutlinedButton(onClick={
                        if(biometric){
                            startActivity(Intent(this@ReelService,BiometricOverrideActivity::class.java).apply{
                                flags=Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                                putExtra("package_name",pkg)
                            })
                        }else scope.launch{
                            repository.emergencyOverride(pkg,"Manual override (biometric disabled).")
                            removeLimitEnforcementOverlay()
                        }
                    },modifier=Modifier.fillMaxWidth().heightIn(min=46.dp),shape=RoundedCornerShape(9.dp)){
                        Text("Emergency override",fontFamily=GuardSans,color=p.warning)
                    }
                    Text(if(biometric)"Biometric confirmation required." else "Override grants extra allowance and is logged.",fontFamily=GuardSans,color=p.muted,fontSize=11.sp,textAlign=TextAlign.Center,modifier=Modifier.padding(top=10.dp))
                }
            }
        }
    }

    /* ─────────────── Notification ─────────────── */

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "ReelGuard Guard Service",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Ongoing scroll tracking status"
            }
            (getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager)
                .createNotificationChannel(channel)
        }
    }

    private fun createNotification(message: String): Notification {
        val intent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            this, 0, intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("ReelGuard")
            .setContentText(message)
            .setSmallIcon(android.R.drawable.ic_lock_idle_lock)
            .setContentIntent(pendingIntent)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setOngoing(true)
            .build()
    }

    /* ─────────────── Lifecycle ─────────────── */

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (!ReelGuardApplication.isInitialized()) {
            stopSelf()
            return START_NOT_STICKY
        }
        if (intent?.hasExtra("remove_overlay") == true) {
            scope.launch { removeLimitEnforcementOverlay() }
        }
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        hideBubble()
        removeLimitEnforcementOverlay()
        if (::lifecycleRegistry.isInitialized) {
            lifecycleRegistry.currentState = Lifecycle.State.DESTROYED
        }
        job.cancel()
        toneGenerator?.release()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    /** FrameLayout host that provides the tree owners Compose needs. */
    class HostComposeLayout(context: Context) : FrameLayout(context),
        LifecycleOwner, SavedStateRegistryOwner, ViewModelStoreOwner {

        private val lifecycleRegistry = LifecycleRegistry(this)
        private val savedStateRegistryController = SavedStateRegistryController.create(this)
        private val store = ViewModelStore()

        init {
            // WindowManager attaches this FrameLayout as the window root. Compose's
            // lifecycle-aware recomposer looks up the owners from the root, not
            // from its ComposeView child. Tag all three before attaching the view.
            setViewTreeLifecycleOwner(this)
            setViewTreeSavedStateRegistryOwner(this)
            setViewTreeViewModelStoreOwner(this)
            savedStateRegistryController.performAttach()
            savedStateRegistryController.performRestore(null)
            lifecycleRegistry.currentState = Lifecycle.State.RESUMED
        }

        fun handleDestroy() {
            if (lifecycleRegistry.currentState == Lifecycle.State.DESTROYED) return
            lifecycleRegistry.currentState = Lifecycle.State.DESTROYED
            store.clear()
        }

        override val lifecycle: Lifecycle get() = lifecycleRegistry
        override val savedStateRegistry: SavedStateRegistry
            get() = savedStateRegistryController.savedStateRegistry
        override val viewModelStore: ViewModelStore get() = store
    }
}
