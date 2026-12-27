package com.example.service

import android.accessibilityservice.AccessibilityService
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Rect
import android.os.Build
import android.os.PowerManager
import android.os.SystemClock
import android.provider.Settings
import android.util.Log
import android.view.accessibility.AccessibilityEvent
import androidx.core.content.ContextCompat
import com.example.ReelGuardApplication
import com.example.data.ReelRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/** Android keeps this event listener bound; the overlay service is demand-driven. */
class ReelTrackerAccessibilityService : AccessibilityService() {
    private val job = SupervisorJob()
    private val scope = CoroutineScope(Dispatchers.Main + job)
    private val gate = ReelScrollGate()
    private var activePackage: String? = null
    private var cachedRepository: ReelRepository? = null
    private var receiverRegistered = false
    private var lastDiagnostic = 0L
    private val targetPackages = setOf("com.instagram.android", "com.google.android.youtube",
        "com.facebook.katana", "com.zhiliaoapp.musically", "com.snapchat.android")

    private val screenReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            if (intent.action == Intent.ACTION_SCREEN_OFF) idle()
        }
    }

    override fun onCreate() {
        super.onCreate()
        ContextCompat.registerReceiver(this, screenReceiver, IntentFilter(Intent.ACTION_SCREEN_OFF),
            ContextCompat.RECEIVER_NOT_EXPORTED)
        receiverRegistered = true
        isRunning = true
        scope.launch {
            repositoryOrNull()?.isServiceEnabled?.collect { if (!it) idle() }
        }
        scope.launch {
            val repository = repositoryOrNull() ?: return@launch
            repository.appPreferencesRevision.collect {
                activePackage?.let { pkg -> if (!repository.isAppEnabled(pkg)) idle() }
            }
        }
    }

    private fun repositoryOrNull(): ReelRepository? {
        if (cachedRepository == null && ReelGuardApplication.isInitialized()) {
            cachedRepository = ReelGuardApplication.instance.repository
        }
        return cachedRepository
    }

    private fun idle() {
        activePackage = null
        gate.reset()
        repositoryOrNull()?.stopSession()
        ReelService.stop(this)
    }

    private fun enter(repository: ReelRepository, pkg: String, now: Long) {
        if (activePackage != pkg) {
            gate.reset()
            gate.navigation(now)
            activePackage = pkg
            repository.stopSession()
        }
        if (repository.activeApp.value != pkg || !repository.isTrackingActive.value) {
            repository.startSession(pkg)
            if (Settings.canDrawOverlays(this)) {
                // Newer Android versions can deny a background FGS start. Do not crash
                // the accessibility listener; counting remains available.
                try { ReelService.start(this) }
                catch (e: IllegalStateException) { Log.w("ReelGuard", "Overlay service start denied", e) }
                catch (e: SecurityException) { Log.w("ReelGuard", "Overlay permission unavailable", e) }
            }
        }
    }

    @Suppress("DEPRECATION")
    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null) return
        val repository = repositoryOrNull() ?: return
        val pkg = event.packageName?.toString() ?: return
        val cls = event.className?.toString().orEmpty()
        val screenOn = (getSystemService(Context.POWER_SERVICE) as PowerManager).isInteractive
        if (!screenOn || !repository.isServiceEnabled.value) { if (activePackage != null) idle(); return }
        if (pkg == packageName && cls != "com.example.MainActivity") return
        val target = pkg in targetPackages && repository.isAppEnabled(pkg)
        val now = SystemClock.uptimeMillis()

        when (event.eventType) {
            AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED -> {
                if (!target) { if (activePackage != null) idle(); return }
                enter(repository, pkg, now)
                gate.navigation(now)
                scope.launch {
                    if (activePackage == pkg && !Settings.canDrawOverlays(this@ReelTrackerAccessibilityService)
                        && repository.isInCooldown() && repository.isAppExceededToday(pkg) &&
                        activePackage == pkg) performGlobalAction(GLOBAL_ACTION_HOME)
                }
            }
            AccessibilityEvent.TYPE_VIEW_CLICKED -> {
                if (!target || activePackage != pkg) return
                val source = event.source ?: return
                try {
                    if (ReelScrollGate.isCommentOrPanel(source.viewIdResourceName.orEmpty(), cls)) gate.navigation(now)
                } finally { source.recycle() }
            }
            AccessibilityEvent.TYPE_VIEW_SCROLLED -> {
                if (!target) return
                // A stale event from a background app must not wake the foreground overlay.
                val root = rootInActiveWindow ?: return
                val foreground = try { root.packageName?.toString() } finally { root.recycle() }
                if (foreground != pkg) return
                val source = event.source ?: return
                val bounds = Rect()
                val id: String
                val sourceClass: String
                try {
                    source.getBoundsInScreen(bounds)
                    id = source.viewIdResourceName.orEmpty().substringAfterLast('/')
                    sourceClass = source.className?.toString() ?: cls
                } finally { source.recycle() }
                val display = resources.displayMetrics
                val full = bounds.width() >= display.widthPixels * 0.8 &&
                    bounds.height() >= display.heightPixels * 0.65
                val pager = ReelScrollGate.isPager(id, sourceClass, full)
                if (!pager) {
                    if (activePackage == pkg && ReelScrollGate.isCommentOrPanel(id, sourceClass)) gate.navigation(now)
                    diagnostic(now, pkg, id, sourceClass, bounds.height(), event.fromIndex, -1, false)
                    return
                }
                enter(repository, pkg, now)
                val dy = if (Build.VERSION.SDK_INT >= 28) event.scrollDeltaY else -1
                val dx = if (Build.VERSION.SDK_INT >= 28) event.scrollDeltaX else -1
                val accepted = gate.accept(ReelScrollGate.Sample(now, "$pkg:${event.windowId}:$id:$sourceClass", id,
                    sourceClass, full, bounds.height(), event.fromIndex, dx, dy))
                diagnostic(now, pkg, id, sourceClass, bounds.height(), event.fromIndex, dy, accepted)
                if (!accepted) return
                scope.launch {
                    if (activePackage != pkg || repository.activeApp.value != pkg) return@launch
                    val crossed = repository.registerScroll(pkg)
                    if (activePackage == pkg && !Settings.canDrawOverlays(this@ReelTrackerAccessibilityService) &&
                        (crossed || (repository.isInCooldown() && repository.isAppExceededToday(pkg))) &&
                        activePackage == pkg) performGlobalAction(GLOBAL_ACTION_HOME)
                }
            }
        }
    }

    private fun diagnostic(now: Long, pkg: String, id: String, cls: String, height: Int,
                           index: Int, dy: Int, accepted: Boolean) {
        // Rate limited and structural only; no text, video captions, account names or content.
        if (accepted || now - lastDiagnostic >= 800) {
            lastDiagnostic = now
            Log.d("ReelGuardScroll", "pkg=$pkg view=$id class=$cls height=$height index=$index dy=$dy accepted=$accepted")
        }
    }

    override fun onInterrupt() { idle() }
    override fun onServiceConnected() { super.onServiceConnected(); isRunning = true }
    override fun onDestroy() {
        idle()
        if (receiverRegistered) unregisterReceiver(screenReceiver)
        isRunning = false
        job.cancel()
        super.onDestroy()
    }

    companion object {
        @Volatile var isRunning = false
    }
}
