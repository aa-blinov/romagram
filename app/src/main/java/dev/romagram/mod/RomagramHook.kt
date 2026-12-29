package dev.romagram.mod

import android.app.Activity
import android.app.AlertDialog
import android.content.BroadcastReceiver
import android.content.ComponentCallbacks2
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.res.Configuration
import android.graphics.Rect
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.os.Process
import android.os.SystemClock
import android.provider.MediaStore
import android.text.Spanned
import android.text.style.URLSpan
import android.text.util.Linkify
import android.util.Log
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import de.robv.android.xposed.IXposedHookLoadPackage
import de.robv.android.xposed.XC_MethodHook
import de.robv.android.xposed.XposedBridge
import de.robv.android.xposed.XposedHelpers
import de.robv.android.xposed.callbacks.XC_LoadPackage
import org.json.JSONObject
import java.io.File
import java.lang.ref.WeakReference
import java.lang.reflect.Field
import java.lang.reflect.Method
import java.net.HttpURLConnection
import java.net.URI
import java.net.URL
import java.nio.ByteBuffer
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.WeakHashMap
import java.util.concurrent.ArrayBlockingQueue
import java.util.concurrent.BlockingQueue
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.ThreadFactory
import java.util.concurrent.ThreadPoolExecutor
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import java.util.zip.Adler32

class RomagramHook : IXposedHookLoadPackage {
    companion object {
        private const val TAG = "Romagram"
        private const val TARGET_PKG = "com.instagram.android"
        private const val CLONE_PKG = "com.romagram.clone"
        const val ACTION_OPEN_SETTINGS = "dev.romagram.mod.OPEN_SETTINGS"

        // Local sink for analytics requests when "Disable Analytics" is enabled.
        // Connection to 127.0.0.1:9 is refused immediately; no data leaves the device.
        private const val ANALYTICS_SINK_HOST = "http://127.0.0.1:9"
        private const val ANALYTICS_SINK_PIGEON = "$ANALYTICS_SINK_HOST/pigeon_nest"
        private const val ANALYTICS_SINK_EVENTS = "$ANALYTICS_SINK_HOST/logging_client_events"
        private val ANALYTICS_SINK_URI: URI = URI.create("$ANALYTICS_SINK_HOST/blocked")

        private val FILENAME_UNSAFE_REGEX = Regex("[^A-Za-z0-9._-]")

        @Volatile
        private var currentActivity: WeakReference<Activity>? = null

        @Volatile
        private var receiverRegistered = false

        @Volatile
        private var mainProcess = false

        @Volatile
        private var mainProcessClassLoader: ClassLoader? = null

        private val trimCallbackRegistered = AtomicBoolean(false)

        // Conditional optional-hook installation flags (installed only when enabled).
        private val linkifyHookInstalled = AtomicBoolean(false)
        private val swipeHookInstalled = AtomicBoolean(false)
        private val externalBrowserHookInstalled = AtomicBoolean(false)
        private val ghostStoriesHookInstalled = AtomicBoolean(false)
        private val ghostTypingHookInstalled = AtomicBoolean(false)
        private val ghostDirectHookInstalled = AtomicBoolean(false)
        private val requestPathFilterInstalled = AtomicBoolean(false)
        private val analyticsHookInstalled = AtomicBoolean(false)
        private val telemetryHookInstalled = AtomicBoolean(false)
        private val uploadQualityHookInstalled = AtomicBoolean(false)
        private val carouselStartHookInstalled = AtomicBoolean(false)

        @Volatile
        private var analyticsBlockLogged = false

        @Volatile
        private var uploadQualityLogged = false
        private val telemetryBlockedSeen = java.util.Collections.synchronizedSet(HashSet<String>())

        @Volatile
        private var storiesGateLogged = false

        @Volatile
        private var carouselStartLogged = false

        @Volatile
        private var lastPagerLockLogged: Boolean? = null

        @Volatile
        private var linkifyLogged = false

        // Optimization counters for Diagnostics.
        private val dedupHitCount = AtomicInteger(0)
        private val passthroughSkippedCount = AtomicInteger(0)
        private val prefilterFastPathCount = AtomicInteger(0)
        private val memoryTrimCount = AtomicInteger(0)

        // Response pipeline: buffers Tigon response chunks per X.04ol dispatcher
        // instance (there are two dispatcher objects per request sharing one C04fl).
        // The map and its byte budget are bounded so a stalled dispatcher cannot
        // grow memory forever or slow down feed loading.
        private val responseBuffers = LinkedHashMap<Any, ResponseBuffer>()
        // Dispatcher owners passing through unfiltered (non-API, duplicate index-only,
        // or over-budget). Bounded + timestamped by cleanup.
        private val responsePassthroughOwners = LinkedHashMap<Any, Long>()
        private val passthroughRing = IdentityRingCache(64)
        private var lastStaleCleanupAt = 0L
        // Deduplicates response transforms across the two X.04ol dispatchers sharing one X.04fl.
        private val transformDedupCache = TransformDedupCache()
        // Claims index-only requests so only one X.04ol dispatcher buffers them.
        private val claimedIndexRequests = BoundedIdentitySet(128)
        // Ensures each request's media JSON is indexed at most once.
        private val indexedResponseOwners = BoundedIdentitySet(128)
        private val responseLock = Any()
        private var responseBufferBytes = 0L
        private val adDispatchOwner = ThreadLocal<Any?>()
        private const val MAX_BUFFERED_BODY = 8_000_000
        private const val MAX_RESPONSE_BUFFERS = 8
        private const val MAX_RESPONSE_TOTAL_BYTES = 24_000_000L
        private const val STALE_RESPONSE_BUFFER_MS = 20_000L
        // ComponentCallbacks2.TRIM_MEMORY_RUNNING_LOW (deprecated on API 34+, retained for older Android).
        private const val TRIM_LEVEL_RUNNING_LOW = 10

        // Media cache & user directory for the download feature (LRU, process lifetime).
        private const val MAX_CACHED_MEDIA = 300
        private const val MAX_USER_DIRECTORY = 4000
        private val mediaCache = MediaCache(MAX_CACHED_MEDIA)
        private val userDirectory = UserDirectory(MAX_USER_DIRECTORY)

        @Volatile
        private var appContextRef: Context? = null

        // Native menu injection state (identity guard sets are capped so they cannot leak).
        private val mediaMenuInjectedLists = BoundedIdentitySet(256)
        private val reelsInjectedBuilders = BoundedIdentitySet(512)
        private val reelsInjectingGuard = ThreadLocal<Boolean?>()
        private val mimicryMenuInjected = BoundedIdentitySet(128)

        // Cached reflection & resource lookups.
        @Volatile
        private var cachedDownloadIconRes: Int = 0

        @Volatile
        private var cachedLabelLocale: String? = null

        @Volatile
        private var cachedDownloadLabel: String? = null

        private val function0Cache = WeakHashMap<ClassLoader, Any>()
        private val swipePagerCache = WeakHashMap<View, WeakReference<View>>()
        private val pagerLockedState = WeakHashMap<View, Boolean>()

        @Volatile
        private var setUserInputEnabledMethod: Method? = null

        private val unsafeAllocPair: Pair<Any, Method> by lazy(LazyThreadSafetyMode.PUBLICATION) {
            val unsafeCls = Class.forName("sun.misc.Unsafe")
            val f = unsafeCls.getDeclaredField("theUnsafe")
            f.isAccessible = true
            val unsafe = f.get(null)!!
            val m = unsafeCls.getMethod("allocateInstance", Class::class.java)
            unsafe to m
        }

        // Low-power background executors: efficiency-core priority + idle thread spin-down.
        private val bgExecutor = newIdleSingleExecutor("RomagramDex", LinkedBlockingQueue())
        private val indexExecutor = ThreadPoolExecutor(
            1, 1, 15L, TimeUnit.SECONDS,
            ArrayBlockingQueue(4),
            namedBackgroundThreadFactory("RomagramIndex"),
            ThreadPoolExecutor.DiscardOldestPolicy()
        ).apply { allowCoreThreadTimeOut(true) }
        private val downloadExecutor = newIdleSingleExecutor("RomagramDownload", LinkedBlockingQueue())
        private val mainHandler = Handler(Looper.getMainLooper())

        private fun newIdleSingleExecutor(
            name: String,
            queue: BlockingQueue<Runnable>
        ): ThreadPoolExecutor = ThreadPoolExecutor(
            1, 1, 15L, TimeUnit.SECONDS,
            queue,
            namedBackgroundThreadFactory(name)
        ).apply { allowCoreThreadTimeOut(true) }

        private fun namedBackgroundThreadFactory(name: String): ThreadFactory = ThreadFactory { runnable ->
            Thread({
                try {
                    Process.setThreadPriority(Process.THREAD_PRIORITY_BACKGROUND)
                } catch (_: Throwable) {
                }
                runnable.run()
            }, name).apply { isDaemon = true }
        }

        private fun countActiveOptionalHooks(): Int {
            var count = 0
            if (linkifyHookInstalled.get()) count++
            if (swipeHookInstalled.get()) count++
            if (externalBrowserHookInstalled.get()) count++
            if (ghostStoriesHookInstalled.get()) count++
            if (ghostTypingHookInstalled.get()) count++
            if (ghostDirectHookInstalled.get()) count++
            if (requestPathFilterInstalled.get()) count++
            if (analyticsHookInstalled.get()) count++
            if (telemetryHookInstalled.get()) count++
            if (uploadQualityHookInstalled.get()) count++
            if (carouselStartHookInstalled.get()) count++
            return count
        }

        /**
         * Installs optional feature hooks on demand once their preference is
         * enabled. UI-only hooks attach only in the main process so worker
         * processes (such as :mqtt) stay minimal.
         */
        fun syncFeatureHooks(cl: ClassLoader) {
            if (mainProcess) {
                if (RomagramPrefs.isLinkifyCommentsEnabled() &&
                    linkifyHookInstalled.compareAndSet(false, true)
                ) {
                    hookCommentLinkify()
                }
                if (RomagramPrefs.isDisableSwipeEnabled() &&
                    swipeHookInstalled.compareAndSet(false, true)
                ) {
                    hookSwipeNavigation(cl)
                }
                if (RomagramPrefs.isExternalBrowserEnabled() &&
                    externalBrowserHookInstalled.compareAndSet(false, true)
                ) {
                    hookExternalBrowser()
                }
            }
            if (RomagramPrefs.isGhostStoriesEnabled() &&
                ghostStoriesHookInstalled.compareAndSet(false, true)
            ) {
                hookGhostStories(cl)
            }
            if (RomagramPrefs.isGhostTypingEnabled() &&
                ghostTypingHookInstalled.compareAndSet(false, true)
            ) {
                hookGhostTyping(cl)
            }
            if (RomagramPrefs.isGhostDirectEnabled() &&
                ghostDirectHookInstalled.compareAndSet(false, true)
            ) {
                hookGhostDirect(cl)
            }
            if ((RomagramPrefs.isGhostLiveEnabled() ||
                    RomagramPrefs.isGhostStoriesEnabled() ||
                    RomagramPrefs.isGhostDirectEnabled() ||
                    RomagramPrefs.isGhostTypingEnabled() ||
                    RomagramPrefs.isGhostScreenshotEnabled()) &&
                requestPathFilterInstalled.compareAndSet(false, true)
            ) {
                hookRequestPathFilter(cl)
            }
            if (RomagramPrefs.isDisableAnalyticsEnabled()) {
                if (analyticsHookInstalled.compareAndSet(false, true)) {
                    hookAnalytics(cl)
                }
                if (telemetryHookInstalled.compareAndSet(false, true)) {
                    hookTelemetryBlocking(cl)
                }
            }
            if (RomagramPrefs.isHighQualityUploadEnabled() &&
                uploadQualityHookInstalled.compareAndSet(false, true)
            ) {
                hookUploadQuality(cl)
            }
            if (RomagramPrefs.isCarouselStartEnabled() &&
                carouselStartHookInstalled.compareAndSet(false, true)
            ) {
                hookCarouselStart(cl)
            }
        }

        fun runtimeStats(): String {
            val bufferCount: Int
            val bufferBytes: Long
            synchronized(responseLock) {
                bufferCount = responseBuffers.size
                bufferBytes = responseBufferBytes
            }
            return "Response buffers: $bufferCount/$MAX_RESPONSE_BUFFERS (${bufferBytes / 1024} KiB / ${MAX_RESPONSE_TOTAL_BYTES / 1024} KiB), " +
                "media cache: ${mediaCache.size()}/$MAX_CACHED_MEDIA, users: ${userDirectory.size()}/$MAX_USER_DIRECTORY, " +
                "index queue: ${indexExecutor.queue.size}/4, " +
                "optional hooks: ${countActiveOptionalHooks()}/11, " +
                "dedup hits: ${dedupHitCount.get()}, passthrough skips: ${passthroughSkippedCount.get()}, " +
                "prefilter fast-path: ${prefilterFastPathCount.get()}, " +
                "trims: ${memoryTrimCount.get()}"
        }

        fun formatDexDiagnostics(context: Context): String {
            if (DexTargets.lastReport.isEmpty()) {
                DexTargets.loadCachedIfAvailable(context)
            }
            val report = DexTargets.lastReport
            if (report.isEmpty()) {
                return "DexKit scan is on-demand (saves startup CPU and battery).\nTap Rescan to run diagnostics.\n"
            }
            val sb = StringBuilder()
            for (entry in report) {
                sb.append('\n').append("[").append(entry.name).append("] ")
                    .append(entry.descriptors.size).append(" cached\n")
                entry.descriptors.take(3).forEach { sb.append(" • ").append(it).append('\n') }
            }
            return sb.toString()
        }

        private fun findFieldCached(cls: Class<*>, name: String): Field? = try {
            XposedHelpers.findField(cls, name)
        } catch (_: Throwable) {
            null
        }

        private fun findMethodCached(cls: Class<*>, name: String, vararg paramTypes: Class<*>): Method? = try {
            XposedHelpers.findMethodExact(cls, name, *paramTypes)
        } catch (_: Throwable) {
            null
        }

        private fun hookExternalBrowser() {
            val hook = object : XC_MethodHook() {
                override fun beforeHookedMethod(param: MethodHookParam) {
                    redirectToExternalBrowser(param)
                }
            }
            runSafe("Activity.startActivity external browser") {
                XposedHelpers.findAndHookMethod(Activity::class.java, "startActivity", Intent::class.java, hook)
                XposedHelpers.findAndHookMethod(Activity::class.java, "startActivity", Intent::class.java, Bundle::class.java, hook)
            }
        }

        private fun redirectToExternalBrowser(param: XC_MethodHook.MethodHookParam) {
            if (!RomagramPrefs.isExternalBrowserEnabled()) return
            val original = param.args.getOrNull(0) as? Intent ?: return
            val data = original.data ?: return
            val scheme = data.scheme?.lowercase(Locale.US)
            if (scheme != "http" && scheme != "https") return
            val component = original.component?.className
            val inAppBrowser = component != null &&
                (component.contains("inappbrowser") || component.contains("BrowserLite"))
            val instagramShim = data.host == "l.instagram.com"
            if (!inAppBrowser && !instagramShim) return
            val target = if (instagramShim) data.getQueryParameter("u") else data.toString()
            if (target.isNullOrEmpty()) return
            if (!target.startsWith("http://", ignoreCase = true) &&
                !target.startsWith("https://", ignoreCase = true)
            ) return
            val external = Intent(Intent.ACTION_VIEW, Uri.parse(target)).apply {
                addCategory(Intent.CATEGORY_BROWSABLE)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            param.args[0] = external
            Log.i(TAG, "Opened link in external browser: ${Uri.parse(target).host}")
        }

        private fun hookCommentLinkify() {
            runSafe("TextView.setText linkify") {
                XposedHelpers.findAndHookMethod(
                    TextView::class.java,
                    "setText",
                    CharSequence::class.java,
                    TextView.BufferType::class.java,
                    object : XC_MethodHook() {
                        override fun afterHookedMethod(param: MethodHookParam) {
                            if (!RomagramPrefs.isLinkifyCommentsEnabled()) return
                            val tv = param.thisObject as? TextView ?: return
                            if (tv is EditText) return
                            val text = param.args[0] as? CharSequence ?: return
                            if (text.length < 12) return
                            if (!text.contains("http://") && !text.contains("https://")) return
                            // Linkify.addLinks() calls setText() again with the linkified Spannable;
                            // skip texts that already carry URLSpan to avoid re-entrant loops.
                            if (hasUrlSpans(text)) return
                            tv.linksClickable = true
                            Linkify.addLinks(tv, Linkify.WEB_URLS)
                            if (!linkifyLogged) {
                                linkifyLogged = true
                                Log.i(TAG, "Linkified TextView with URL")
                            }
                        }
                    }
                )
            }
        }

        private fun hasUrlSpans(text: CharSequence): Boolean {
            if (text !is Spanned) return false
            return text.getSpans(0, text.length, URLSpan::class.java).isNotEmpty()
        }

        private fun hookSwipeNavigation(cl: ClassLoader) {
            runSafe("SwipeNavigationContainer.onTouchEvent") {
                val cls = XposedHelpers.findClass(
                    "com.instagram.ui.swipenavigation.container.SwipeNavigationContainer",
                    cl
                )
                XposedHelpers.findAndHookMethod(
                    cls,
                    "onTouchEvent",
                    MotionEvent::class.java,
                    object : XC_MethodHook() {
                        override fun beforeHookedMethod(param: MethodHookParam) {
                            syncSwipePager(param)
                            if (RomagramPrefs.isDisableSwipeEnabled()) {
                                param.result = false
                            }
                        }
                    }
                )
                // Swipe tab navigation is driven from onInterceptTouchEvent but the
                // actual pager is a ViewPager2 child (swipeable_tab_view_pager), so
                // its user input must be disabled as well.
                XposedHelpers.findAndHookMethod(
                    cls,
                    "onInterceptTouchEvent",
                    MotionEvent::class.java,
                    object : XC_MethodHook() {
                        override fun beforeHookedMethod(param: MethodHookParam) {
                            syncSwipePager(param)
                            if (RomagramPrefs.isDisableSwipeEnabled()) {
                                param.result = false
                            }
                        }
                    }
                )
            }
        }

        private fun syncSwipePager(param: XC_MethodHook.MethodHookParam) {
            val event = param.args.getOrNull(0) as? MotionEvent ?: return
            if (event.actionMasked != MotionEvent.ACTION_DOWN) return
            val container = param.thisObject as? View ?: return
            var pager = swipePagerCache[container]?.get()
            if (pager == null || !pager.isAttachedToWindow) {
                pager = findViewPager2(container) ?: return
                swipePagerCache[container] = WeakReference(pager)
                pagerLockedState.remove(pager)
            }
            val disabled = RomagramPrefs.isDisableSwipeEnabled()
            if (pagerLockedState[pager] == disabled) return
            try {
                val method = setUserInputEnabledMethod ?: findMethodCached(
                    pager.javaClass,
                    "setUserInputEnabled",
                    Boolean::class.javaPrimitiveType!!
                )?.also { setUserInputEnabledMethod = it }
                if (method != null) {
                    method.invoke(pager, !disabled)
                } else {
                    XposedHelpers.callMethod(pager, "setUserInputEnabled", !disabled)
                }
                pagerLockedState[pager] = disabled
                if (lastPagerLockLogged != disabled) {
                    lastPagerLockLogged = disabled
                    Log.i(TAG, "Swipe tab pager userInputEnabled=${!disabled}")
                }
            } catch (t: Throwable) {
                Log.w(TAG, "Swipe pager sync failed: ${t.javaClass.simpleName}: ${t.message}")
            }
        }

        private fun findViewPager2(view: View): View? {
            if (view.javaClass.name == "androidx.viewpager2.widget.ViewPager2") return view
            if (view is ViewGroup) {
                for (i in 0 until view.childCount) {
                    val found = findViewPager2(view.getChildAt(i))
                    if (found != null) return found
                }
            }
            return null
        }

        private fun hookGhostStories(cl: ClassLoader) {
            runSafe("X.01ga.A0B stories seen gate") {
                val cls = XposedHelpers.findClass("X.01ga", cl)
                XposedBridge.hookAllMethods(cls, "A0B", object : XC_MethodHook() {
                    override fun afterHookedMethod(param: MethodHookParam) {
                        if (RomagramPrefs.isGhostStoriesEnabled()) {
                            param.result = true
                            if (!storiesGateLogged) {
                                storiesGateLogged = true
                                Log.i(TAG, "Forced stories seen-state gate (media/seen skipped)")
                            }
                        }
                    }
                })
            }
        }

        private fun hookCarouselStart(cl: ClassLoader) {
            runSafe("X.01u0.A0f carousel start first") {
                val cls = XposedHelpers.findClass("X.01u0", cl)
                XposedBridge.hookAllMethods(cls, "A0f", object : XC_MethodHook() {
                    override fun beforeHookedMethod(param: MethodHookParam) {
                        if (!RomagramPrefs.isCarouselStartEnabled()) return
                        param.result = null
                        if (!carouselStartLogged) {
                            carouselStartLogged = true
                            Log.i(TAG, "Carousel Start First active")
                        }
                    }
                })
            }
        }

        private fun hookGhostTyping(cl: ClassLoader) {
            runSafe("X.03Yu.A0R typing indicator") {
                val cls = XposedHelpers.findClass("X.03Yu", cl)
                XposedBridge.hookAllMethods(cls, "A0R", object : XC_MethodHook() {
                    override fun beforeHookedMethod(param: MethodHookParam) {
                        if (!RomagramPrefs.isGhostTypingEnabled()) return
                        if (param.args.size == 1 && param.args[0] == true) {
                            param.result = null
                            Log.i(TAG, "Suppressed typing indicator (indicate_activity)")
                        }
                    }
                })
            }
        }

        private fun hookGhostDirect(cl: ClassLoader) {
            runSafe("X.0Arh.A0A mark_thread_seen") {
                val cls = XposedHelpers.findClass("X.0Arh", cl)
                XposedBridge.hookAllMethods(cls, "A0A", object : XC_MethodHook() {
                    override fun beforeHookedMethod(param: MethodHookParam) {
                        if (!RomagramPrefs.isGhostDirectEnabled()) return
                        if (param.args.size == 5) {
                            param.result = null
                            Log.i(TAG, "Suppressed direct mark_thread_seen")
                        }
                    }
                })
            }
        }

        private fun hookRequestPathFilter(cl: ClassLoader) {
            runSafe("X.08e6.A0O request path filter") {
                val cls = XposedHelpers.findClass("X.08e6", cl)
                XposedBridge.hookAllMethods(cls, "A0O", object : XC_MethodHook() {
                    override fun beforeHookedMethod(param: MethodHookParam) {
                        if (param.args.size != 2) return
                        val fmt = param.args[0] as? String ?: return
                        val reason = GhostModeRules.shouldBlockRequestPath(
                            path = fmt,
                            ghostLive = RomagramPrefs.isGhostLiveEnabled(),
                            ghostStories = RomagramPrefs.isGhostStoriesEnabled(),
                            ghostDirect = RomagramPrefs.isGhostDirectEnabled(),
                            ghostTyping = RomagramPrefs.isGhostTypingEnabled(),
                            ghostScreenshot = RomagramPrefs.isGhostScreenshotEnabled()
                        ) ?: return
                        param.args[0] = ""
                        Log.i(TAG, "Neutralized ghost request [$reason]")
                    }
                })
            }
        }

        private fun hookAnalytics(cl: ClassLoader) {
            runSafe("X.06ju.A01 analytics endpoint") {
                val cls = XposedHelpers.findClass("X.06ju", cl)
                XposedBridge.hookAllMethods(cls, "A01", object : XC_MethodHook() {
                    override fun beforeHookedMethod(param: MethodHookParam) {
                        if (!RomagramPrefs.isDisableAnalyticsEnabled()) return
                        val pigeon = param.args.size > 1 && param.args[1] == true
                        param.result = if (pigeon) ANALYTICS_SINK_PIGEON else ANALYTICS_SINK_EVENTS
                        logTelemetryBlocked("analytics-url", if (pigeon) "pigeon_nest" else "logging_client_events")
                        if (!analyticsBlockLogged) {
                            analyticsBlockLogged = true
                            Log.i(TAG, "Analytics endpoints redirected to local sink")
                        }
                    }
                })
            }
            runSafe("X.06jv.A00 telemetry host builder") {
                val cls = XposedHelpers.findClass("X.06jv", cl)
                XposedBridge.hookAllMethods(cls, "A00", object : XC_MethodHook() {
                    override fun beforeHookedMethod(param: MethodHookParam) {
                        if (!RomagramPrefs.isDisableAnalyticsEnabled()) return
                        if (param.args.size < 2) return
                        val pigeon = param.args[1] == true
                        param.result = if (pigeon) ANALYTICS_SINK_PIGEON else ANALYTICS_SINK_EVENTS
                        logTelemetryBlocked("telemetry-host", if (pigeon) "pigeon_nest" else "logging_client_events")
                    }
                })
            }
        }

        private fun logTelemetryBlocked(kind: String, endpoint: String) {
            val safe = endpoint.substringBefore('?').take(140)
            val key = "$kind:$safe"
            synchronized(telemetryBlockedSeen) {
                if (telemetryBlockedSeen.size < 80 && telemetryBlockedSeen.add(key)) {
                    Log.i(TAG, "Telemetry blocked [$kind]: $safe")
                }
            }
        }

        private fun hookTelemetryBlocking(cl: ClassLoader) {
            // Every Tigon request (async API, sync HTTP, analytics2 uploader) is built as X.04fl.
            // Rewrite telemetry URLs to a closed localhost port before they are sent.
            runSafe("X.04fl telemetry URL blocker") {
                val flCls = XposedHelpers.findClass("X.04fl", cl)
                val fA07 = findFieldCached(flCls, "A07")
                val fA08 = findFieldCached(flCls, "A08")
                val fA09 = findFieldCached(flCls, "A09")
                XposedBridge.hookAllConstructors(flCls, object : XC_MethodHook() {
                    override fun afterHookedMethod(param: MethodHookParam) {
                        val ghostAny = RomagramPrefs.isGhostLiveEnabled() ||
                            RomagramPrefs.isGhostStoriesEnabled() ||
                            RomagramPrefs.isGhostDirectEnabled() ||
                            RomagramPrefs.isGhostTypingEnabled() ||
                            RomagramPrefs.isGhostScreenshotEnabled()
                        val blockAnalytics = RomagramPrefs.isDisableAnalyticsEnabled()
                        if (!ghostAny && !blockAnalytics) return
                        val fl = param.thisObject ?: return
                        val uri = try {
                            (if (fA09 != null) fA09.get(fl) else XposedHelpers.getObjectField(fl, "A09")) as? URI
                        } catch (_: Throwable) {
                            null
                        } ?: return
                        val host = uri.host
                        if (host == "127.0.0.1") return
                        val rawPath = uri.rawPath
                        if (ghostAny) {
                            val ghostReason = GhostModeRules.shouldBlockRequestPath(
                                path = rawPath,
                                ghostLive = RomagramPrefs.isGhostLiveEnabled(),
                                ghostStories = RomagramPrefs.isGhostStoriesEnabled(),
                                ghostDirect = RomagramPrefs.isGhostDirectEnabled(),
                                ghostTyping = RomagramPrefs.isGhostTypingEnabled(),
                                ghostScreenshot = RomagramPrefs.isGhostScreenshotEnabled()
                            )
                            if (ghostReason != null) {
                                try {
                                    if (fA08 != null && fA09 != null && fA07 != null) {
                                        fA08.set(fl, ANALYTICS_SINK_URI)
                                        fA09.set(fl, ANALYTICS_SINK_URI)
                                        fA07.set(fl, ANALYTICS_SINK_URI.toString())
                                    } else {
                                        XposedHelpers.setObjectField(fl, "A08", ANALYTICS_SINK_URI)
                                        XposedHelpers.setObjectField(fl, "A09", ANALYTICS_SINK_URI)
                                        XposedHelpers.setObjectField(fl, "A07", ANALYTICS_SINK_URI.toString())
                                    }
                                    Log.i(TAG, "Tigon ghost blocked [$ghostReason]: $rawPath")
                                    return
                                } catch (t: Throwable) {
                                    Log.w(TAG, "Ghost URL rewrite failed: ${t.javaClass.simpleName}: ${t.message}")
                                }
                            }
                        }
                        if (!blockAnalytics) return
                        if (!TelemetryUrlFilter.isTelemetryUri(host, rawPath)) return
                        try {
                            if (fA08 != null && fA09 != null && fA07 != null) {
                                fA08.set(fl, ANALYTICS_SINK_URI)
                                fA09.set(fl, ANALYTICS_SINK_URI)
                                fA07.set(fl, ANALYTICS_SINK_URI.toString())
                            } else {
                                XposedHelpers.setObjectField(fl, "A08", ANALYTICS_SINK_URI)
                                XposedHelpers.setObjectField(fl, "A09", ANALYTICS_SINK_URI)
                                XposedHelpers.setObjectField(fl, "A07", ANALYTICS_SINK_URI.toString())
                            }
                            logTelemetryBlocked("tigon", uri.toString())
                        } catch (t: Throwable) {
                            Log.w(TAG, "Telemetry URL rewrite failed: ${t.javaClass.simpleName}: ${t.message}")
                        }
                    }
                })
            }
            // MQTT analytics endpoint (X.06BQ.A0S) defaults to graph.facebook.com/logging_client_events.
            runSafe("X.06BQ mqtt analytics endpoint") {
                val cfgCls = XposedHelpers.findClass("X.06BQ", cl)
                val fA0S = findFieldCached(cfgCls, "A0S")
                XposedBridge.hookAllConstructors(cfgCls, object : XC_MethodHook() {
                    override fun afterHookedMethod(param: MethodHookParam) {
                        if (!RomagramPrefs.isDisableAnalyticsEnabled()) return
                        val cfg = param.thisObject ?: return
                        val url = try {
                            (if (fA0S != null) fA0S.get(cfg) else XposedHelpers.getObjectField(cfg, "A0S")) as? String
                        } catch (_: Throwable) {
                            null
                        } ?: return
                        if (url.contains("logging_client_events") || TelemetryUrlFilter.isTelemetryUrl(url)) {
                            try {
                                if (fA0S != null) {
                                    fA0S.set(cfg, ANALYTICS_SINK_EVENTS)
                                } else {
                                    XposedHelpers.setObjectField(cfg, "A0S", ANALYTICS_SINK_EVENTS)
                                }
                                logTelemetryBlocked("mqtt-config", url)
                            } catch (t: Throwable) {
                                Log.w(TAG, "MQTT analytics rewrite failed: ${t.javaClass.simpleName}: ${t.message}")
                            }
                        }
                    }
                })
            }
            // Early crash/error telemetry ping uses HttpURLConnection directly (bypassing Tigon).
            for ((clsName, label) in listOf("X.00Zl" to "debug_ping", "X.0LAb" to "appstartup_ping")) {
                runSafe("$clsName telemetry early ping") {
                    val pingCls = XposedHelpers.findClass(clsName, cl)
                    XposedBridge.hookAllMethods(pingCls, "run", object : XC_MethodHook() {
                        override fun beforeHookedMethod(param: MethodHookParam) {
                            if (!RomagramPrefs.isDisableAnalyticsEnabled()) return
                            param.result = null
                            logTelemetryBlocked("early-ping", label)
                        }
                    })
                }
            }
        }

        private fun hookUploadQuality(cl: ClassLoader) {
            runSafe("X.0BW4 high quality media upload flag") {
                val cls = XposedHelpers.findClass("X.0BW4", cl)
                XposedBridge.hookAllMethods(cls, "A00", object : XC_MethodHook() {
                    override fun beforeHookedMethod(param: MethodHookParam) {
                        if (!RomagramPrefs.isHighQualityUploadEnabled()) return
                        param.result = true
                    }
                })
            }
            runSafe("X.0gNr upload video bitrate boost") {
                val cls = XposedHelpers.findClass("X.0gNr", cl)
                val fA02 = XposedHelpers.findClassIfExists("X.0fde", cl)?.let { findFieldCached(it, "A02") }
                XposedBridge.hookAllMethods(cls, "A07", object : XC_MethodHook() {
                    override fun afterHookedMethod(param: MethodHookParam) {
                        if (!RomagramPrefs.isHighQualityUploadEnabled()) return
                        val fde = param.args.getOrNull(0) ?: return
                        val params = try {
                            if (fA02 != null) fA02.get(fde) else XposedHelpers.getObjectField(fde, "A02")
                        } catch (_: Throwable) {
                            null
                        } ?: return
                        try {
                            val target = 12_000_000
                            val oldBase = XposedHelpers.getIntField(params, "A01")
                            val oldMain = XposedHelpers.getIntField(params, "A04")
                            val newBase = maxOf(oldBase, target)
                            val newMain = maxOf(oldMain, target)
                            XposedHelpers.setIntField(params, "A01", newBase)
                            XposedHelpers.setIntField(params, "A04", newMain)
                            if (!uploadQualityLogged) {
                                uploadQualityLogged = true
                                Log.i(TAG, "High Quality Upload: video bitrate $oldBase/$oldMain -> $newBase/$newMain bps")
                            }
                        } catch (t: Throwable) {
                            Log.w(TAG, "Upload bitrate boost failed: ${t.javaClass.simpleName}: ${t.message}")
                        }
                    }
                })
            }
        }

        private inline fun runSafe(label: String, block: () -> Unit) {
            try {
                block()
                Log.i(TAG, "Hook OK: $label")
            } catch (t: Throwable) {
                Log.w(TAG, "Hook SKIP [$label]: ${t.javaClass.simpleName}: ${t.message}")
            }
        }
    }

    override fun handleLoadPackage(lpparam: XC_LoadPackage.LoadPackageParam) {
        if (lpparam.packageName != TARGET_PKG && lpparam.packageName != CLONE_PKG) return
        Log.i(TAG, "Loaded in ${lpparam.packageName} (process=${lpparam.processName})")
        XposedBridge.log("[$TAG] Loaded in ${lpparam.packageName} (${lpparam.processName})")

        val isMainProcess = lpparam.processName == null || lpparam.processName == lpparam.packageName
        mainProcess = isMainProcess
        if (isMainProcess) {
            mainProcessClassLoader = lpparam.classLoader
            RomagramPrefs.setChangeListener { key, enabled ->
                if (key == RomagramPrefs.KEY_BACKGROUND_SAVER || key == RomagramPrefs.KEY_DISABLE_FBNS_MQTT) {
                    appContextRef?.let { ctx -> bgExecutor.execute { BackgroundSaver.apply(ctx) } }
                } else if (enabled) {
                    mainProcessClassLoader?.let { syncFeatureHooks(it) }
                }
            }
        }

        // Always-on core hooks only; optional features install on demand in syncFeatureHooks().
        hookAppShell(lpparam)
        if (isMainProcess) {
            hookActivityLifecycle()
            hookActionBarLongPress(lpparam.classLoader)
            hookSettingsEntry(lpparam.classLoader)
            hookBrandDownloadIcon()
            hookNativeMenus(lpparam.classLoader)
        }
        hookAdResponseFilter(lpparam.classLoader)
    }

    private fun getCachedFunction0(cl: ClassLoader): Any {
        synchronized(function0Cache) {
            function0Cache[cl]?.let { return it }
            val fnIface = XposedHelpers.findClass("kotlin.jvm.functions.Function0", cl)
            val unitCls = XposedHelpers.findClass("kotlin.Unit", cl)
            val unit = XposedHelpers.getStaticObjectField(unitCls, "INSTANCE")
            val proxy = java.lang.reflect.Proxy.newProxyInstance(
                cl,
                arrayOf(fnIface),
                java.lang.reflect.InvocationHandler { p, method, _ ->
                    when (method.name) {
                        "invoke" -> unit
                        "toString" -> "RomagramDownloadRowAction"
                        "hashCode" -> System.identityHashCode(p)
                        "equals" -> false
                        else -> null
                    }
                }
            )
            function0Cache[cl] = proxy
            return proxy
        }
    }

    // Story "More" menu (MimicryMenuBottomSheetFragment, X.0R5p) is a generic row sheet.
    // Prepend a "Download" row into its row list and intercept clicks on it in the row callback.
    private fun hookMimicryMenu(cl: ClassLoader) {
        runSafe("X.0R5p mimicry menu Download row") {
            val fragmentCls = XposedHelpers.findClass("X.0R5p", cl)
            val rowCls = XposedHelpers.findClass("X.0JCi", cl)
            val cbIface = XposedHelpers.findClass("X.0faA", cl)
            val fnIface = XposedHelpers.findClass("kotlin.jvm.functions.Function0", cl)
            val imageUrlCls = XposedHelpers.findClass("com.instagram.common.typedurl.ImageUrl", cl)
            val dfCls = XposedHelpers.findClass("X.0D7l", cl)
            val krzCls = XposedHelpers.findClass("X.0KRZ", cl)
            val fFragA01 = findFieldCached(fragmentCls, "A01")
            val fFragA00 = findFieldCached(fragmentCls, "A00")
            val fRowA0A = findFieldCached(rowCls, "A0A")
            val ctor = XposedHelpers.findConstructorExact(
                rowCls,
                dfCls, imageUrlCls, krzCls,
                Integer::class.java, Integer::class.java, Integer::class.java, Integer::class.java,
                String::class.java, String::class.java, String::class.java,
                fnIface, Int::class.javaPrimitiveType,
                Boolean::class.javaPrimitiveType, Boolean::class.javaPrimitiveType,
                Boolean::class.javaPrimitiveType, Boolean::class.javaPrimitiveType,
                Boolean::class.javaPrimitiveType, Boolean::class.javaPrimitiveType
            )
            val injectedRows = BoundedIdentitySet(256)

            XposedBridge.hookAllMethods(fragmentCls, "onViewCreated", object : XC_MethodHook() {
                override fun beforeHookedMethod(param: MethodHookParam) {
                    val fragment = param.thisObject ?: return
                    if (!mimicryMenuInjected.addIfAbsent(fragment)) return
                    try {
                        val oldList = (if (fFragA01 != null) fFragA01.get(fragment) else XposedHelpers.getObjectField(fragment, "A01")) as? List<*> ?: return
                        val viewCtx = (param.args.getOrNull(0) as? View)?.context
                        val label = localizedDownloadLabel(viewCtx ?: appContextRef)
                        val iconRes = downloadIconRes(viewCtx ?: appContextRef)
                        for (r in oldList) {
                            if (r == null) continue
                            val title = try {
                                (if (fRowA0A != null) fRowA0A.get(r) else XposedHelpers.getObjectField(r, "A0A")) as? String
                            } catch (_: Throwable) {
                                null
                            }
                            if (title == label) return
                        }
                        val row = ctor.newInstance(
                            null, null, null,
                            null, null, null, null,
                            label, "", null,
                            getCachedFunction0(cl), iconRes,
                            false, false, false, true, false, false
                        )
                        injectedRows.add(row)
                        val newList = ArrayList<Any>(oldList.size + 1)
                        newList.add(row)
                        for (x in oldList) if (x != null) newList.add(x)
                        if (fFragA01 != null) fFragA01.set(fragment, newList) else XposedHelpers.setObjectField(fragment, "A01", newList)

                        val origCb = try {
                            if (fFragA00 != null) fFragA00.get(fragment) else XposedHelpers.getObjectField(fragment, "A00")
                        } catch (_: Throwable) {
                            null
                        }
                        val wrapper = java.lang.reflect.Proxy.newProxyInstance(
                            cl,
                            arrayOf(cbIface),
                            java.lang.reflect.InvocationHandler { _, method, args ->
                                if (method.name == "G99" && args != null && args.isNotEmpty() && injectedRows.contains(args[0])) {
                                    val act = try {
                                        XposedHelpers.callMethod(fragment, "getActivity") as? Activity
                                    } catch (_: Throwable) {
                                        null
                                    } ?: currentActivity?.get()
                                    if (act != null) {
                                        mainHandler.postDelayed({ onDownloadButtonClick(act) }, 250)
                                    }
                                    return@InvocationHandler null
                                }
                                if (origCb != null) {
                                    try {
                                        return@InvocationHandler method.invoke(origCb, *(args ?: emptyArray()))
                                    } catch (t: Throwable) {
                                        val cause = (t as? java.lang.reflect.InvocationTargetException)?.targetException ?: t
                                        throw cause
                                    }
                                }
                                null
                            }
                        )
                        if (fFragA00 != null) fFragA00.set(fragment, wrapper) else XposedHelpers.setObjectField(fragment, "A00", wrapper)
                        Log.i(TAG, "Injected Download into mimicry bottom sheet (label=$label, icon=$iconRes)")
                    } catch (t: Throwable) {
                        Log.w(TAG, "Mimicry menu inject failed: ${t.javaClass.simpleName}: ${t.message}")
                    }
                }
            })
            val adapterCls = XposedHelpers.findClass("X.0HUf", cl)
            val fAdapterA02 = findFieldCached(adapterCls, "A02")
            XposedBridge.hookAllMethods(adapterCls, "A0c", object : XC_MethodHook() {
                override fun afterHookedMethod(param: MethodHookParam) {
                    try {
                        val pos = param.args.getOrNull(1) as? Int ?: return
                        val list = (if (fAdapterA02 != null) fAdapterA02.get(param.thisObject) else XposedHelpers.getObjectField(param.thisObject, "A02")) as? List<*> ?: return
                        val row = list.getOrNull(pos) ?: return
                        if (!injectedRows.contains(row)) return
                        val holder = param.args.getOrNull(0) ?: return
                        val iconView = XposedHelpers.getObjectField(holder, "A01") as? ImageView ?: return
                        iconView.setImageBitmap(BrandAssets.downloadIcon())
                        iconView.scaleType = ImageView.ScaleType.FIT_CENTER
                        iconView.imageTintList = null
                        iconView.setColorFilter(null)
                    } catch (t: Throwable) {
                        Log.w(TAG, "Mimicry brand icon failed: ${t.javaClass.simpleName}: ${t.message}")
                    }
                }
            })
        }
    }

    private fun allocateInstance(clazz: Class<*>): Any {
        val (unsafe, method) = unsafeAllocPair
        return method.invoke(unsafe, clazz)!!
    }

    private fun localizedDownloadLabel(context: Context?): String {
        val res = context?.resources
        val locale = if (res != null && !res.configuration.locales.isEmpty) {
            res.configuration.locales.get(0)
        } else {
            Locale.getDefault()
        }
        val tag = locale.toLanguageTag()
        if (tag == cachedLabelLocale) {
            cachedDownloadLabel?.let { return it }
        }
        var resolved: String? = null
        if (res != null) {
            // IG 459 native "Download" string used by MediaOption.Option.DOWNLOAD
            try {
                val s = res.getString(2131958248)
                if (s.isNotBlank()) resolved = s
            } catch (_: Throwable) {
            }
            if (resolved == null) {
                try {
                    val pkg = context.packageName
                    val id = res.getIdentifier("download", "string", pkg)
                        .takeIf { it != 0 }
                        ?: if (pkg != TARGET_PKG) res.getIdentifier("download", "string", TARGET_PKG) else 0
                    if (id != 0) {
                        val s = res.getString(id)
                        if (s.isNotBlank()) resolved = s
                    }
                } catch (_: Throwable) {
                }
            }
        }
        val finalLabel = resolved ?: when (locale.language.lowercase(Locale.US)) {
            "ru" -> "Скачать"
            "uk" -> "Завантажити"
            "be" -> "Спампаваць"
            "kk" -> "Жүктеп алу"
            "ky" -> "Жүктөп алуу"
            "uz" -> "Yuklab olish"
            "az" -> "Yüklə"
            "de" -> "Herunterladen"
            "fr" -> "Télécharger"
            "es" -> "Descargar"
            "it" -> "Scarica"
            "pt" -> "Baixar"
            "nl" -> "Downloaden"
            "pl" -> "Pobierz"
            "cs" -> "Stáhnout"
            "sk" -> "Stiahnuť"
            "sv" -> "Ladda ner"
            "tr" -> "İndir"
            "id" -> "Unduh"
            "vi" -> "Tải xuống"
            "ar" -> "تنزيل"
            "fa" -> "دانلود"
            "he" -> "הורדה"
            "hi" -> "डाउनलोड"
            "zh" -> "下载"
            "ja" -> "ダウンロード"
            "ko" -> "다운로드"
            else -> "Download"
        }
        cachedLabelLocale = tag
        cachedDownloadLabel = finalLabel
        return finalLabel
    }

    private fun downloadIconRes(context: Context?): Int {
        val cached = cachedDownloadIconRes
        if (cached != 0) return cached
        var resolved = 0
        if (context != null) {
            try {
                val res = context.resources
                val pkg = context.packageName
                resolved = res.getIdentifier("instagram_download_outline_24", "drawable", pkg)
                    .takeIf { it != 0 }
                    ?: if (pkg != TARGET_PKG) res.getIdentifier("instagram_download_outline_24", "drawable", TARGET_PKG) else 0
            } catch (_: Throwable) {
            }
        }
        val result = if (resolved != 0) resolved else 2131234847
        cachedDownloadIconRes = result
        return result
    }

    private fun hookNativeMenus(cl: ClassLoader) {
        try {
            val optionCls = XposedHelpers.findClass(
                "com.instagram.feed.media.mediaoption.MediaOption\$Option",
                cl
            )
            val downloadOpt = XposedHelpers.getStaticObjectField(optionCls, "DOWNLOAD")
            val copyLinkOpt = XposedHelpers.getStaticObjectField(optionCls, "COPY_LINK")

            // 1) MediaOptionsOverflowMenuCreator (X.0nel): prepend "Download" to any option list once
            runSafe("X.0nel media menu Download item") {
                val creatorCls = XposedHelpers.findClass("X.0nel", cl)
                val itemCls = XposedHelpers.findClass("X.0Pkh", cl)
                val fItemA00 = findFieldCached(itemCls, "A00")
                val fItemA01 = findFieldCached(itemCls, "A01")
                val fItemA02 = findFieldCached(itemCls, "A02")
                val fItemA03 = findFieldCached(itemCls, "A03")
                XposedBridge.hookAllMethods(creatorCls, "A00", object : XC_MethodHook() {
                    override fun beforeHookedMethod(param: MethodHookParam) {
                        val opt = param.args.getOrNull(1) ?: return
                        if (opt !== downloadOpt) return
                        val list = param.args.getOrNull(5) as? ArrayList<*> ?: return
                        if (mediaMenuInjectedLists.contains(list)) {
                            // We already prepended our own Download entry.
                            param.result = null
                        }
                    }

                    override fun afterHookedMethod(param: MethodHookParam) {
                        val list = param.args.getOrNull(5) as? ArrayList<*> ?: return
                        if (!mediaMenuInjectedLists.addIfAbsent(list)) return
                        for (existing in list) {
                            val eo = try {
                                if (fItemA01 != null) fItemA01.get(existing) else XposedHelpers.getObjectField(existing, "A01")
                            } catch (_: Throwable) {
                                null
                            }
                            if (eo === downloadOpt) return
                        }
                        try {
                            // X.0Pkh has no real constructor (D8 code allocates it and
                            // calls Object.<init> directly), so allocate without ctor.
                            val item = allocateInstance(itemCls)
                            val creator = param.args.getOrNull(2)
                            val ctx = try {
                                XposedHelpers.getObjectField(creator, "A02") as? Context
                            } catch (_: Throwable) {
                                null
                            } ?: appContextRef
                            val label = localizedDownloadLabel(ctx)
                            val style = param.args.getOrNull(0)
                            if (fItemA00 != null && fItemA01 != null && fItemA02 != null && fItemA03 != null) {
                                fItemA01.set(item, downloadOpt)
                                fItemA02.set(item, label)
                                fItemA00.set(item, style)
                                fItemA03.setBoolean(item, false)
                            } else {
                                XposedHelpers.setObjectField(item, "A01", downloadOpt)
                                XposedHelpers.setObjectField(item, "A02", label)
                                XposedHelpers.setObjectField(item, "A00", style)
                                XposedHelpers.setBooleanField(item, "A03", false)
                            }
                            @Suppress("UNCHECKED_CAST")
                            (list as ArrayList<Any>).add(0, item)
                            Log.i(TAG, "Injected Download into media option menu")
                        } catch (t: Throwable) {
                            Log.w(TAG, "Menu inject failed: ${t.javaClass.simpleName}: ${t.message}")
                        }
                    }
                })
            }

            // 1b) X.0nBz filters the overflow sheet by a whitelist of options;
            // allow our DOWNLOAD item through it.
            runSafe("X.0nBz media menu whitelist") {
                val filterCls = XposedHelpers.findClass("X.0nBz", cl)
                XposedBridge.hookAllMethods(filterCls, "A01", object : XC_MethodHook() {
                    override fun afterHookedMethod(param: MethodHookParam) {
                        val res = param.result as? List<*> ?: return
                        if (res.contains(downloadOpt)) return
                        val out = ArrayList<Any>(res.size + 1)
                        out.add(downloadOpt)
                        for (x in res) if (x != null) out.add(x)
                        param.result = out
                    }
                })
            }

            // 2) MediaOptionsOverflowHelper (X.0nqg): intercept click on DOWNLOAD option
            runSafe("X.0nqg media menu click") {
                val helperCls = XposedHelpers.findClass("X.0nqg", cl)
                val fHelperA05 = findFieldCached(helperCls, "A05")
                XposedBridge.hookAllMethods(helperCls, "A09", object : XC_MethodHook() {
                    override fun beforeHookedMethod(param: MethodHookParam) {
                        val opt = param.args.getOrNull(0) ?: return
                        if (opt !== downloadOpt) return
                        val act = try {
                            (if (fHelperA05 != null) fHelperA05.get(param.thisObject) else XposedHelpers.getObjectField(param.thisObject, "A05")) as? Activity
                        } catch (_: Throwable) {
                            null
                        } ?: currentActivity?.get()
                        if (act != null) {
                            mainHandler.post { onDownloadButtonClick(act) }
                        }
                        param.result = null
                    }
                })
            }

            // 3) Clips/Reels action sheet (X.0Bly): add Download after Copy link
            runSafe("X.0Bly reels menu Download item") {
                val blyCls = XposedHelpers.findClass("X.0Bly", cl)
                XposedBridge.hookAllMethods(blyCls, "A0L", object : XC_MethodHook() {
                    override fun beforeHookedMethod(param: MethodHookParam) {
                        val opt = param.args.getOrNull(0) ?: return
                        if (opt !== downloadOpt) return
                        if (reelsInjectingGuard.get() == true) return
                        val builder = param.args.getOrNull(1) ?: return
                        if (reelsInjectedBuilders.contains(builder)) {
                            // Already injected by us; suppress native duplicate.
                            param.result = null
                        }
                    }

                    override fun afterHookedMethod(param: MethodHookParam) {
                        val opt = param.args.getOrNull(0) ?: return
                        if (opt !== copyLinkOpt) return
                        val builder = param.args.getOrNull(1) ?: return
                        if (!reelsInjectedBuilders.addIfAbsent(builder)) return
                        try {
                            reelsInjectingGuard.set(true)
                            XposedHelpers.callMethod(param.thisObject, "A0L", downloadOpt, builder)
                            Log.i(TAG, "Injected Download into clips action sheet")
                        } catch (t: Throwable) {
                            Log.w(TAG, "Reels menu inject failed: ${t.javaClass.simpleName}: ${t.message}")
                        } finally {
                            reelsInjectingGuard.set(null)
                        }
                    }
                })
            }
            // 4) Clips/Reels options via C0Bmj (ClipsOrganicMoreOptionsHelper)
            runSafe("X.0Bmj clips menu Download item & click") {
                val bmjCls = XposedHelpers.findClass("X.0Bmj", cl)
                val fBmjA0O = findFieldCached(bmjCls, "A0O")
                XposedBridge.hookAllMethods(bmjCls, "A0k", object : XC_MethodHook() {
                    override fun beforeHookedMethod(param: MethodHookParam) {
                        val list = param.args.getOrNull(2) as? List<*> ?: return
                        if (list.contains(downloadOpt)) return
                        val newList = ArrayList<Any>(list.size + 1)
                        newList.add(downloadOpt)
                        for (x in list) if (x != null) newList.add(x)
                        param.args[2] = newList
                        Log.i(TAG, "Injected Download into clips options list")
                    }
                })
                XposedBridge.hookAllMethods(bmjCls, "A0h", object : XC_MethodHook() {
                    override fun beforeHookedMethod(param: MethodHookParam) {
                        val opt = param.args.getOrNull(0) ?: return
                        if (opt !== downloadOpt) return
                        val act = try {
                            (if (fBmjA0O != null) fBmjA0O.get(param.thisObject) else XposedHelpers.getObjectField(param.thisObject, "A0O")) as? Activity
                        } catch (_: Throwable) {
                            null
                        } ?: currentActivity?.get()
                        if (act != null) {
                            mainHandler.post { onDownloadButtonClick(act) }
                        }
                        param.result = null
                    }
                })
            }
            // 4b) Reels/Clips more menu: inject Download into C0Bmj sheet builder.
            runSafe("X.0Bmj clips A0c inject") {
                val bmjCls = XposedHelpers.findClass("X.0Bmj", cl)
                XposedBridge.hookAllMethods(bmjCls, "A0c", object : XC_MethodHook() {
                    override fun beforeHookedMethod(param: MethodHookParam) {
                        if (reelsInjectingGuard.get() == true) return
                        val opt = param.args.getOrNull(1) ?: return
                        if (opt === downloadOpt) return
                        val sheetBuilder = param.args.getOrNull(2) ?: return
                        val c0Nzf = param.args.getOrNull(3) ?: return
                        if (!reelsInjectedBuilders.addIfAbsent(sheetBuilder)) return
                        try {
                            reelsInjectingGuard.set(true)
                            XposedHelpers.callMethod(
                                param.thisObject,
                                "A0b",
                                param.args.getOrNull(0),
                                downloadOpt,
                                sheetBuilder,
                                c0Nzf
                            )
                            Log.i(TAG, "Injected Download into clips menu (A0c)")
                        } catch (t: Throwable) {
                            Log.w(TAG, "Clips A0c inject failed: ${t.javaClass.simpleName}: ${t.message}")
                        } finally {
                            reelsInjectingGuard.set(null)
                        }
                    }
                })
            }
            hookMimicryMenu(cl)
        } catch (t: Throwable) {
            Log.w(TAG, "Native menu hooks failed: ${t.javaClass.simpleName}: ${t.message}")
        }
    }

    private class ResponseBuffer(
        val suppress: Boolean,
        val stripAds: Boolean,
        val cleanFeed: Boolean,
        val indexable: Boolean,
        val rewriteKind: String?,
        val quality: FeedQuality,
        val createdAt: Long
    ) {
        val out = ExposedByteArrayOutputStream()
        val adler: Adler32? = if (suppress) Adler32() else null
        var accounted = 0L
        var passthrough = false
        var lastActivityAt: Long = createdAt
    }

    @Volatile
    private var flA08Field: Field? = null

    @Volatile
    private var olA09Method: Method? = null

    private fun readRequestTarget(fl: Any?): Any? {
        if (fl == null) return null
        return try {
            val f = flA08Field
            if (f != null) f.get(fl) else XposedHelpers.getObjectField(fl, "A08")
        } catch (_: Throwable) {
            null
        }
    }

    private fun classifyRequest(fl: Any?): EndpointClassifier.EndpointInfo {
        val target = readRequestTarget(fl) ?: return EndpointClassifier.EndpointInfo.NONE
        return when (target) {
            is URI -> EndpointClassifier.classifyPath(target.rawPath)
            is URL -> EndpointClassifier.classifyPath(target.path)
            else -> EndpointClassifier.classifyUrl(target.toString())
        }
    }

    private fun hookAdResponseFilter(cl: ClassLoader) {
        runSafe("X.04ol response pipeline") {
            val cls = XposedHelpers.findClass("X.04ol", cl)
            val flCls = XposedHelpers.findClassIfExists("X.04fl", cl)
            if (flCls != null) {
                flA08Field = findFieldCached(flCls, "A08")
                olA09Method = findMethodCached(cls, "A09", flCls, ByteBuffer::class.java)
            }

            XposedBridge.hookAllMethods(cls, "A08", object : XC_MethodHook() {
                override fun beforeHookedMethod(param: MethodHookParam) {
                    val owner = param.thisObject ?: return
                    passthroughRing.remove(owner)
                    synchronized(responseLock) {
                        val removed = responseBuffers.remove(owner)
                        if (removed != null) {
                            responseBufferBytes = (responseBufferBytes - removed.accounted).coerceAtLeast(0L)
                        }
                        responsePassthroughOwners.remove(owner)
                    }
                }
            })

            XposedBridge.hookAllMethods(cls, "A09", object : XC_MethodHook() {
                override fun beforeHookedMethod(param: MethodHookParam) {
                    val owner = param.thisObject ?: return
                    if (adDispatchOwner.get() === owner) return
                    if (passthroughRing.contains(owner)) return
                    val now = SystemClock.elapsedRealtime()
                    var state: ResponseBuffer?
                    synchronized(responseLock) {
                        if (now - lastStaleCleanupAt >= 5_000L) {
                            cleanupStaleResponseBuffersLocked(now)
                            lastStaleCleanupAt = now
                        }
                        if (responsePassthroughOwners.containsKey(owner)) {
                            passthroughRing.add(owner)
                            return
                        }
                        state = responseBuffers[owner]
                    }

                    val bb = param.args.getOrNull(1) as? ByteBuffer ?: return
                    val remaining = bb.remaining()
                    if (remaining <= 0) return
                    val fl = param.args.getOrNull(0) ?: return

                    if (state == null) {
                        val info = classifyRequest(fl)
                        if (!info.isInteresting) {
                            markPassthrough(owner, now)
                            passthroughSkippedCount.incrementAndGet()
                            return
                        }
                        val stripAds = info.adKind != null && RomagramPrefs.isRemoveAdsEnabled()
                        val cleanFeed = info.adKind == "timeline" && RomagramPrefs.isCleanFeedEnabled()
                        val quality = RomagramPrefs.feedQuality()
                        val rewriteRequested = stripAds || cleanFeed || (info.indexable && quality != FeedQuality.AUTO)
                        if (!rewriteRequested && !info.indexable) {
                            markPassthrough(owner, now)
                            passthroughSkippedCount.incrementAndGet()
                            return
                        }
                        if (!rewriteRequested && info.indexable && !claimedIndexRequests.addIfAbsent(fl)) {
                            markPassthrough(owner, now)
                            passthroughSkippedCount.incrementAndGet()
                            return
                        }
                        synchronized(responseLock) {
                            if (responsePassthroughOwners.containsKey(owner)) return
                            state = responseBuffers[owner]
                            if (state == null) {
                                if (responseBuffers.size >= MAX_RESPONSE_BUFFERS ||
                                    responseBufferBytes + remaining > MAX_RESPONSE_TOTAL_BYTES
                                ) {
                                    markPassthroughLocked(owner, now)
                                    return
                                }
                                state = ResponseBuffer(
                                    suppress = rewriteRequested,
                                    stripAds = stripAds,
                                    cleanFeed = cleanFeed,
                                    indexable = info.indexable,
                                    rewriteKind = info.adKind,
                                    quality = quality,
                                    createdAt = now
                                )
                                responseBuffers[owner] = state
                            }
                        }
                    }

                    val buf = state ?: return
                    if (buf.passthrough) return
                    val overBody = buf.accounted + remaining > MAX_BUFFERED_BODY
                    val overTotal = synchronized(responseLock) {
                        if (overBody || responseBufferBytes + remaining > MAX_RESPONSE_TOTAL_BYTES) {
                            true
                        } else {
                            responseBufferBytes += remaining
                            false
                        }
                    }
                    if (overTotal) {
                        flushResponseBuffer(owner, fl, buf)
                        buf.passthrough = true
                        Log.w(TAG, "Response buffer cap reached; flushing and passing through")
                        return
                    }
                    buf.out.writeFrom(bb, buf.adler)
                    buf.accounted += remaining
                    buf.lastActivityAt = now
                    if (buf.suppress) param.result = null
                }
            })

            XposedBridge.hookAllMethods(cls, "A03", object : XC_MethodHook() {
                override fun beforeHookedMethod(param: MethodHookParam) {
                    val owner = param.thisObject ?: return
                    if (adDispatchOwner.get() === owner) return
                    passthroughRing.remove(owner)
                    val state: ResponseBuffer
                    synchronized(responseLock) {
                        responsePassthroughOwners.remove(owner)
                        state = responseBuffers.remove(owner) ?: return
                        responseBufferBytes = (responseBufferBytes - state.accounted).coerceAtLeast(0L)
                        if (state.passthrough) return
                    }
                    val fl = param.args.getOrNull(0)
                    val originalLen = state.out.size()
                    if (originalLen <= 0) return
                    val originalBuf = state.out.internalBuffer()
                    val url = readRequestTarget(fl)?.toString() ?: ""

                    if (!state.suppress) {
                        if (state.indexable) {
                            indexRawBytesAsync(url, originalBuf, originalLen, fl)
                        }
                        return
                    }

                    val now = SystemClock.elapsedRealtime()
                    val checksum = state.adler?.value ?: 0L
                    if (fl != null) {
                        val hit = transformDedupCache.takeIfMatching(
                            requestKey = fl,
                            originalLength = originalLen,
                            checksum = checksum,
                            stripAds = state.stripAds,
                            quality = state.quality,
                            nowMs = now,
                            cleanFeed = state.cleanFeed
                        )
                        if (hit != null) {
                            dedupHitCount.incrementAndGet()
                            val bytes = if (hit.unchanged) originalBuf else (hit.outputBytes ?: originalBuf)
                            val len = if (hit.unchanged) originalLen else hit.outputLength
                            dispatchResponseBuffer(owner, fl, bytes, len)
                            return
                        }
                    }

                    val needIndex = state.indexable && (fl == null || !indexedResponseOwners.contains(fl))
                    if (!ResponseRewriteRules.mayChange(
                            state.rewriteKind,
                            state.stripAds,
                            state.quality != FeedQuality.AUTO,
                            originalBuf,
                            originalLen,
                            cleanFeed = state.cleanFeed
                        )
                    ) {
                        prefilterFastPathCount.incrementAndGet()
                        if (fl != null) {
                            transformDedupCache.put(
                                requestKey = fl,
                                originalLength = originalLen,
                                checksum = checksum,
                                stripAds = state.stripAds,
                                quality = state.quality,
                                unchanged = true,
                                outputBytes = null,
                                outputLength = originalLen,
                                nowMs = now,
                                cleanFeed = state.cleanFeed
                            )
                        }
                        dispatchResponseBuffer(owner, fl, originalBuf, originalLen)
                        if (needIndex) {
                            val copy = originalBuf.copyOf(originalLen)
                            indexRawBytesAsync(url, copy, copy.size, fl)
                        }
                        return
                    }

                    val result = try {
                        ResponseTransformer.transform(
                            kind = state.rewriteKind,
                            stripAds = state.stripAds,
                            quality = state.quality,
                            bytes = originalBuf,
                            length = originalLen,
                            collectParsedDocs = needIndex,
                            cleanFeed = state.cleanFeed,
                            preferSurgicalSplice = true
                        )
                    } catch (t: Throwable) {
                        Log.w(TAG, "Response rewrite error [${state.rewriteKind ?: "quality"}]: ${t.javaClass.simpleName}: ${t.message}")
                        ResponseTransformer.TransformOutput(originalBuf, originalLen, false, 0, 0, emptyList())
                    }

                    if (fl != null) {
                        transformDedupCache.put(
                            requestKey = fl,
                            originalLength = originalLen,
                            checksum = checksum,
                            stripAds = state.stripAds,
                            quality = state.quality,
                            unchanged = !result.changed,
                            outputBytes = if (result.changed) result.bytes else null,
                            outputLength = result.length,
                            nowMs = now,
                            cleanFeed = state.cleanFeed
                        )
                    }

                    if (result.removedAds > 0) {
                        Log.i(TAG, "Ads filtered [${state.rewriteKind}]: removed ${result.removedAds} item(s), size $originalLen -> ${result.length}")
                    }
                    if (result.removedCleanFeed > 0) {
                        Log.i(TAG, "Clean feed filtered [${state.rewriteKind}]: removed ${result.removedCleanFeed} item(s), size $originalLen -> ${result.length}")
                    }
                    if (result.qualityChanges > 0) {
                        Log.i(TAG, "Feed quality [${state.quality.key}] applied to ${state.rewriteKind ?: "response"} ($originalLen bytes)")
                    }

                    dispatchResponseBuffer(owner, fl, result.bytes, result.length)

                    if (needIndex) {
                        if (result.parsedDocs.isNotEmpty()) {
                            indexParsedDocsAsync(url, result.parsedDocs, fl)
                        } else {
                            indexRawBytesAsync(url, result.bytes, result.length, fl)
                        }
                    }
                }
            })
        }
    }

    private fun markPassthrough(owner: Any, now: Long) {
        synchronized(responseLock) {
            markPassthroughLocked(owner, now)
        }
    }

    private fun markPassthroughLocked(owner: Any, now: Long) {
        passthroughRing.add(owner)
        responsePassthroughOwners[owner] = now
        while (responsePassthroughOwners.size > MAX_RESPONSE_BUFFERS * 8) {
            val it = responsePassthroughOwners.entries.iterator()
            if (!it.hasNext()) break
            val entry = it.next()
            passthroughRing.remove(entry.key)
            it.remove()
        }
    }

    private fun cleanupStaleResponseBuffersLocked(now: Long) {
        val it = responseBuffers.entries.iterator()
        while (it.hasNext()) {
            val entry = it.next()
            // Sliding expiry: an active slow response keeps refreshing this
            // timestamp on every chunk, so it is never evicted mid-body.
            if (now - entry.value.lastActivityAt > STALE_RESPONSE_BUFFER_MS) {
                responseBufferBytes = (responseBufferBytes - entry.value.accounted).coerceAtLeast(0L)
                responsePassthroughOwners[entry.key] = now
                it.remove()
            }
        }
        val pit = responsePassthroughOwners.entries.iterator()
        while (pit.hasNext()) {
            val entry = pit.next()
            if (now - entry.value > STALE_RESPONSE_BUFFER_MS) pit.remove()
        }
    }

    private fun flushResponseBuffer(owner: Any, fl: Any?, buf: ResponseBuffer) {
        val data: ByteArray
        synchronized(responseLock) {
            if (buf.accounted > 0) {
                responseBufferBytes = (responseBufferBytes - buf.accounted).coerceAtLeast(0L)
                buf.accounted = 0
            }
            data = buf.out.toByteArray()
            buf.out.reset()
        }
        if (data.isNotEmpty()) dispatchResponseBuffer(owner, fl, data, data.size)
    }

    private fun dispatchResponseBuffer(owner: Any, fl: Any?, data: ByteArray, length: Int) {
        if (length <= 0) return
        val previousOwner = adDispatchOwner.get()
        adDispatchOwner.set(owner)
        val a09 = olA09Method
        try {
            // Stream in <=4096-byte chunks: listeners such as X.03m2 copy each
            // onNewData() buffer into a 4096-byte staging buffer.
            var offset = 0
            while (offset < length) {
                val len = minOf(4096, length - offset)
                // Each chunk MUST be its own 0-based ByteBuffer: some listeners read
                // ByteBuffer.array() from index 0 and ignore position.
                val chunk = ByteBuffer.allocate(len)
                chunk.put(data, offset, len)
                chunk.flip()
                if (a09 != null) {
                    a09.invoke(owner, fl, chunk)
                } else {
                    XposedHelpers.callMethod(owner, "A09", fl, chunk)
                }
                offset += len
            }
        } catch (t: Throwable) {
            Log.w(TAG, "Response dispatch error: ${t.javaClass.simpleName}: ${t.message}")
        } finally {
            adDispatchOwner.set(previousOwner)
        }
    }

    private fun indexParsedDocsAsync(url: String, docs: List<JSONObject>, requestKey: Any?) {
        if (requestKey != null && !indexedResponseOwners.addIfAbsent(requestKey)) return
        try {
            indexExecutor.execute {
                try {
                    val added = MediaIndexer.indexParsedDocs(url, docs, mediaCache, userDirectory)
                    if (added > 0) {
                        val path = url.substringAfter("i.instagram.com", "").substringBefore('?')
                        Log.i(TAG, "Indexed $added media reference(s) from $path (cache=${mediaCache.size()})")
                    }
                } catch (t: Throwable) {
                    Log.w(TAG, "Media index error: ${t.javaClass.simpleName}: ${t.message}")
                }
            }
        } catch (t: Throwable) {
            Log.w(TAG, "Media index enqueue failed: ${t.javaClass.simpleName}: ${t.message}")
        }
    }

    private fun indexRawBytesAsync(url: String, bytes: ByteArray, length: Int, requestKey: Any?) {
        if (requestKey != null && !indexedResponseOwners.addIfAbsent(requestKey)) return
        try {
            indexExecutor.execute {
                try {
                    val added = MediaIndexer.indexRawBytes(url, bytes, length, mediaCache, userDirectory)
                    if (added > 0) {
                        val path = url.substringAfter("i.instagram.com", "").substringBefore('?')
                        Log.i(TAG, "Indexed $added media reference(s) from $path (cache=${mediaCache.size()})")
                    }
                } catch (t: Throwable) {
                    Log.w(TAG, "Media index error: ${t.javaClass.simpleName}: ${t.message}")
                }
            }
        } catch (t: Throwable) {
            Log.w(TAG, "Media index enqueue failed: ${t.javaClass.simpleName}: ${t.message}")
        }
    }

    private fun hookAppShell(lpparam: XC_LoadPackage.LoadPackageParam) {
        runSafe("InstagramAppShell.onCreate") {
            val shellClass = XposedHelpers.findClass(
                "com.instagram.app.InstagramAppShell",
                lpparam.classLoader
            )
            XposedHelpers.findAndHookMethod(shellClass, "onCreate", object : XC_MethodHook() {
                override fun beforeHookedMethod(param: MethodHookParam) {
                    // Load SharedPreferences before InstagramAppShell.onCreate runs its
                    // early startup telemetry, and install only enabled feature hooks.
                    val app = param.thisObject as? Context ?: return
                    RomagramPrefs.init(app)
                    appContextRef = app.applicationContext
                    registerMemoryTrimCallback(app)
                    syncFeatureHooks(lpparam.classLoader)
                }

                override fun afterHookedMethod(param: MethodHookParam) {
                    val app = param.thisObject as? Context ?: return
                    RomagramPrefs.init(app)
                    if (appContextRef == null) appContextRef = app.applicationContext
                    if (mainProcess) {
                        // Preload small brand bitmaps off the UI thread; keep logoWide lazy
                        // and defer DexKit scanning until Diagnostics -> Rescan.
                        bgExecutor.execute {
                            BackgroundSaver.apply(app)
                            BrandAssets.preload()
                        }
                    }
                    Log.i(TAG, "InstagramAppShell initialized (mainProcess=$mainProcess, optional hooks=${countActiveOptionalHooks()}/10)")
                }
            })
        }
    }

    private fun registerMemoryTrimCallback(context: Context) {
        if (!trimCallbackRegistered.compareAndSet(false, true)) return
        val appCtx = context.applicationContext ?: return
        appCtx.registerComponentCallbacks(object : ComponentCallbacks2 {
            override fun onTrimMemory(level: Int) {
                memoryTrimCount.incrementAndGet()
                val now = SystemClock.elapsedRealtime()
                if (level >= ComponentCallbacks2.TRIM_MEMORY_UI_HIDDEN) {
                    synchronized(responseLock) {
                        cleanupStaleResponseBuffersLocked(now)
                    }
                    transformDedupCache.clear()
                    mediaCache.trimTo(100)
                    BrandAssets.trimMemory()
                }
                if ((level >= TRIM_LEVEL_RUNNING_LOW &&
                        level < ComponentCallbacks2.TRIM_MEMORY_UI_HIDDEN) ||
                    level >= ComponentCallbacks2.TRIM_MEMORY_BACKGROUND
                ) {
                    mediaCache.trimTo(40)
                    userDirectory.trimTo(1000)
                    transformDedupCache.clear()
                    BrandAssets.trimMemory()
                }
            }

            override fun onConfigurationChanged(newConfig: Configuration) {
                cachedLabelLocale = null
                cachedDownloadLabel = null
            }

            @Deprecated("Deprecated in Java")
            override fun onLowMemory() {
                memoryTrimCount.incrementAndGet()
                mediaCache.trimTo(20)
                userDirectory.trimTo(500)
                transformDedupCache.clear()
                BrandAssets.trimMemory()
            }
        })
    }

    private fun hookActivityLifecycle() {
        runSafe("Activity.onResume") {
            XposedHelpers.findAndHookMethod(
                Activity::class.java,
                "onResume",
                object : XC_MethodHook() {
                    override fun afterHookedMethod(param: MethodHookParam) {
                        val activity = param.thisObject as? Activity ?: return
                        RomagramPrefs.init(activity)
                        if (appContextRef == null) {
                            appContextRef = activity.applicationContext
                            registerMemoryTrimCallback(activity)
                        }
                        if (currentActivity?.get() !== activity) {
                            currentActivity = WeakReference(activity)
                        }
                        registerSettingsReceiver(activity)
                        syncFeatureHooks(activity.classLoader)
                    }
                }
            )
        }
    }

    private fun registerSettingsReceiver(activity: Activity) {
        if (receiverRegistered) return
        synchronized(this) {
            if (receiverRegistered) return
            val appCtx = activity.applicationContext
            val filter = IntentFilter(ACTION_OPEN_SETTINGS)
            val receiver = object : BroadcastReceiver() {
                override fun onReceive(context: Context, intent: Intent) {
                    val act = currentActivity?.get() ?: return
                    mainHandler.post {
                        SettingsDialog.show(
                            act,
                            onRescan = {
                                scheduleDexScan(appCtx, appCtx.applicationInfo.sourceDir, force = true)
                            },
                            onRestart = { restartInstagram(act) },
                            statsProvider = { runtimeStats() },
                            diagnosticsProvider = { formatDexDiagnostics(it) },
                            nativeMode = false
                        )
                    }
                }
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                appCtx.registerReceiver(receiver, filter, Context.RECEIVER_EXPORTED)
            } else {
                appCtx.registerReceiver(receiver, filter)
            }
            receiverRegistered = true
            Log.i(TAG, "Broadcast receiver registered for $ACTION_OPEN_SETTINGS")
        }
    }

    /**
     * Restart the Instagram UI task after settings change. Killing the process
     * and relaunching through AlarmManager is blocked by Android 15/17 background
     * activity launch rules, so the foreground task is cleared and recreated in
     * place; every hook reads its lock-free cached toggle on each call.
     */
    private fun restartInstagram(activity: Activity) {
        try {
            val ctx = activity.applicationContext
            val launch = ctx.packageManager.getLaunchIntentForPackage(ctx.packageName)
            if (launch == null) {
                Log.w(TAG, "Restart skipped: no launch intent for ${ctx.packageName}")
                return
            }
            launch.addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_CLEAR_TASK or
                    Intent.FLAG_ACTIVITY_CLEAR_TOP
            )
            Toast.makeText(ctx, "Romagram: restarting Instagram", Toast.LENGTH_SHORT).show()
            Log.i(TAG, "Restart scheduled for ${ctx.packageName}")
            activity.startActivity(launch)
        } catch (t: Throwable) {
            Log.w(TAG, "Restart failed: ${t.javaClass.simpleName}: ${t.message}")
        }
    }

    private fun hookActionBarLongPress(cl: ClassLoader) {
        runSafe("ActionBarTitleViewSwitcher.<init>") {
            val switcher = XposedHelpers.findClass(
                "com.instagram.actionbar.ActionBarTitleViewSwitcher",
                cl
            )
            XposedBridge.hookAllConstructors(switcher, object : XC_MethodHook() {
                override fun afterHookedMethod(param: MethodHookParam) {
                    val view = param.thisObject as? View ?: return
                    view.isLongClickable = true
                    view.setOnLongClickListener { v ->
                        val act = (v.context as? Activity) ?: currentActivity?.get()
                        if (act != null) {
                            SettingsDialog.show(
                                act,
                                onRescan = {
                                    scheduleDexScan(act.applicationContext, act.applicationInfo.sourceDir, force = true)
                                },
                                onRestart = { restartInstagram(act) },
                                statsProvider = { runtimeStats() },
                                diagnosticsProvider = { formatDexDiagnostics(it) },
                                nativeMode = false
                            )
                            true
                        } else {
                            Toast.makeText(v.context, "Romagram active", Toast.LENGTH_SHORT).show()
                            false
                        }
                    }
                }
            })
        }
    }

    private fun hookBrandDownloadIcon() {
        runSafe("ImageView Download brand icon") {
            XposedHelpers.findAndHookMethod(
                ImageView::class.java,
                "setImageResource",
                Int::class.javaPrimitiveType,
                object : XC_MethodHook() {
                    override fun beforeHookedMethod(param: MethodHookParam) {
                        val resId = param.args.getOrNull(0) as? Int ?: return
                        if (resId != 2131234847) return
                        val iv = param.thisObject as? ImageView ?: return
                        try {
                            iv.setImageBitmap(BrandAssets.downloadIcon())
                            iv.scaleType = ImageView.ScaleType.FIT_CENTER
                            iv.imageTintList = null
                            iv.setColorFilter(null)
                            param.result = null
                        } catch (t: Throwable) {
                            Log.w(TAG, "Brand download icon failed: ${t.javaClass.simpleName}: ${t.message}")
                        }
                    }
                }
            )
        }
    }

    private fun hookSettingsEntry(cl: ClassLoader) {
        runSafe("X.0W5Z Settings and activity Romagram row") {
            val fragCls = XposedHelpers.findClass("X.0W5Z", cl)
            XposedBridge.hookAllMethods(fragCls, "onCreateView", object : XC_MethodHook() {
                override fun afterHookedMethod(param: MethodHookParam) {
                    val compose = param.result as? View ?: return
                    if (compose.parent != null) return
                    val ctx = compose.context ?: return
                    try {
                        val wrapper = LinearLayout(ctx).apply {
                            orientation = LinearLayout.VERTICAL
                            layoutParams = ViewGroup.LayoutParams(
                                ViewGroup.LayoutParams.MATCH_PARENT,
                                ViewGroup.LayoutParams.MATCH_PARENT
                            )
                            tag = "romagram_settings_wrapper"
                        }
                        compose.layoutParams = LinearLayout.LayoutParams(
                            LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f
                        )
                        wrapper.addView(compose)
                        val dark = isNightMode(ctx)
                        val divider = View(ctx).apply {
                            setBackgroundColor(if (dark) 0x33FFFFFF else 0x1F000000)
                        }
                        wrapper.addView(divider, LinearLayout.LayoutParams(
                            LinearLayout.LayoutParams.MATCH_PARENT,
                            maxOf(1, dpFor(ctx, 1))
                        ))
                        val row = buildRomagramSettingsRow(ctx)
                        wrapper.addView(row, LinearLayout.LayoutParams(
                            LinearLayout.LayoutParams.MATCH_PARENT,
                            dpFor(ctx, 58)
                        ))
                        param.result = wrapper
                        Log.i(TAG, "Injected Romagram row into Settings and activity")
                    } catch (t: Throwable) {
                        Log.w(TAG, "Settings row inject failed: ${t.javaClass.simpleName}: ${t.message}")
                    }
                }
            })
        }
    }

    private fun isNightMode(ctx: Context): Boolean {
        val mode = ctx.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK
        return mode == Configuration.UI_MODE_NIGHT_YES
    }

    private fun dpFor(ctx: Context, value: Int): Int =
        (value * ctx.resources.displayMetrics.density + 0.5f).toInt()

    private fun settingsRowSubtitle(ctx: Context): String {
        val locs = ctx.resources.configuration.locales
        val lang = (if (!locs.isEmpty) locs.get(0).language else Locale.getDefault().language)
            .lowercase(Locale.US)
        return when (lang) {
            "ru" -> "Настройки мода"
            "uk" -> "Налаштування моду"
            "kk" -> "Мод параметрлері"
            "de" -> "Mod-Einstellungen"
            "fr" -> "Paramètres du mod"
            "es" -> "Ajustes del mod"
            "tr" -> "Mod ayarları"
            "pt" -> "Configurações do mod"
            else -> "Mod settings"
        }
    }

    private fun buildRomagramSettingsRow(ctx: Context): View {
        val dark = isNightMode(ctx)
        val bg = if (dark) 0xFF000000.toInt() else 0xFFFFFFFF.toInt()
        val titleColor = if (dark) 0xFFF5F5F5.toInt() else 0xFF262626.toInt()
        val subColor = if (dark) 0xFFA8A8A8.toInt() else 0xFF737373.toInt()
        val row = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dpFor(ctx, 16), 0, dpFor(ctx, 16), 0)
            setBackgroundColor(bg)
            tag = "romagram_settings_row"
            contentDescription = "Romagram settings"
            isClickable = true
            isFocusable = true
            try {
                val tv = android.util.TypedValue()
                if (ctx.theme.resolveAttribute(android.R.attr.selectableItemBackground, tv, true)) {
                    foreground = ctx.getDrawable(tv.resourceId)
                }
            } catch (_: Throwable) {
            }
        }
        val icon = ImageView(ctx).apply {
            setImageBitmap(BrandAssets.logo())
            scaleType = ImageView.ScaleType.FIT_CENTER
        }
        row.addView(icon, LinearLayout.LayoutParams(dpFor(ctx, 36), dpFor(ctx, 36)))
        val labels = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                .apply { marginStart = dpFor(ctx, 14) }
        }
        labels.addView(TextView(ctx).apply {
            text = "Romagram"
            setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, 16f)
            setTypeface(typeface, android.graphics.Typeface.BOLD)
            setTextColor(titleColor)
        })
        labels.addView(TextView(ctx).apply {
            text = settingsRowSubtitle(ctx)
            setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, 12f)
            setTextColor(subColor)
        })
        row.addView(labels)
        row.addView(TextView(ctx).apply {
            text = "\u203A"
            setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, 26f)
            setTextColor(subColor)
            gravity = Gravity.CENTER
        }, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        ))
        row.setOnClickListener { v ->
            val act = (v.context as? Activity) ?: currentActivity?.get() ?: return@setOnClickListener
            SettingsDialog.show(
                act,
                onRescan = {
                    scheduleDexScan(act.applicationContext, act.applicationInfo.sourceDir, force = true)
                },
                onRestart = { restartInstagram(act) },
                statsProvider = { runtimeStats() },
                diagnosticsProvider = { formatDexDiagnostics(it) },
                nativeMode = false
            )
        }
        return row
    }

    // --- Screen snapshot & media download ---------------------------------

    private class ScreenSnapshot(
        val visibleTexts: LinkedHashSet<String> = LinkedHashSet(),
        val imageUrls: ArrayList<Pair<Long, String>> = ArrayList(),
        var hasVideoSurface: Boolean = false
    )

    private fun collectScreenSnapshot(
        view: View,
        screenW: Int,
        screenH: Int,
        minImageArea: Long,
        rect: Rect,
        out: ScreenSnapshot
    ) {
        if (view.visibility != View.VISIBLE) return
        if (view.tag == "romagram_dl_fab") return
        if (view is ViewGroup) {
            for (i in 0 until view.childCount) {
                collectScreenSnapshot(view.getChildAt(i), screenW, screenH, minImageArea, rect, out)
            }
        }
        if (!view.isShown) return
        if (!view.getGlobalVisibleRect(rect)) return
        val rw = rect.width()
        val rh = rect.height()
        if (rw <= 0 || rh <= 0) return
        if (rect.right <= 0 || rect.bottom <= 0 || rect.left >= screenW || rect.top >= screenH) return

        val cls = view.javaClass.name
        if (!out.hasVideoSurface &&
            (cls.contains("TextureView") || cls.contains("SurfaceView")) &&
            rw > screenW / 4 && rh > screenH / 4
        ) {
            out.hasVideoSurface = true
        }

        if (cls.contains("IgImageView")) {
            val area = rw.toLong() * rh.toLong()
            if (area >= minImageArea) {
                for (field in arrayOf("A0F", "A0E", "A0D")) {
                    val imgUrl = try {
                        XposedHelpers.getObjectField(view, field)
                    } catch (_: Throwable) {
                        null
                    } ?: continue
                    val url = try {
                        XposedHelpers.callMethod(imgUrl, "getUrl") as? String
                    } catch (_: Throwable) {
                        null
                    }
                    if (!url.isNullOrEmpty()) {
                        out.imageUrls.add(area to url)
                        break
                    }
                }
            }
        }

        val text = (view as? TextView)?.text?.toString()
        if (!text.isNullOrBlank()) out.visibleTexts.add(text)
        val cd = view.contentDescription?.toString()
        if (!cd.isNullOrBlank() && cd != "Romagram download media") out.visibleTexts.add(cd)
    }

    private fun urlPathKey(url: String): String {
        val q = url.indexOf('?')
        val h = url.indexOf('#')
        val end = when {
            q >= 0 && h >= 0 -> minOf(q, h)
            q >= 0 -> q
            h >= 0 -> h
            else -> url.length
        }
        return if (end == url.length) url else url.substring(0, end)
    }

    private fun startDirectImageDownload(activity: Activity, url: String) {
        val entry = MediaEntry(
            key = "screen",
            username = "screen",
            aliases = emptySet(),
            fullName = "",
            caption = "",
            mediaType = 1,
            imageUrl = url,
            videoUrl = null,
            slides = listOf(MediaSlide(url, null)),
            matchPaths = emptySet(),
            order = 0L,
            addedAt = System.currentTimeMillis()
        )
        startMediaDownload(activity, entry, listOf(MediaSlide(url, null)))
    }

    private fun onDownloadButtonClick(activity: Activity) {
        val decor = activity.window?.decorView ?: return
        val dm = activity.resources.displayMetrics
        val screenW = if (decor.width > 0) decor.width else dm.widthPixels
        val screenH = if (decor.height > 0) decor.height else dm.heightPixels
        val snapshot = ScreenSnapshot()
        try {
            collectScreenSnapshot(
                view = decor,
                screenW = screenW,
                screenH = screenH,
                minImageArea = (screenW.toLong() * screenH.toLong()) / 12L,
                rect = Rect(),
                out = snapshot
            )
        } catch (t: Throwable) {
            Log.w(TAG, "Visible screen scan failed: ${t.message}")
        }
        snapshot.imageUrls.sortByDescending { it.first }
        val visiblePaths = HashSet<String>(snapshot.imageUrls.size * 2)
        for (pair in snapshot.imageUrls) visiblePaths.add(urlPathKey(pair.second))

        val cached = mediaCache.snapshotDescending()
        // 1) Match by the actually rendered image URL (works for stories/photos even with stale text)
        if (visiblePaths.isNotEmpty() && cached.isNotEmpty()) {
            val urlMatches = cached.filter { e -> e.matchPaths.any { visiblePaths.contains(it) } }
            val orderedMatches = ArrayList<MediaEntry>()
            for (pair in snapshot.imageUrls) {
                val key = urlPathKey(pair.second)
                val hit = urlMatches.firstOrNull { it.matchPaths.contains(key) }
                if (hit != null && orderedMatches.none { it.key == hit.key }) orderedMatches.add(hit)
            }
            if (orderedMatches.size == 1) {
                Log.i(TAG, "Download tap: URL match ${orderedMatches[0].username}")
                handleSelectedMedia(activity, orderedMatches[0])
                return
            }
            if (orderedMatches.size > 1) {
                Log.i(TAG, "Download tap: URL matches=${orderedMatches.map { it.username }}")
                showMediaChooser(activity, orderedMatches.take(10), "Choose media")
                return
            }
        }
        val topScreenUrl = snapshot.imageUrls.firstOrNull()?.second
        if (cached.isEmpty()) {
            if (!topScreenUrl.isNullOrEmpty() && !snapshot.hasVideoSurface) {
                startDirectImageDownload(activity, topScreenUrl)
            } else {
                Toast.makeText(activity, "Romagram: media cache is empty — открой пост/сторис/рилс", Toast.LENGTH_SHORT).show()
            }
            return
        }
        // 2) Fall back to visible-text matching (username/caption) against the media cache
        val scored = MediaIndexer.scoreCandidates(cached, snapshot.visibleTexts.toList())
        Log.i(TAG, "Download tap: cache=${cached.size} urls=${snapshot.imageUrls.size} video=${snapshot.hasVideoSurface} scored=${scored.take(5).joinToString(",") { "${it.entry.username}:${it.score}" }}")
        if (scored.isEmpty()) {
            if (!topScreenUrl.isNullOrEmpty() && !snapshot.hasVideoSurface) {
                AlertDialog.Builder(activity)
                    .setTitle("Media on screen")
                    .setItems(arrayOf("Download visible image", "Choose from recent (${cached.size})")) { _, which ->
                        if (which == 0) startDirectImageDownload(activity, topScreenUrl)
                        else showMediaChooser(activity, cached.take(20), "Choose media (recent)")
                    }
                    .setNegativeButton("Cancel", null)
                    .show()
            } else {
                showMediaChooser(activity, cached.take(20), "Choose media (recent)")
            }
            return
        }
        val top = scored[0]
        val second = scored.getOrNull(1)
        if (second == null || top.score > second.score) {
            handleSelectedMedia(activity, top.entry)
        } else {
            showMediaChooser(activity, scored.take(15).map { it.entry }, "Choose media")
        }
    }

    private fun showMediaChooser(activity: Activity, entries: List<MediaEntry>, title: String) {
        if (entries.isEmpty()) return
        val labels = entries.map { MediaIndexer.formatEntryLabel(it) }.toTypedArray()
        AlertDialog.Builder(activity)
            .setTitle(title)
            .setItems(labels) { _, which -> handleSelectedMedia(activity, entries[which]) }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun handleSelectedMedia(activity: Activity, entry: MediaEntry) {
        val slides = entry.slides.filter { !it.videoUrl.isNullOrEmpty() || !it.imageUrl.isNullOrEmpty() }
        if (slides.isEmpty()) {
            Toast.makeText(activity, "Romagram: no downloadable URLs", Toast.LENGTH_SHORT).show()
            return
        }
        if (slides.size == 1) {
            startMediaDownload(activity, entry, listOf(slides[0]))
            return
        }
        val options = ArrayList<String>()
        options.add("Download all ${slides.size} slides")
        slides.forEachIndexed { i, s ->
            options.add("Slide ${i + 1} — ${if (!s.videoUrl.isNullOrEmpty()) "video" else "photo"}")
        }
        AlertDialog.Builder(activity)
            .setTitle("@${entry.username}: carousel (${slides.size})")
            .setItems(options.toTypedArray()) { _, which ->
                if (which == 0) startMediaDownload(activity, entry, slides)
                else startMediaDownload(activity, entry, listOf(slides[which - 1]))
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun startMediaDownload(activity: Activity, entry: MediaEntry, slides: List<MediaSlide>) {
        val appCtx = activity.applicationContext
        val items = slides.filter { !it.videoUrl.isNullOrEmpty() || !it.imageUrl.isNullOrEmpty() }
        if (items.isEmpty()) return
        Toast.makeText(activity, "Romagram: downloading ${items.size} file(s)…", Toast.LENGTH_SHORT).show()
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        val base = entry.username.ifEmpty { "instagram" }
            .replace(FILENAME_UNSAFE_REGEX, "_")
            .ifEmpty { "instagram" }
        downloadExecutor.execute {
            var ok = 0
            var failed = 0
            items.forEachIndexed { idx, slide ->
                val isVideo = !slide.videoUrl.isNullOrEmpty()
                val url = if (isVideo) slide.videoUrl!! else slide.imageUrl!!
                val suffix = if (items.size > 1) "_${idx + 1}" else ""
                val fileName = "${base}_${stamp}${suffix}.${if (isVideo) "mp4" else "jpg"}"
                if (downloadToDownloads(appCtx, url, fileName, isVideo)) ok++ else failed++
            }
            mainHandler.post {
                val msg = if (failed == 0) {
                    "Romagram: saved $ok file(s) to Downloads/Romagram"
                } else {
                    "Romagram: saved $ok, failed $failed"
                }
                Toast.makeText(appCtx, msg, Toast.LENGTH_LONG).show()
            }
        }
    }

    private fun downloadToDownloads(ctx: Context, urlStr: String, fileName: String, isVideo: Boolean): Boolean {
        var conn: HttpURLConnection? = null
        var mediaUri: Uri? = null
        val mime = if (isVideo) "video/mp4" else "image/jpeg"
        return try {
            val parsedUrl = URL(urlStr)
            val host = parsedUrl.host
            if (Build.VERSION.SDK_INT >= 29) {
                val values = ContentValues().apply {
                    put(MediaStore.MediaColumns.DISPLAY_NAME, fileName)
                    put(MediaStore.MediaColumns.MIME_TYPE, mime)
                    put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS + "/Romagram")
                    put(MediaStore.MediaColumns.IS_PENDING, 1)
                }
                val uri = ctx.contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                    ?: return false
                mediaUri = uri
                conn = (parsedUrl.openConnection() as HttpURLConnection).apply {
                    connectTimeout = 15000
                    readTimeout = 30000
                    instanceFollowRedirects = true
                    setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 15; Pixel 7) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36")
                    setRequestProperty("Accept", "*/*")
                }
                conn.connect()
                val code = conn.responseCode
                if (code !in 200..299) {
                    Log.w(TAG, "Download HTTP $code for $host")
                    ctx.contentResolver.delete(uri, null, null)
                    return false
                }
                val out = ctx.contentResolver.openOutputStream(uri)
                if (out == null) {
                    ctx.contentResolver.delete(uri, null, null)
                    return false
                }
                out.use { os ->
                    conn.inputStream.use { input -> input.copyTo(os, 64 * 1024) }
                }
                val done = ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }
                ctx.contentResolver.update(uri, done, null, null)
                Log.i(TAG, "Downloaded $fileName ($host)")
                true
            } else {
                val dir = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS), "Romagram")
                if (!dir.exists() && !dir.mkdirs()) return false
                val file = File(dir, fileName)
                conn = (parsedUrl.openConnection() as HttpURLConnection).apply {
                    connectTimeout = 15000
                    readTimeout = 30000
                    instanceFollowRedirects = true
                    setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 15; Pixel 7) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36")
                    setRequestProperty("Accept", "*/*")
                }
                conn.connect()
                val code = conn.responseCode
                if (code !in 200..299) {
                    Log.w(TAG, "Download HTTP $code for $host")
                    return false
                }
                conn.inputStream.use { input -> file.outputStream().use { output -> input.copyTo(output, 64 * 1024) } }
                MediaScannerConnection.scanFile(ctx, arrayOf(file.absolutePath), arrayOf(mime), null)
                Log.i(TAG, "Downloaded $fileName ($host)")
                true
            }
        } catch (t: Throwable) {
            Log.w(TAG, "Download failed: ${t.javaClass.simpleName}: ${t.message}")
            try {
                mediaUri?.let { ctx.contentResolver.delete(it, null, null) }
            } catch (_: Throwable) {
            }
            false
        } finally {
            try {
                conn?.disconnect()
            } catch (_: Throwable) {
            }
        }
    }

    private fun scheduleDexScan(context: Context, apkPath: String, force: Boolean) {
        bgExecutor.execute {
            val report = DexTargets.resolve(context, apkPath, forceRescan = force)
            Log.i(TAG, "DexKit diagnostics ready: ${report.sumOf { it.descriptors.size }} cached match(es)")
        }
    }
}
