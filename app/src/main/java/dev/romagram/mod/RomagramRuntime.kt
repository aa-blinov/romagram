package dev.romagram.mod

import android.app.Activity
import android.app.AlertDialog
import android.app.Application
import android.content.BroadcastReceiver
import android.content.ClipData
import android.content.ClipboardManager
import android.content.ComponentCallbacks2
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.res.Configuration
import android.content.res.Resources
import android.graphics.BitmapFactory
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
import android.text.Layout
import android.text.Spanned
import android.text.style.URLSpan
import android.text.util.Linkify
import android.util.Log
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import android.view.Gravity
import org.json.JSONObject
import java.io.File
import java.lang.ref.WeakReference
import java.lang.reflect.Constructor
import java.lang.reflect.Field
import java.lang.reflect.InvocationHandler
import java.lang.reflect.InvocationTargetException
import java.lang.reflect.Method
import java.lang.reflect.Proxy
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
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.ThreadFactory
import java.util.concurrent.ThreadPoolExecutor
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import java.util.zip.Adler32

/**
 * Xposed-free native embedded runtime invoked directly by bytecode patches
 * injected into Instagram 459.1.0.56.68 by :patcher. Contains zero references
 * to de.robv.android.xposed.* or org.luckypray.dexkit.*.
 */
object RomagramRuntime {
    private const val TAG = "Romagram"
    private const val TARGET_PKG = "com.instagram.android"
    const val ACTION_OPEN_SETTINGS = "dev.romagram.mod.OPEN_SETTINGS"

    private const val ANALYTICS_SINK_HOST = "http://127.0.0.1:9"
    private const val ANALYTICS_SINK_PIGEON = "$ANALYTICS_SINK_HOST/pigeon_nest"
    private const val ANALYTICS_SINK_EVENTS = "$ANALYTICS_SINK_HOST/logging_client_events"
    private val ANALYTICS_SINK_URI: URI = URI.create("$ANALYTICS_SINK_HOST/blocked")

    private const val DOWNLOAD_ICON_RES_ID = 2131234847
    private const val SEARCH_STRING_RES_ID = 2131984243
    private const val ORIGINAL_IG_CERT_B64 =
        "MIICTTCCAbagAwIBAgIETzHSyzANBgkqhkiG9w0BAQUFADBqMQswCQYDVQQGEwJVUzETMBEGA1UECBMKQ2FsaWZvcm5pYTEWMBQGA1UEBxMNU2FuIEZyYW5jaXNjbzEWMBQGA1UEChMNSW5zdGFncmFtIEluYzEWMBQGA1UEAxMNS2V2aW4gU3lzdHJvbTAgFw0xMjAyMDgwMTQxMzFaGA8yMTEyMDExNTAxNDEzMVowajELMAkGA1UEBhMCVVMxEzARBgNVBAgTCkNhbGlmb3JuaWExFjAUBgNVBAcTDVNhbiBGcmFuY2lzY28xFjAUBgNVBAoTDUluc3RhZ3JhbSBJbmMxFjAUBgNVBAMTDUtldmluIFN5c3Ryb20wgZ8wDQYJKoZIhvcNAQEBBQADgY0AMIGJAoGBAInrysAVZgtCpcCAv2lMUuKenfg6TJSWSwIso40rohV9jkZQlVx4eQasNEvbi30gKpIjFAPUjp4vDfPLkXz6m5dBMUyFBSZz1CrQDywlG+SmsBL7nVszExsOXKC5GThW3DEdxl3EX5fSYy5yvsK0lkrf1dMGddXTcvuvETWaevtVAgMBAAEwDQYJKoZIhvcNAQEFBQADgYEAKu/YRSa1cBkpZ7Z5poW83BLPQAMFiVlNBNiFz6ijETcvuT8sHIumNvBhrrhyB/WhrSb+WHR8MHFPHpuRirLgkNUlAwdlXuq1/t4eZAkxbF0pd5wDe1UPKbytQPpwyUe2FswF2qVTLA7MPs53OnHzcoekrDLyvX/u3oR8usVnGWk="
    private const val MAX_BUFFERED_BODY = 12_000_000
    private const val MAX_RESPONSE_BUFFERS = 8
    private const val MAX_RESPONSE_TOTAL_BYTES = 32_000_000L
    private const val STALE_RESPONSE_BUFFER_MS = 20_000L
    private const val TRIM_LEVEL_RUNNING_LOW = 10
    private const val MAX_CACHED_MEDIA = 300
    private const val MAX_USER_DIRECTORY = 4000
    private const val MAX_AVATAR_DIRECTORY = 2000
    private const val MAX_RES_NAME_CACHE = 512
    private const val ANTI_DELETE_FILE = "romagram_direct_deleted.json"

    private val FILENAME_UNSAFE_REGEX = Regex("[^A-Za-z0-9._-]")
    private val IG_IMAGE_URL_FIELDS = arrayOf("A0F", "A0E", "A0D")

    @Volatile
    var isActive: Boolean = false
        private set

    @Volatile
    private var mainProcess = false

    @Volatile
    private var appContextRef: Context? = null

    @Volatile
    private var currentActivity: WeakReference<Activity>? = null

    private val lifecycleRegistered = AtomicBoolean(false)
    private val receiverRegistered = AtomicBoolean(false)
    private val trimCallbackRegistered = AtomicBoolean(false)

    // Logging guards
    @Volatile private var analyticsBlockLogged = false
    @Volatile private var analytics2Logged = false
    @Volatile private var analytics2WarnLogged = false
    @Volatile private var uploadQualityLogged = false
    @Volatile private var storiesGateLogged = false
    @Volatile private var carouselStartLogged = false
    @Volatile private var lastPagerLockLogged: Boolean? = null
    @Volatile private var linkifyLogged = false
    private val telemetryBlockedSeen = java.util.Collections.synchronizedSet(HashSet<String>())

    // Diagnostics counters
    private val dedupHitCount = AtomicInteger(0)
    private val passthroughSkippedCount = AtomicInteger(0)
    private val prefilterFastPathCount = AtomicInteger(0)
    private val analytics2DroppedCount = AtomicInteger(0)
    private val analyticsEventsDroppedCount = AtomicInteger(0)
    private val analyticsEssentialAllowedCount = AtomicInteger(0)
    private val falcoNativeDroppedCount = AtomicInteger(0)
    @Volatile private var falcoNativeLogged = false
    @Volatile private var essentialAnalyticsUntilMs: Long = 0L
    private val allowEssentialLogging = ThreadLocal<Boolean?>()
    private val essentialEventLogged = java.util.Collections.synchronizedSet(HashSet<String>())
    private val memoryTrimCount = AtomicInteger(0)
    private val bgTrimEscalatedCount = AtomicInteger(0)
    private val componentReenableBlockedCount = AtomicInteger(0)
    private val jobsBlockedCount = AtomicInteger(0)
    private val cleanFeedRemovedCount = AtomicInteger(0)
    private val metaAiHiddenCount = AtomicInteger(0)
    private val confirmPromptCount = AtomicInteger(0)
    private val ghostBlockedCount = AtomicInteger(0)
    private val copyTextCount = AtomicInteger(0)
    private val hdAvatarOpenedCount = AtomicInteger(0)
    private val autoplayBlockedCount = AtomicInteger(0)
    private val exactTimestampsFormattedCount = AtomicInteger(0)
    private val directAntiDeleteCount = AtomicInteger(0)
    private val directViewOnceUnlockedCount = AtomicInteger(0)
    private val frameRateBlockCount = AtomicInteger(0)
    private val scrollDeferAutoplayCount = AtomicInteger(0)
    private val lottieClampCount = AtomicInteger(0)
    private val surgicalSpliceCount = AtomicInteger(0)
    @Volatile private var ghostOnlineLogged = false
    @Volatile private var ghostLiveSeenLogged = false
    @Volatile private var autoplayBlockedLogged = false
    @Volatile private var frameRateBlockLogged = false
    @Volatile private var scrollDeferLogged = false
    private val resEntryNameCache = ConcurrentHashMap<Int, String>(256)
    private val confirmDialogShowing = AtomicBoolean(false)
    @Volatile private var bgTrimEscalatedLogged = false
    @Volatile private var searchCtrlVhField: Field? = null
    @Volatile private var searchVhBtnField: Field? = null
    @Volatile private var searchVhShareField: Field? = null
    @Volatile private var searchVhEditField: Field? = null
    @Volatile private var searchFieldsReady = false
    @Volatile private var directCallOrigMethod: Method? = null
    @Volatile private var directCallFragField: Field? = null
    @Volatile private var feedDoubleTapOrigMethod: Method? = null
    @Volatile private var feedDoubleTapFragField: Field? = null
    @Volatile private var feedDoubleTapSessionField: Field? = null
    @Volatile private var feedUfiOrigMethod: Method? = null
    @Volatile private var feedUfiFragField: Field? = null
    @Volatile private var feedUfiSessionField: Field? = null
    @Volatile private var likeCheckReady = false
    @Volatile private var likeStoreGetMethod: Method? = null
    @Volatile private var likeStoreIsLikedMethod: Method? = null
    @Volatile private var likeMediaKeyMethod: Method? = null
    @Volatile private var directSearchFieldsReady = false
    @Volatile private var dsModelA01: Field? = null
    @Volatile private var dsModelA06: Field? = null
    @Volatile private var dsModelA07: Field? = null
    @Volatile private var dsModelA09: Field? = null
    @Volatile private var dsModelA0A: Field? = null
    @Volatile private var dsAltA01: Field? = null

    // Response pipeline state
    private val responseBuffers = LinkedHashMap<Any, ResponseBuffer>()
    private val responsePassthroughOwners = LinkedHashMap<Any, Long>()
    private val passthroughRing = IdentityRingCache(64)
    private var lastStaleCleanupAt = 0L
    private val transformDedupCache = TransformDedupCache()
    private val claimedIndexRequests = BoundedIdentitySet(128)
    private val indexedResponseOwners = BoundedIdentitySet(128)
    private val responseLock = Any()
    private var responseBufferBytes = 0L
    private val adDispatchOwner = ThreadLocal<Any?>()

    // Download cache state
    private val mediaCache = MediaCache(MAX_CACHED_MEDIA)
    private val userDirectory = UserDirectory(MAX_USER_DIRECTORY)
    private val avatarDirectory = AvatarDirectory(MAX_AVATAR_DIRECTORY)
    private val directAntiDeleteStore = DirectAntiDeleteStore(500)
    @Volatile private var antiDeleteLoaded = false

    // UX / Direct view tracking state (weak identity to avoid retaining Activities)
    private val copyListenerAttached = WeakIdentitySet<View>()
    private val avatarThumbByView = java.util.Collections.synchronizedMap(WeakHashMap<View, String>())
    private val avatarListenerAttached = WeakIdentitySet<View>()
    private val visualViewerListenerAttached = WeakIdentitySet<View>()
    private val visualMediaByController = java.util.Collections.synchronizedMap(WeakHashMap<Any, Pair<String?, String?>>())
    @Volatile private var setUrlParamImageField: Field? = null
    @Volatile private var imageUrlGetUrlMethod: Method? = null
    @Volatile private var avatarChildField: Field? = null
    @Volatile private var textLayoutGetMethod: Method? = null
    @Volatile private var textLayoutA11yMethod: Method? = null
    @Volatile private var directStoreReflectionReady = false
    @Volatile private var dsA0fMethod: Method? = null
    @Volatile private var dsA09Field: Field? = null
    @Volatile private var dsA0CField: Field? = null
    @Volatile private var threadEntryA0IMethod: Method? = null
    @Volatile private var msgA0FMethod: Method? = null
    @Volatile private var msgA2AMethod: Method? = null
    @Volatile private var msgTextField: Field? = null
    @Volatile private var userHelperA01Method: Method? = null
    @Volatile private var updateEventCtor: Constructor<*>? = null
    @Volatile private var updateEventTypeReplace: Any? = null
    @Volatile private var busPublishMethod: Method? = null
    @Volatile private var visualFieldsReady = false
    @Volatile private var visualItemPhotoField: Field? = null
    @Volatile private var visualItemMediaField: Field? = null
    @Volatile private var visualItemVideoUrlField: Field? = null
    @Volatile private var visualItemR5Field: Field? = null
    @Volatile private var visualCtrlActivityField: Field? = null
    @Volatile private var visualCtrlRootField: Field? = null
    @Volatile private var visualCtrlContentField: Field? = null

    // Menu injection state
    private val mediaMenuInjectedLists = BoundedIdentitySet(256)
    private val reelsInjectedBuilders = BoundedIdentitySet(512)
    private val reelsInjectingGuard = ThreadLocal<Boolean?>()
    private val linkifyInProgress = ThreadLocal<Boolean?>()
    private val mimicryMenuInjected = BoundedIdentitySet(128)
    private val mimicryInjectedRows = BoundedIdentitySet(256)

    // Cached reflection handles
    private val reflectionLock = Any()
    @Volatile private var hostClassLoader: ClassLoader? = null

    // X.04fl / X.04ol / X.06BQ / X.0fde
    @Volatile private var flFieldsReady = false
    @Volatile private var flA07: Field? = null
    @Volatile private var flA08: Field? = null
    @Volatile private var flA09: Field? = null
    @Volatile private var olDispatchMethod: Method? = null
    @Volatile private var olDispatchChecked = false
    @Volatile private var mqttA0S: Field? = null
    @Volatile private var mqttChecked = false
    @Volatile private var cUhChecked = false
    @Volatile private var cUhA00: Field? = null
    @Volatile private var cUhA01: Field? = null
    @Volatile private var cachedSpoofedSigningInfo: Any? = null
    @Volatile private var spoofedSigningLogged = false
    @Volatile private var batchEmeMethod: Method? = null
    @Volatile private var batchE5AMethod: Method? = null
    @Volatile private var batchUnlockMethod: Method? = null
    @Volatile private var listenerOnSuccessMethod: Method? = null
    @Volatile private var fdeA02: Field? = null
    @Volatile private var bitrateA01: Field? = null
    @Volatile private var bitrateA04: Field? = null
    @Volatile private var bitrateChecked = false

    // Menu reflection handles
    @Volatile private var menuOptionInitDone = false
    @Volatile private var downloadOption: Any? = null
    @Volatile private var copyLinkOption: Any? = null
    @Volatile private var pkhClass: Class<*>? = null
    @Volatile private var pkhA00: Field? = null
    @Volatile private var pkhA01: Field? = null
    @Volatile private var pkhA02: Field? = null
    @Volatile private var pkhA03: Field? = null
    @Volatile private var nelA02: Field? = null
    @Volatile private var nqgA05: Field? = null
    @Volatile private var blyA0LMethod: Method? = null
    @Volatile private var bmjA0O: Field? = null
    @Volatile private var bmjA0bMethod: Method? = null
    @Volatile private var mimicryReady = false
    @Volatile private var mimicryCtor: Constructor<*>? = null
    @Volatile private var mimicryCbIface: Class<*>? = null
    @Volatile private var mimicryFragA01: Field? = null
    @Volatile private var mimicryFragA00: Field? = null
    @Volatile private var mimicryRowA0A: Field? = null
    @Volatile private var mimicryAdapterA02: Field? = null
    @Volatile private var mimicryHolderA01: Field? = null
    @Volatile private var cachedFunction0: Any? = null

    // UI caches
    @Volatile private var cachedDownloadIconRes: Int = 0
    @Volatile private var cachedLabelLocale: String? = null
    @Volatile private var cachedDownloadLabel: String? = null
    private val swipePagerCache = WeakHashMap<View, WeakReference<View>>()
    private val pagerLockedState = WeakHashMap<View, Boolean>()
    @Volatile private var setUserInputEnabledMethod: Method? = null

    private val unsafeAllocPair: Pair<Any, Method> by lazy(LazyThreadSafetyMode.PUBLICATION) {
        val unsafeCls = Class.forName("sun.misc.Unsafe")
        val f = unsafeCls.getDeclaredField("theUnsafe")
        f.isAccessible = true
        val unsafe = f.get(null)!!
        val m = unsafeCls.getMethod("allocateInstance", Class::class.java)
        unsafe to m
    }

    // Low-power background executors: efficiency cores + 15s idle spin-down.
    private val bgExecutor = newIdleSingleExecutor("RomagramBg", LinkedBlockingQueue())
    private val indexExecutor = ThreadPoolExecutor(
        1, 1, 15L, TimeUnit.SECONDS,
        ArrayBlockingQueue(4),
        namedBackgroundThreadFactory("RomagramIndex"),
        ThreadPoolExecutor.DiscardOldestPolicy()
    ).apply { allowCoreThreadTimeOut(true) }
    private val downloadExecutor = newIdleSingleExecutor("RomagramDownload", LinkedBlockingQueue())
    private val mainHandler = Handler(Looper.getMainLooper())

    private fun newIdleSingleExecutor(name: String, queue: BlockingQueue<Runnable>): ThreadPoolExecutor =
        ThreadPoolExecutor(1, 1, 15L, TimeUnit.SECONDS, queue, namedBackgroundThreadFactory(name))
            .apply { allowCoreThreadTimeOut(true) }

    private fun namedBackgroundThreadFactory(name: String): ThreadFactory = ThreadFactory { runnable ->
        Thread({
            try {
                Process.setThreadPriority(Process.THREAD_PRIORITY_BACKGROUND)
            } catch (_: Throwable) {
            }
            runnable.run()
        }, name).apply { isDaemon = true }
    }

    private fun findFieldSafe(cls: Class<*>?, name: String): Field? {
        if (cls == null) return null
        var cur: Class<*>? = cls
        while (cur != null) {
            try {
                return cur.getDeclaredField(name).apply { isAccessible = true }
            } catch (_: NoSuchFieldException) {
                cur = cur.superclass
            } catch (_: Throwable) {
                return null
            }
        }
        return null
    }

    private fun findMethodSafe(cls: Class<*>?, name: String, vararg params: Class<*>): Method? {
        if (cls == null) return null
        var cur: Class<*>? = cls
        while (cur != null) {
            try {
                return cur.getDeclaredMethod(name, *params).apply { isAccessible = true }
            } catch (_: NoSuchMethodException) {
                cur = cur.superclass
            } catch (_: Throwable) {
                return null
            }
        }
        return null
    }

    private fun loadHostClass(name: String, fallback: ClassLoader? = null): Class<*>? {
        val cl = hostClassLoader ?: fallback ?: RomagramRuntime::class.java.classLoader
        return try {
            Class.forName(name, false, cl)
        } catch (_: Throwable) {
            try {
                Class.forName(name)
            } catch (_: Throwable) {
                null
            }
        }
    }

    private fun ensureMenuOptions(cl: ClassLoader?) {
        if (menuOptionInitDone) return
        synchronized(reflectionLock) {
            if (menuOptionInitDone) return
            if (cl != null && hostClassLoader == null) hostClassLoader = cl
            try {
                val optCls = loadHostClass("com.instagram.feed.media.mediaoption.MediaOption\$Option", cl)
                if (optCls != null) {
                    downloadOption = findFieldSafe(optCls, "DOWNLOAD")?.get(null)
                    copyLinkOption = findFieldSafe(optCls, "COPY_LINK")?.get(null)
                }
                val pkCls = loadHostClass("X.0Pkh", cl)
                pkhClass = pkCls
                pkhA00 = findFieldSafe(pkCls, "A00")
                pkhA01 = findFieldSafe(pkCls, "A01")
                pkhA02 = findFieldSafe(pkCls, "A02")
                pkhA03 = findFieldSafe(pkCls, "A03")
                nelA02 = findFieldSafe(loadHostClass("X.0nel", cl), "A02")
                nqgA05 = findFieldSafe(loadHostClass("X.0nqg", cl), "A05")
                val bmjCls = loadHostClass("X.0Bmj", cl)
                bmjA0O = findFieldSafe(bmjCls, "A0O")
                menuOptionInitDone = true
            } catch (t: Throwable) {
                Log.w(TAG, "Menu option init failed: ${t.javaClass.simpleName}: ${t.message}")
            }
        }
    }

    private fun ensureMimicryReflection(cl: ClassLoader?) {
        if (mimicryReady) return
        synchronized(reflectionLock) {
            if (mimicryReady) return
            try {
                val fragCls = loadHostClass("X.0R5p", cl)
                val rowCls = loadHostClass("X.0JCi", cl)
                val cbIface = loadHostClass("X.0faA", cl)
                val fnIface = loadHostClass("kotlin.jvm.functions.Function0", cl)
                val imageUrlCls = loadHostClass("com.instagram.common.typedurl.ImageUrl", cl)
                val dfCls = loadHostClass("X.0D7l", cl)
                val krzCls = loadHostClass("X.0KRZ", cl)
                val adapterCls = loadHostClass("X.0HUf", cl)
                if (fragCls != null && rowCls != null && cbIface != null && fnIface != null &&
                    imageUrlCls != null && dfCls != null && krzCls != null
                ) {
                    mimicryCtor = rowCls.getDeclaredConstructor(
                        dfCls, imageUrlCls, krzCls,
                        Integer::class.java, Integer::class.java, Integer::class.java, Integer::class.java,
                        String::class.java, String::class.java, String::class.java,
                        fnIface, Int::class.javaPrimitiveType,
                        Boolean::class.javaPrimitiveType, Boolean::class.javaPrimitiveType,
                        Boolean::class.javaPrimitiveType, Boolean::class.javaPrimitiveType,
                        Boolean::class.javaPrimitiveType, Boolean::class.javaPrimitiveType
                    ).apply { isAccessible = true }
                    mimicryCbIface = cbIface
                    mimicryFragA01 = findFieldSafe(fragCls, "A01")
                    mimicryFragA00 = findFieldSafe(fragCls, "A00")
                    mimicryRowA0A = findFieldSafe(rowCls, "A0A")
                    mimicryAdapterA02 = findFieldSafe(adapterCls, "A02")
                }
                mimicryReady = true
            } catch (t: Throwable) {
                Log.w(TAG, "Mimicry reflection init failed: ${t.javaClass.simpleName}: ${t.message}")
            }
        }
    }

    private fun getCachedFunction0(cl: ClassLoader?): Any? {
        cachedFunction0?.let { return it }
        synchronized(reflectionLock) {
            cachedFunction0?.let { return it }
            return try {
                val fnIface = loadHostClass("kotlin.jvm.functions.Function0", cl) ?: return null
                val unitCls = loadHostClass("kotlin.Unit", cl) ?: return null
                val unit = findFieldSafe(unitCls, "INSTANCE")?.get(null)
                val proxy = Proxy.newProxyInstance(
                    fnIface.classLoader,
                    arrayOf(fnIface),
                    InvocationHandler { p, method, _ ->
                        when (method.name) {
                            "invoke" -> unit
                            "toString" -> "RomagramDownloadRowAction"
                            "hashCode" -> System.identityHashCode(p)
                            "equals" -> false
                            else -> null
                        }
                    }
                )
                cachedFunction0 = proxy
                proxy
            } catch (_: Throwable) {
                null
            }
        }
    }

    private fun allocateInstance(clazz: Class<*>): Any {
        val (unsafe, method) = unsafeAllocPair
        return method.invoke(unsafe, clazz)!!
    }

    @JvmStatic
    fun runtimeMode(): String = "native-embedded"

    @JvmStatic
    fun runtimeStats(): String {
        val bufferCount: Int
        val bufferBytes: Long
        synchronized(responseLock) {
            bufferCount = responseBuffers.size
            bufferBytes = responseBufferBytes
        }
        return "Mode: native-embedded (no LSPatch), " +
            "buffers: $bufferCount/$MAX_RESPONSE_BUFFERS (${bufferBytes / 1024} KiB / ${MAX_RESPONSE_TOTAL_BYTES / 1024} KiB), " +
            "media cache: ${mediaCache.size()}/$MAX_CACHED_MEDIA, users: ${userDirectory.size()}/$MAX_USER_DIRECTORY, " +
            "index queue: ${indexExecutor.queue.size}/4, " +
            "dedup hits: ${dedupHitCount.get()}, passthrough skips: ${passthroughSkippedCount.get()}, " +
            "prefilter fast-path: ${prefilterFastPathCount.get()}, analytics2 dropped: ${analytics2DroppedCount.get()}, " +
            "falco native dropped: ${falcoNativeDroppedCount.get()}, " +
            "events dropped: ${analyticsEventsDroppedCount.get()}, essential allowed: ${analyticsEssentialAllowedCount.get()}, " +
            "bg disabled: ${BackgroundSaver.lastStats?.disabledCount ?: 0}/20, " +
            "jobs cancelled: ${BackgroundSaver.lastStats?.cancelledJobs ?: 0}, " +
            "jobs blocked: ${jobsBlockedCount.get()}, " +
            "bg trims: ${bgTrimEscalatedCount.get()}, " +
            "reenable blocked: ${componentReenableBlockedCount.get()}, " +
            "clean feed removed: ${cleanFeedRemovedCount.get()}, " +
            "meta ai hidden: ${metaAiHiddenCount.get()}, " +
            "confirm prompts: ${confirmPromptCount.get()}, " +
            "ghost blocked: ${ghostBlockedCount.get()}, " +
            "copied: ${copyTextCount.get()}, " +
            "hd avatar: ${hdAvatarOpenedCount.get()}, " +
            "autoplay blocked: ${autoplayBlockedCount.get()}, " +
            "exact timestamps: ${exactTimestampsFormattedCount.get()}, " +
            "anti-delete: ${directAntiDeleteCount.get()}, " +
            "view-once unlocked: ${directViewOnceUnlockedCount.get()}, " +
            "hz lock: ${frameRateBlockCount.get()}, " +
            "scroll defer: ${scrollDeferAutoplayCount.get()}, " +
            "lottie clamp: ${lottieClampCount.get()}, " +
            "surgical splice: ${surgicalSpliceCount.get()}, " +
            "avatars: ${avatarDirectory.size()}/$MAX_AVATAR_DIRECTORY, " +
            "trims: ${memoryTrimCount.get()}"
    }

    // --- App lifecycle & UI entrypoints -----------------------------------

    @JvmStatic
    fun onAppCreateBefore(app: Application) {
        try {
            isActive = true
            hostClassLoader = app.classLoader
            val procName = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                Application.getProcessName()
            } else {
                app.packageName
            }
            mainProcess = procName == null || procName == app.packageName
            RomagramPrefs.init(app)
            appContextRef = app.applicationContext
            registerMemoryTrimCallback(app)
            if (mainProcess) {
                RomagramPrefs.setChangeListener { key, _ ->
                    if (key == RomagramPrefs.KEY_BACKGROUND_SAVER || key == RomagramPrefs.KEY_DISABLE_FBNS_MQTT) {
                        appContextRef?.let { ctx -> bgExecutor.execute { BackgroundSaver.apply(ctx) } }
                    }
                }
                registerActivityLifecycleCallbacks(app)
            }
        } catch (t: Throwable) {
            Log.w(TAG, "onAppCreateBefore failed: ${t.javaClass.simpleName}: ${t.message}")
        }
    }

    @JvmStatic
    fun onAppCreateAfter(app: Application) {
        try {
            RomagramPrefs.init(app)
            if (appContextRef == null) appContextRef = app.applicationContext
            if (mainProcess) {
                bgExecutor.execute {
                    BackgroundSaver.apply(app)
                    BrandAssets.preload()
                    loadAntiDeleteStoreLocked(app)
                }
            }
            Log.i(TAG, "Native embedded runtime initialized (pkg=${app.packageName}, mainProcess=$mainProcess)")
        } catch (t: Throwable) {
            Log.w(TAG, "onAppCreateAfter failed: ${t.javaClass.simpleName}: ${t.message}")
        }
    }

    private fun registerActivityLifecycleCallbacks(app: Application) {
        if (!lifecycleRegistered.compareAndSet(false, true)) return
        app.registerActivityLifecycleCallbacks(object : Application.ActivityLifecycleCallbacks {
            override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) {}
            override fun onActivityStarted(activity: Activity) {}
            override fun onActivityResumed(activity: Activity) {
                if (currentActivity?.get() !== activity) {
                    currentActivity = WeakReference(activity)
                }
                registerSettingsReceiver(activity)
            }
            override fun onActivityPaused(activity: Activity) {}
            override fun onActivityStopped(activity: Activity) {}
            override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) {}
            override fun onActivityDestroyed(activity: Activity) {
                if (currentActivity?.get() === activity) {
                    currentActivity = null
                }
            }
        })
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
                    passthroughRing.clear()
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
                    avatarDirectory.trimTo(500)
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
                avatarDirectory.trimTo(200)
                transformDedupCache.clear()
                BrandAssets.trimMemory()
            }
        })
    }

    private fun registerSettingsReceiver(activity: Activity) {
        if (!receiverRegistered.compareAndSet(false, true)) return
        val appCtx = activity.applicationContext
        val filter = IntentFilter(ACTION_OPEN_SETTINGS)
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) {
                val act = currentActivity?.get() ?: return
                mainHandler.post { openSettings(act) }
            }
        }
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                appCtx.registerReceiver(receiver, filter, Context.RECEIVER_EXPORTED)
            } else {
                appCtx.registerReceiver(receiver, filter)
            }
            Log.i(TAG, "Broadcast receiver registered for $ACTION_OPEN_SETTINGS")
        } catch (t: Throwable) {
            receiverRegistered.set(false)
            Log.w(TAG, "Settings receiver register failed: ${t.javaClass.simpleName}: ${t.message}")
        }
    }

    private fun openSettings(act: Activity) {
        SettingsDialog.show(
            activity = act,
            onRescan = {},
            onRestart = { restartInstagram(act) },
            statsProvider = { runtimeStats() },
            nativeMode = true
        )
    }

    private fun restartInstagram(activity: Activity) {
        try {
            val ctx = activity.applicationContext
            val launch = ctx.packageManager.getLaunchIntentForPackage(ctx.packageName) ?: return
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

    @JvmStatic
    fun onActionBarInit(obj: Any?) {
        try {
            val view = obj as? View ?: return
            view.isLongClickable = true
            view.setOnLongClickListener { v ->
                try {
                    val act = (v.context as? Activity) ?: currentActivity?.get()
                    if (act != null) {
                        openSettings(act)
                        true
                    } else {
                        Toast.makeText(v.context, "Romagram active", Toast.LENGTH_SHORT).show()
                        false
                    }
                } catch (t: Throwable) {
                    Log.w(TAG, "ActionBar long-click failed: ${t.javaClass.simpleName}: ${t.message}")
                    false
                }
            }
        } catch (t: Throwable) {
            Log.w(TAG, "onActionBarInit failed: ${t.javaClass.simpleName}: ${t.message}")
        }
    }

    @JvmStatic
    fun onSettingsCreateView(compose: View?): View? {
        if (compose == null || compose.parent != null) return compose
        val ctx = compose.context ?: return compose
        return try {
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
            wrapper.addView(
                divider,
                LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    maxOf(1, dpFor(ctx, 1))
                )
            )
            wrapper.addView(
                buildRomagramSettingsRow(ctx),
                LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    dpFor(ctx, 58)
                )
            )
            Log.i(TAG, "Injected Romagram row into Settings and activity")
            wrapper
        } catch (t: Throwable) {
            Log.w(TAG, "Settings row inject failed: ${t.javaClass.simpleName}: ${t.message}")
            compose
        }
    }

    private fun isNightMode(ctx: Context): Boolean =
        (ctx.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
            Configuration.UI_MODE_NIGHT_YES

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
            openSettings(act)
        }
        return row
    }

    @JvmStatic
    fun onSwipeTouch(container: View, event: MotionEvent?): Boolean {
        return try {
            val disabled = RomagramPrefs.isDisableSwipeEnabled()
            if (!disabled && pagerLockedState.isEmpty()) return false
            if (event != null && event.actionMasked == MotionEvent.ACTION_DOWN) {
                var pager = swipePagerCache[container]?.get()
                if (pager == null || !pager.isAttachedToWindow) {
                    if (!disabled) return false
                    pager = findViewPager2(container) ?: return disabled
                    swipePagerCache[container] = WeakReference(pager)
                    pagerLockedState.remove(pager)
                }
                if (pagerLockedState[pager] != disabled) {
                    try {
                        val m = setUserInputEnabledMethod ?: findMethodSafe(
                            pager.javaClass,
                            "setUserInputEnabled",
                            Boolean::class.javaPrimitiveType!!
                        )?.also { setUserInputEnabledMethod = it }
                        m?.invoke(pager, !disabled)
                        pagerLockedState[pager] = disabled
                        if (lastPagerLockLogged != disabled) {
                            lastPagerLockLogged = disabled
                            Log.i(TAG, "Swipe tab pager userInputEnabled=${!disabled}")
                        }
                    } catch (t: Throwable) {
                        Log.w(TAG, "Swipe pager sync failed: ${t.javaClass.simpleName}: ${t.message}")
                    }
                }
            }
            disabled
        } catch (t: Throwable) {
            Log.w(TAG, "onSwipeTouch failed: ${t.javaClass.simpleName}: ${t.message}")
            false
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

    @JvmStatic
    fun onBrowserLiteCreate(activity: Activity): Boolean {
        return try {
            if (!RomagramPrefs.isExternalBrowserEnabled()) return false
            val data = activity.intent?.data ?: return false
            val scheme = data.scheme?.lowercase(Locale.US)
            if (scheme != "http" && scheme != "https") return false
            val target = if (data.host == "l.instagram.com") data.getQueryParameter("u") else data.toString()
            if (target.isNullOrEmpty()) return false
            if (!target.startsWith("http://", ignoreCase = true) &&
                !target.startsWith("https://", ignoreCase = true)
            ) return false
            val parsedTarget = Uri.parse(target)
            val external = Intent(Intent.ACTION_VIEW, parsedTarget).apply {
                addCategory(Intent.CATEGORY_BROWSABLE)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            activity.startActivity(external)
            activity.finish()
            Log.i(TAG, "Opened link in external browser: ${parsedTarget.host}")
            true
        } catch (t: Throwable) {
            Log.w(TAG, "External browser redirect failed: ${t.javaClass.simpleName}: ${t.message}")
            false
        }
    }

    @JvmStatic
    fun filterIgTextViewText(tv: TextView, text: CharSequence?): CharSequence? {
        return try {
            if (!RomagramPrefs.cachedHideMetaAi || tv is EditText || text == null) return text
            if (!isMetaAiSearchPlaceholder(text)) return text
            metaAiHiddenCount.incrementAndGet()
            localizedSearchHint(tv.context)
        } catch (t: Throwable) {
            Log.w(TAG, "filterIgTextViewText failed: ${t.javaClass.simpleName}: ${t.message}")
            text
        }
    }

    private fun isMetaAiSearchPlaceholder(text: CharSequence): Boolean {
        val len = text.length
        if (len < 8 || len > 48) return false
        val trimmed = text.toString().trim()
        return trimmed.equals("Ask Meta AI", ignoreCase = true) ||
            trimmed.equals("Ask Meta AI or Search", ignoreCase = true) ||
            trimmed.equals("Search or ask Meta AI", ignoreCase = true) ||
            trimmed.startsWith("Ask Meta AI or ", ignoreCase = true) ||
            trimmed.startsWith("Search or ask Meta AI", ignoreCase = true) ||
            trimmed.startsWith("Спроси Meta AI", ignoreCase = true) ||
            trimmed.startsWith("Поиск или Meta AI", ignoreCase = true)
    }

    @JvmStatic
    fun onIgTextViewSetText(tv: TextView, text: CharSequence?) {
        try {
            if (tv is EditText || text == null) return
            if (RomagramPrefs.cachedLinkifyComments && text.length >= 12) {
                if (text.contains("http://") || text.contains("https://")) {
                    if (!(text is Spanned && text.getSpans(0, text.length, URLSpan::class.java).isNotEmpty())) {
                        if (linkifyInProgress.get() != true) {
                            linkifyInProgress.set(true)
                            try {
                                tv.linksClickable = true
                                Linkify.addLinks(tv, Linkify.WEB_URLS)
                                if (!linkifyLogged) {
                                    linkifyLogged = true
                                    Log.i(TAG, "Linkified IgTextView with URL")
                                }
                            } finally {
                                linkifyInProgress.set(null)
                            }
                        }
                    }
                }
            }
            if (RomagramPrefs.cachedCopyText) {
                attachCopyListenerIfEligible(tv, text)
            }
        } catch (t: Throwable) {
            Log.w(TAG, "IgTextView hook failed: ${t.javaClass.simpleName}: ${t.message}")
        }
    }

    private fun cachedResEntryName(res: Resources?, id: Int): String? {
        if (res == null || id == View.NO_ID || id == 0) return null
        val cached = resEntryNameCache[id]
        if (cached != null) return if (cached.isEmpty()) null else cached
        val resolved = try {
            res.getResourceEntryName(id)
        } catch (_: Throwable) {
            null
        }
        if (resEntryNameCache.size < MAX_RES_NAME_CACHE) {
            resEntryNameCache.putIfAbsent(id, resolved ?: "")
        }
        return resolved
    }

    private fun safeResEntryName(view: View?): String? {
        if (view == null) return null
        return cachedResEntryName(view.resources, view.id)
    }

    private fun copyTextToClipboard(ctx: Context, text: String, source: String) {
        val cleaned = text.trim()
        if (cleaned.isEmpty()) return
        try {
            val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
            cm.setPrimaryClip(ClipData.newPlainText("Romagram", cleaned))
            copyTextCount.incrementAndGet()
            val msg = if (isRussianLocale(ctx)) "Скопировано" else "Copied"
            Toast.makeText(ctx, msg, Toast.LENGTH_SHORT).show()
            Log.i(TAG, "Copied text [$source] (${cleaned.length} chars)")
        } catch (t: Throwable) {
            Log.w(TAG, "Copy text failed: ${t.javaClass.simpleName}: ${t.message}")
        }
    }

    private fun attachCopyListenerIfEligible(tv: TextView, text: CharSequence) {
        if (copyListenerAttached.contains(tv)) return
        if (!UxFeatureRules.shouldAttachLongPressCopy(tv.javaClass.name, safeResEntryName(tv), text)) return
        if (!copyListenerAttached.addIfAbsent(tv)) return
        tv.isLongClickable = true
        tv.setOnLongClickListener { v ->
            try {
                val current = (v as? TextView)?.text?.toString() ?: return@setOnLongClickListener false
                if (current.isBlank()) return@setOnLongClickListener false
                try { v.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS) } catch (_: Throwable) {}
                copyTextToClipboard(v.context, current, "textview")
                true
            } catch (t: Throwable) {
                Log.w(TAG, "Copy long-click failed: ${t.javaClass.simpleName}: ${t.message}")
                false
            }
        }
    }

    @JvmStatic
    fun onIgTextLayoutViewSetLayout(view: View?, layout: Layout?) {
        try {
            if (view == null || layout == null || !RomagramPrefs.cachedCopyText) return
            if (copyListenerAttached.contains(view)) return
            if (!copyListenerAttached.addIfAbsent(view)) return
            view.isLongClickable = true
            view.setOnLongClickListener { v ->
                try {
                    val text = try {
                        val m = textLayoutGetMethod ?: findMethodSafe(v.javaClass, "getTextLayout")?.also { textLayoutGetMethod = it }
                        val l = m?.invoke(v) as? Layout
                        l?.text?.toString()
                            ?: run {
                                val m2 = textLayoutA11yMethod
                                    ?: findMethodSafe(v.javaClass, "getTextForAccessibility")?.also { textLayoutA11yMethod = it }
                                (m2?.invoke(v) as? CharSequence)?.toString()
                            }
                    } catch (_: Throwable) {
                        null
                    }
                    if (text.isNullOrBlank()) return@setOnLongClickListener false
                    try { v.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS) } catch (_: Throwable) {}
                    copyTextToClipboard(v.context, text, "textlayout")
                    true
                } catch (t: Throwable) {
                    Log.w(TAG, "TextLayout copy long-click failed: ${t.javaClass.simpleName}: ${t.message}")
                    false
                }
            }
        } catch (t: Throwable) {
            Log.w(TAG, "onIgTextLayoutViewSetLayout failed: ${t.javaClass.simpleName}: ${t.message}")
        }
    }

    private fun extractImageUrlString(imageUrlObj: Any?): String? {
        if (imageUrlObj == null) return null
        if (imageUrlObj is String) return imageUrlObj
        return try {
            val m = imageUrlGetUrlMethod ?: findMethodSafe(imageUrlObj.javaClass, "getUrl")?.also {
                imageUrlGetUrlMethod = it
            }
            m?.invoke(imageUrlObj) as? String
        } catch (_: Throwable) {
            null
        }
    }

    @JvmStatic
    fun onIgImageViewSetUrl(view: View?, urlParams: Any?) {
        try {
            if (view == null || urlParams == null || !RomagramPrefs.cachedHdAvatar) return
            val clsName = view.javaClass.name
            if (!clsName.contains("CircularImageView") && !clsName.contains("CornerPunchedImageView")) return
            val parentView = view.parent as? View
            if (!UxFeatureRules.isProfileAvatarView(clsName, safeResEntryName(view), safeResEntryName(parentView))) return
            val imageUrlObj = try {
                val f = setUrlParamImageField ?: findFieldSafe(urlParams.javaClass, "A05")?.also {
                    setUrlParamImageField = it
                }
                f?.get(urlParams)
            } catch (_: Throwable) {
                null
            } ?: return
            onProfileAvatarBound(view, imageUrlObj)
        } catch (t: Throwable) {
            Log.w(TAG, "onIgImageViewSetUrl failed: ${t.javaClass.simpleName}: ${t.message}")
        }
    }

    @JvmStatic
    fun onProfileAvatarBound(view: View?, imageUrlObj: Any?) {
        try {
            if (view == null || !RomagramPrefs.cachedHdAvatar) return
            val url = extractImageUrlString(imageUrlObj) ?: return
            if (!url.startsWith("http")) return
            avatarThumbByView[view] = url
            attachAvatarLongClick(view, view)
            if (view.javaClass.name.contains("ReelAvatarWithBadgeView")) {
                val child = try {
                    val f = avatarChildField ?: findFieldSafe(view.javaClass, "A01")?.also { avatarChildField = it }
                    f?.get(view) as? View
                } catch (_: Throwable) {
                    null
                }
                if (child != null) {
                    avatarThumbByView[child] = url
                    attachAvatarLongClick(child, view)
                }
            }
        } catch (t: Throwable) {
            Log.w(TAG, "onProfileAvatarBound failed: ${t.javaClass.simpleName}: ${t.message}")
        }
    }

    private fun attachAvatarLongClick(target: View, fallbackOwner: View) {
        if (avatarListenerAttached.contains(target)) return
        if (!avatarListenerAttached.addIfAbsent(target)) return
        target.isLongClickable = true
        target.setOnLongClickListener { v ->
            try {
                val act = (v.context as? Activity) ?: currentActivity?.get() ?: return@setOnLongClickListener false
                val thumb = avatarThumbByView[v] ?: avatarThumbByView[fallbackOwner] ?: return@setOnLongClickListener false
                try { v.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS) } catch (_: Throwable) {}
                openHdAvatarViewer(act, thumb)
                true
            } catch (t: Throwable) {
                Log.w(TAG, "Avatar long-click failed: ${t.javaClass.simpleName}: ${t.message}")
                false
            }
        }
    }

    private fun findVisibleUsernameOnScreen(activity: Activity): String? {
        val decor = activity.window?.decorView ?: return null
        val queue = java.util.ArrayDeque<View>()
        queue.add(decor)
        var visited = 0
        while (queue.isNotEmpty() && visited < 220) {
            val cur = queue.removeFirst()
            visited++
            if (cur.visibility != View.VISIBLE) continue
            val name = safeResEntryName(cur)
            if (cur is TextView && name != null && (name.contains("action_bar_title") || name.contains("action_bar_large_title"))) {
                val t = cur.text?.toString()?.trim()
                if (!t.isNullOrEmpty() && !t.contains(' ')) return t
            }
            if (cur is ViewGroup) {
                for (i in 0 until cur.childCount) queue.add(cur.getChildAt(i))
            }
        }
        return null
    }

    private fun openHdAvatarViewer(activity: Activity, thumbUrl: String) {
        if (activity.isFinishing || activity.isDestroyed) return
        try {
            val visibleUser = findVisibleUsernameOnScreen(activity)
            val hdUrl = avatarDirectory.lookupByThumbPath(urlPathKey(thumbUrl))
                ?: avatarDirectory.lookupByUsername(visibleUser)
                ?: thumbUrl
            hdAvatarOpenedCount.incrementAndGet()
            Log.i(TAG, "HD avatar viewer opened (user=${visibleUser ?: "unknown"}, hd=${hdUrl != thumbUrl})")

            val ru = isRussianLocale(activity)
            val imgView = ImageView(activity).apply {
                adjustViewBounds = true
                scaleType = ImageView.ScaleType.FIT_CENTER
                setBackgroundColor(0xFF000000.toInt())
                val size = dpFor(activity, 320)
                layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, size)
            }
            val dialog = AlertDialog.Builder(activity)
                .setTitle(if (visibleUser != null) "@$visibleUser" else if (ru) "Фото профиля (HD)" else "Profile Photo (HD)")
                .setView(imgView)
                .setPositiveButton(if (ru) "Скачать" else "Download") { _, _ ->
                    val base = (visibleUser ?: "avatar").replace(FILENAME_UNSAFE_REGEX, "_").ifEmpty { "avatar" }
                    val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
                    val fileName = "${base}_avatar_${stamp}.jpg"
                    val appCtx = activity.applicationContext
                    downloadExecutor.execute {
                        val ok = downloadToDownloads(appCtx, hdUrl, fileName, false)
                        mainHandler.post {
                            val msg = if (ok) {
                                if (ru) "Аватарка сохранена в Downloads/Romagram" else "Avatar saved to Downloads/Romagram"
                            } else {
                                if (ru) "Не удалось скачать аватарку" else "Failed to download avatar"
                            }
                            Toast.makeText(appCtx, msg, Toast.LENGTH_SHORT).show()
                        }
                    }
                }
                .setNegativeButton(if (ru) "Закрыть" else "Close", null)
                .create()
            dialog.show()

            downloadExecutor.execute {
                var conn: HttpURLConnection? = null
                try {
                    conn = (URL(hdUrl).openConnection() as HttpURLConnection).apply {
                        connectTimeout = 10000
                        readTimeout = 15000
                        instanceFollowRedirects = true
                    }
                    conn.connect()
                    if (conn.responseCode in 200..299) {
                        val bytes = conn.inputStream.use { it.readBytes() }
                        val bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                        if (bmp != null) {
                            mainHandler.post {
                                if (dialog.isShowing) imgView.setImageBitmap(bmp)
                            }
                        }
                    }
                } catch (t: Throwable) {
                    Log.w(TAG, "HD avatar load failed: ${t.javaClass.simpleName}: ${t.message}")
                } finally {
                    try { conn?.disconnect() } catch (_: Throwable) {}
                }
            }
        } catch (t: Throwable) {
            Log.w(TAG, "openHdAvatarViewer failed: ${t.javaClass.simpleName}: ${t.message}")
        }
    }

    @JvmStatic
    fun onAutoplayBlocked() {
        autoplayBlockedCount.incrementAndGet()
        if (!autoplayBlockedLogged) {
            autoplayBlockedLogged = true
            Log.i(TAG, "Feed video autoplay blocked")
        }
    }

    @JvmStatic
    fun shouldBlockSurfaceFrameRate(frameRate: Float): Boolean {
        if (!RomagramPrefs.cachedHighRefreshRate) return false
        if (!SmoothnessRules.shouldBlockSurfaceFrameRate(frameRate)) return false
        frameRateBlockCount.incrementAndGet()
        if (!frameRateBlockLogged) {
            frameRateBlockLogged = true
            Log.i(TAG, "Blocked Surface.setFrameRate($frameRate) to keep high refresh rate")
        }
        return true
    }

    @JvmStatic
    fun shouldDeferAutoplayForScroll(forcedObj: Any?, velocityPxPerSec: Long): Boolean {
        if (!RomagramPrefs.cachedSmoothScroll) return false
        if (!SmoothnessRules.shouldDeferAutoplayForScroll(velocityPxPerSec, forcedObj != null)) return false
        scrollDeferAutoplayCount.incrementAndGet()
        if (!scrollDeferLogged) {
            scrollDeferLogged = true
            Log.i(TAG, "Deferred feed video autoplay during scroll (velocity=${velocityPxPerSec}px/s)")
        }
        return true
    }

    @JvmStatic
    fun filterLottieRepeatCount(repeatCount: Int): Int {
        if (!RomagramPrefs.cachedSmoothScroll) return repeatCount
        val clamped = SmoothnessRules.clampLottieRepeatCount(repeatCount)
        if (clamped != repeatCount) lottieClampCount.incrementAndGet()
        return clamped
    }

    @JvmStatic
    fun formatExactTimestamp(timestampSec: Double, nowSec: Double): String? {
        return try {
            if (!RomagramPrefs.cachedExactTimestamps) return null
            val ctx = appContextRef
            val locs = ctx?.resources?.configuration?.locales
            val locale = if (locs != null && !locs.isEmpty) locs.get(0) else Locale.getDefault()
            val formatted = UxFeatureRules.formatExactTimestamp(timestampSec, nowSec, locale) ?: return null
            exactTimestampsFormattedCount.incrementAndGet()
            formatted
        } catch (t: Throwable) {
            Log.w(TAG, "formatExactTimestamp failed: ${t.javaClass.simpleName}: ${t.message}")
            null
        }
    }

    private fun loadAntiDeleteStoreLocked(ctx: Context) {
        if (antiDeleteLoaded) return
        synchronized(reflectionLock) {
            if (antiDeleteLoaded) return
            try {
                val f = File(ctx.filesDir, ANTI_DELETE_FILE)
                if (f.isFile && f.length() in 1..2_000_000L) {
                    directAntiDeleteStore.loadFromJsonString(f.readText(Charsets.UTF_8))
                }
            } catch (_: Throwable) {
            }
            antiDeleteLoaded = true
        }
    }

    private fun persistAntiDeleteStoreAsync(ctx: Context) {
        val snapshot = directAntiDeleteStore.toJsonString()
        bgExecutor.execute {
            try {
                val f = File(ctx.filesDir, ANTI_DELETE_FILE)
                f.writeText(snapshot, Charsets.UTF_8)
            } catch (_: Throwable) {
            }
        }
    }

    private fun ensureDirectStoreReflection(store: Any) {
        if (directStoreReflectionReady) return
        synchronized(reflectionLock) {
            if (directStoreReflectionReady) return
            val cl = store.javaClass.classLoader
            val threadKeyCls = loadHostClass("com.instagram.model.direct.DirectThreadKey", cl)
            val threadEntryCls = loadHostClass("X.02Il", cl)
            val msgCls = loadHostClass("X.02Qa", cl)
            val msgBaseCls = loadHostClass("X.08p7", cl)
            val sessionCls = loadHostClass("com.instagram.common.session.UserSession", cl)
            val userHelperCls = loadHostClass("X.02jb", cl)
            val selfUserCls = loadHostClass("X.02gr", cl)
            val updateEventCls = loadHostClass("X.00EL", cl)
            val eventTypeCls = loadHostClass("X.05EI", cl)
            val busCls = loadHostClass("X.04sp", cl)
            if (threadKeyCls != null) {
                dsA0fMethod = findMethodSafe(store.javaClass, "A0f", threadKeyCls)
            }
            dsA09Field = findFieldSafe(store.javaClass, "A09")
            dsA0CField = findFieldSafe(store.javaClass, "A0C")
            threadEntryA0IMethod = findMethodSafe(threadEntryCls, "A0I", String::class.java)
            msgA0FMethod = findMethodSafe(msgCls, "A0F", String::class.java)
            if (selfUserCls != null) {
                msgA2AMethod = findMethodSafe(msgCls, "A2A", selfUserCls)
            }
            msgTextField = findFieldSafe(msgBaseCls, "A18")
            if (sessionCls != null) {
                userHelperA01Method = findMethodSafe(userHelperCls, "A01", sessionCls)
            }
            if (updateEventCls != null && eventTypeCls != null && threadKeyCls != null) {
                updateEventCtor = updateEventCls.getDeclaredConstructor(
                    eventTypeCls,
                    threadKeyCls,
                    List::class.java,
                    List::class.java,
                    List::class.java,
                    Boolean::class.javaPrimitiveType
                ).apply { isAccessible = true }
                updateEventTypeReplace = findFieldSafe(eventTypeCls, "A0B")?.get(null)
            }
            busPublishMethod = findMethodSafe(busCls, "Ghh", Any::class.java)
            directStoreReflectionReady = true
        }
    }

    @JvmStatic
    fun onDirectMessageRemove(store: Any?, threadKey: Any?, messageId: String?, clientContext: String?): Boolean {
        if (!RomagramPrefs.cachedDirectAntiDelete || store == null || threadKey == null) return false
        val id = messageId ?: return false
        return try {
            ensureDirectStoreReflection(store)
            val entry = dsA0fMethod?.invoke(store, threadKey) ?: return false
            val msg = threadEntryA0IMethod?.invoke(entry, id) ?: return false
            val session = dsA0CField?.get(store)
            val selfUser = if (session != null) userHelperA01Method?.invoke(null, session) else null
            if (selfUser != null && msgA2AMethod?.invoke(msg, selfUser) == true) {
                // Allow removing our own unsent messages normally.
                return false
            }
            val oldText = try { msgTextField?.get(msg) as? String } catch (_: Throwable) { null }
            val ru = isRussianLocale(appContextRef)
            val marked = DirectFeatureRules.markDeletedText(oldText, ru)
            if (marked != oldText) {
                msgA0FMethod?.invoke(msg, marked)
            }
            directAntiDeleteStore.record(id, threadKey.toString(), oldText)
            appContextRef?.let { persistAntiDeleteStoreAsync(it) }
            val ctor = updateEventCtor
            val eventType = updateEventTypeReplace
            val bus = dsA09Field?.get(store)
            val publish = busPublishMethod
            if (ctor != null && eventType != null && bus != null && publish != null) {
                val ev = ctor.newInstance(
                    eventType,
                    threadKey,
                    null,
                    null,
                    java.util.Collections.singletonList(msg),
                    false
                )
                publish.invoke(bus, ev)
            }
            directAntiDeleteCount.incrementAndGet()
            Log.i(TAG, "Kept unsent Direct message (id=${id.take(12)})")
            true
        } catch (t: Throwable) {
            Log.w(TAG, "Anti-delete fallback: ${t.javaClass.simpleName}: ${t.message}")
            false
        }
    }

    @JvmStatic
    fun rewriteViewOnceMode(mode: String?): String? {
        if (!RomagramPrefs.cachedDirectViewOnce) return mode
        val rewritten = DirectFeatureRules.rewriteViewOnceMode(mode)
        if (rewritten != mode) {
            directViewOnceUnlockedCount.incrementAndGet()
        }
        return rewritten
    }

    private fun ensureVisualFields(visualItem: Any, controller: Any) {
        if (visualFieldsReady) return
        synchronized(reflectionLock) {
            if (visualFieldsReady) return
            val viCls = visualItem.javaClass
            visualItemPhotoField = findFieldSafe(viCls, "A04")
            visualItemMediaField = findFieldSafe(viCls, "A09")
            visualItemR5Field = findFieldSafe(viCls, "A07")
            val r5Cls = loadHostClass("X.01r5", viCls.classLoader)
            visualItemVideoUrlField = findFieldSafe(r5Cls, "A0G")
            val cCls = controller.javaClass
            visualCtrlActivityField = findFieldSafe(cCls, "A0F")
            visualCtrlRootField = findFieldSafe(cCls, "rootView")
            visualCtrlContentField = findFieldSafe(cCls, "contentView")
            visualFieldsReady = true
        }
    }

    @JvmStatic
    fun onDirectVisualMessageBound(msg: Any?, visualItem: Any?, controller: Any?) {
        if (!RomagramPrefs.cachedDirectViewOnce || visualItem == null || controller == null) return
        try {
            ensureVisualFields(visualItem, controller)
            val photoUrl = extractImageUrlString(visualItemPhotoField?.get(visualItem))
            val r5 = visualItemR5Field?.get(visualItem)
            val videoUrl = if (r5 != null) {
                (visualItemVideoUrlField?.get(r5) as? String)?.takeIf { it.startsWith("http") }
            } else {
                null
            }
            if (photoUrl.isNullOrEmpty() && videoUrl.isNullOrEmpty()) return
            visualMediaByController[controller] = photoUrl to videoUrl
            val root = (visualCtrlContentField?.get(controller) as? View)
                ?: (visualCtrlRootField?.get(controller) as? View)
                ?: return
            if (visualViewerListenerAttached.addIfAbsent(root)) {
                val controllerRef = WeakReference(controller)
                root.isLongClickable = true
                root.setOnLongClickListener { v ->
                    try {
                        val ctrl = controllerRef.get() ?: return@setOnLongClickListener false
                        val pair = visualMediaByController[ctrl] ?: return@setOnLongClickListener false
                        val act = (visualCtrlActivityField?.get(ctrl) as? Activity)
                            ?: (v.context as? Activity)
                            ?: currentActivity?.get()
                            ?: return@setOnLongClickListener false
                        val entry = MediaEntry(
                            key = "visual_${System.currentTimeMillis()}",
                            username = "direct_visual",
                            aliases = emptySet(),
                            fullName = "",
                            caption = "",
                            mediaType = if (pair.second != null) 2 else 1,
                            imageUrl = pair.first,
                            videoUrl = pair.second,
                            slides = listOf(MediaSlide(pair.first, pair.second)),
                            matchPaths = emptySet(),
                            order = 0L,
                            addedAt = System.currentTimeMillis()
                        )
                        try { v.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS) } catch (_: Throwable) {}
                        startMediaDownload(act, entry, entry.slides)
                        true
                    } catch (t: Throwable) {
                        Log.w(TAG, "Direct visual long-click failed: ${t.javaClass.simpleName}: ${t.message}")
                        false
                    }
                }
            }
            // Also index into mediaCache for the standard download button flow.
            val paths = LinkedHashSet<String>()
            if (!photoUrl.isNullOrEmpty()) paths.add(urlPathKey(photoUrl))
            if (!videoUrl.isNullOrEmpty()) paths.add(urlPathKey(videoUrl))
            mediaCache.putAll(listOf(
                MediaEntry(
                    key = "dv_${paths.firstOrNull()?.hashCode() ?: System.identityHashCode(visualItem)}",
                    username = "direct_visual",
                    aliases = emptySet(),
                    fullName = "",
                    caption = "",
                    mediaType = if (videoUrl != null) 2 else 1,
                    imageUrl = photoUrl,
                    videoUrl = videoUrl,
                    slides = listOf(MediaSlide(photoUrl, videoUrl)),
                    matchPaths = paths,
                    order = 0L,
                    addedAt = System.currentTimeMillis()
                )
            ))
        } catch (t: Throwable) {
            Log.w(TAG, "Direct visual bind failed: ${t.javaClass.simpleName}: ${t.message}")
        }
    }

    @JvmStatic
    fun onSetImageResource(iv: ImageView, resId: Int): Boolean {
        if (resId != DOWNLOAD_ICON_RES_ID) return false
        return try {
            iv.setImageBitmap(BrandAssets.downloadIcon())
            iv.scaleType = ImageView.ScaleType.FIT_CENTER
            iv.imageTintList = null
            iv.setColorFilter(null)
            true
        } catch (t: Throwable) {
            Log.w(TAG, "Brand download icon failed: ${t.javaClass.simpleName}: ${t.message}")
            false
        }
    }

    // --- Ghost, Analytics, Telemetry & Upload -----------------------------

    @JvmStatic
    fun shouldForceCarouselStartFirst(): Boolean {
        if (!RomagramPrefs.isCarouselStartEnabled()) return false
        if (!carouselStartLogged) {
            carouselStartLogged = true
            Log.i(TAG, "Carousel Start First active")
        }
        return true
    }

    @JvmStatic
    fun onGhostStoriesGate(original: Boolean): Boolean {
        if (RomagramPrefs.isGhostStoriesEnabled()) {
            ghostBlockedCount.incrementAndGet()
            if (!storiesGateLogged) {
                storiesGateLogged = true
                Log.i(TAG, "Forced stories seen-state gate (media/seen skipped)")
            }
            return true
        }
        return original
    }

    @JvmStatic
    fun shouldBlockGhostTyping(isTyping: Boolean): Boolean {
        if (!isTyping || !RomagramPrefs.isGhostTypingEnabled()) return false
        ghostBlockedCount.incrementAndGet()
        Log.i(TAG, "Suppressed typing indicator (indicate_activity)")
        return true
    }

    @JvmStatic
    fun shouldBlockGhostDirect(): Boolean {
        if (!RomagramPrefs.isGhostDirectEnabled()) return false
        ghostBlockedCount.incrementAndGet()
        Log.i(TAG, "Suppressed direct mark_thread_seen")
        return true
    }

    @JvmStatic
    fun shouldBlockDirectMutationType(type: String?): Boolean {
        if (!GhostModeRules.shouldBlockDirectMutationType(
                type = type,
                ghostDirect = RomagramPrefs.cachedGhostDirect,
                ghostScreenshot = RomagramPrefs.cachedGhostScreenshot,
                directViewOnce = RomagramPrefs.cachedDirectViewOnce
            )
        ) {
            return false
        }
        ghostBlockedCount.incrementAndGet()
        Log.i(TAG, "Blocked direct mutation [$type]")
        return true
    }

    @JvmStatic
    fun onGhostLiveSeenBlocked() {
        ghostBlockedCount.incrementAndGet()
        if (!ghostLiveSeenLogged) {
            ghostLiveSeenLogged = true
            Log.i(TAG, "Blocked live preview seen state (xig_ig_live_write_seen_state)")
        }
    }

    @JvmStatic
    fun onGhostOnlineBlocked() {
        ghostBlockedCount.incrementAndGet()
        if (!ghostOnlineLogged) {
            ghostOnlineLogged = true
            Log.i(TAG, "Blocked online presence stream (IgDgwPresenceClient)")
        }
    }

    @JvmStatic
    fun filterRequestPath(fmt: String?): String? {
        val reason = GhostModeRules.shouldBlockRequestPath(
            path = fmt,
            ghostLive = RomagramPrefs.cachedGhostLive,
            ghostStories = RomagramPrefs.cachedGhostStories,
            ghostDirect = RomagramPrefs.cachedGhostDirect,
            ghostTyping = RomagramPrefs.cachedGhostTyping,
            ghostScreenshot = RomagramPrefs.cachedGhostScreenshot
        ) ?: return fmt
        ghostBlockedCount.incrementAndGet()
        Log.i(TAG, "Neutralized ghost request [$reason]")
        return ""
    }

    @JvmStatic
    fun overrideAnalyticsUrl(pigeon: Boolean, kind: String): String? {
        if (!RomagramPrefs.isDisableAnalyticsEnabled()) return null
        if (!pigeon) {
            // Keep the real logging_client_events URL so essential QP/NDX/NUX/consent
            // batches can flush. Non-essential events and batches are dropped before upload.
            return null
        }
        logTelemetryBlocked(kind, "pigeon_nest")
        if (!analyticsBlockLogged) {
            analyticsBlockLogged = true
            Log.i(TAG, "Analytics endpoints redirected to local sink")
        }
        return ANALYTICS_SINK_PIGEON
    }

    @JvmStatic
    fun shouldAllowAnalyticsEventName(name: String?): Boolean {
        if (!RomagramPrefs.cachedDisableAnalytics) return true
        if (AnalyticsEventFilter.isEssentialStateEvent(name)) return true
        analyticsEventsDroppedCount.incrementAndGet()
        return false
    }

    @JvmStatic
    fun onAnalyticsEventNameQueued(name: String?): Boolean {
        if (!RomagramPrefs.cachedDisableAnalytics) return true
        if (!AnalyticsEventFilter.isEssentialStateEvent(name)) {
            analyticsEventsDroppedCount.incrementAndGet()
            return false
        }
        essentialAnalyticsUntilMs = SystemClock.elapsedRealtime() + 45_000L
        analyticsEssentialAllowedCount.incrementAndGet()
        if (name != null) {
            synchronized(essentialEventLogged) {
                if (essentialEventLogged.size < 40 && essentialEventLogged.add(name)) {
                    Log.i(TAG, "Allowed essential state event: $name")
                }
            }
        }
        return true
    }

    @JvmStatic
    fun shouldShortCircuitFalcoUpload(): Boolean {
        if (!RomagramPrefs.cachedDisableAnalytics) return false
        if (SystemClock.elapsedRealtime() < essentialAnalyticsUntilMs) return false
        falcoNativeDroppedCount.incrementAndGet()
        if (!falcoNativeLogged) {
            falcoNativeLogged = true
            Log.i(TAG, "Falco native upload short-circuited")
        }
        return true
    }

    @JvmStatic
    fun enterEssentialAnalyticsUpload(): Boolean {
        val prev = allowEssentialLogging.get() == true
        if (RomagramPrefs.cachedDisableAnalytics &&
            SystemClock.elapsedRealtime() < essentialAnalyticsUntilMs
        ) {
            allowEssentialLogging.set(true)
        }
        return prev
    }

    @JvmStatic
    fun exitEssentialAnalyticsUpload(prev: Boolean) {
        if (prev) {
            allowEssentialLogging.set(true)
        } else {
            allowEssentialLogging.set(null)
        }
    }

    @JvmStatic
    fun onSigningInfoResolved(pkgName: String?, origResult: Any?): Any? {
        if (pkgName == null || origResult == null) return origResult
        return try {
            if (pkgName != TARGET_PKG &&
                pkgName != "com.romagram.clone" &&
                (appContextRef == null || pkgName != appContextRef?.packageName)
            ) {
                return origResult
            }
            var spoofed = cachedSpoofedSigningInfo
            if (spoofed == null || spoofed.javaClass !== origResult.javaClass) {
                synchronized(reflectionLock) {
                    spoofed = cachedSpoofedSigningInfo
                    if (spoofed == null || spoofed!!.javaClass !== origResult.javaClass) {
                        val der = android.util.Base64.decode(ORIGINAL_IG_CERT_B64, android.util.Base64.DEFAULT)
                        val sig = android.content.pm.Signature(der)
                        val ctor = origResult.javaClass.getDeclaredConstructor(
                            List::class.java,
                            Boolean::class.javaPrimitiveType,
                            Boolean::class.javaPrimitiveType
                        ).apply { isAccessible = true }
                        spoofed = ctor.newInstance(java.util.Collections.singletonList(sig), false, false)
                        cachedSpoofedSigningInfo = spoofed
                    }
                }
            }
            if (!spoofedSigningLogged) {
                spoofedSigningLogged = true
                Log.i(TAG, "Spoofed own APK signing info for $pkgName")
            }
            spoofed ?: origResult
        } catch (t: Throwable) {
            Log.w(TAG, "Signing info spoof fallback: ${t.javaClass.simpleName}: ${t.message}")
            origResult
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

    private fun ensureFlFields(fl: Any) {
        if (flFieldsReady) return
        synchronized(reflectionLock) {
            if (flFieldsReady) return
            val cls = fl.javaClass
            flA07 = findFieldSafe(cls, "A07")
            flA08 = findFieldSafe(cls, "A08")
            flA09 = findFieldSafe(cls, "A09")
            flFieldsReady = true
        }
    }

    @JvmStatic
    fun onTigonRequestInit(fl: Any) {
        val ghostAny = RomagramPrefs.cachedGhostLive ||
            RomagramPrefs.cachedGhostStories ||
            RomagramPrefs.cachedGhostDirect ||
            RomagramPrefs.cachedGhostTyping ||
            RomagramPrefs.cachedGhostScreenshot
        val blockAnalytics = RomagramPrefs.isDisableAnalyticsEnabled()
        if (!ghostAny && !blockAnalytics) return
        ensureFlFields(fl)
        val uri = try {
            flA09?.get(fl) as? URI
        } catch (_: Throwable) {
            null
        } ?: return
        val host = uri.host
        if (host == "127.0.0.1") return
        val rawPath = uri.rawPath
        if (ghostAny) {
            val ghostReason = GhostModeRules.shouldBlockRequestPath(
                path = rawPath,
                ghostLive = RomagramPrefs.cachedGhostLive,
                ghostStories = RomagramPrefs.cachedGhostStories,
                ghostDirect = RomagramPrefs.cachedGhostDirect,
                ghostTyping = RomagramPrefs.cachedGhostTyping,
                ghostScreenshot = RomagramPrefs.cachedGhostScreenshot
            )
            if (ghostReason != null) {
                try {
                    flA08?.set(fl, ANALYTICS_SINK_URI)
                    flA09?.set(fl, ANALYTICS_SINK_URI)
                    flA07?.set(fl, ANALYTICS_SINK_URI.toString())
                    ghostBlockedCount.incrementAndGet()
                    Log.i(TAG, "Tigon ghost blocked [$ghostReason]: $rawPath")
                    return
                } catch (t: Throwable) {
                    Log.w(TAG, "Ghost URL rewrite failed: ${t.javaClass.simpleName}: ${t.message}")
                }
            }
        }
        if (!blockAnalytics) return
        if (!TelemetryUrlFilter.isTelemetryUri(host, rawPath)) return
        if (allowEssentialLogging.get() == true &&
            SystemClock.elapsedRealtime() < essentialAnalyticsUntilMs &&
            (rawPath == "/logging_client_events" || rawPath == "/api/v1/logging_client_events")
        ) {
            logTelemetryBlocked("essential-analytics", rawPath)
            return
        }
        try {
            flA08?.set(fl, ANALYTICS_SINK_URI)
            flA09?.set(fl, ANALYTICS_SINK_URI)
            flA07?.set(fl, ANALYTICS_SINK_URI.toString())
            logTelemetryBlocked("tigon", uri.toString())
        } catch (t: Throwable) {
            Log.w(TAG, "Telemetry URL rewrite failed: ${t.javaClass.simpleName}: ${t.message}")
        }
    }

    @JvmStatic
    fun onMqttConfigInit(cfg: Any) {
        if (!RomagramPrefs.isDisableAnalyticsEnabled()) return
        if (!mqttChecked) {
            synchronized(reflectionLock) {
                if (!mqttChecked) {
                    mqttA0S = findFieldSafe(cfg.javaClass, "A0S")
                    mqttChecked = true
                }
            }
        }
        val url = try {
            mqttA0S?.get(cfg) as? String
        } catch (_: Throwable) {
            null
        } ?: return
        if (url.contains("logging_client_events") || TelemetryUrlFilter.isTelemetryUrl(url)) {
            try {
                mqttA0S?.set(cfg, ANALYTICS_SINK_EVENTS)
                logTelemetryBlocked("mqtt-config", url)
            } catch (t: Throwable) {
                Log.w(TAG, "MQTT analytics rewrite failed: ${t.javaClass.simpleName}: ${t.message}")
            }
        }
    }

    @JvmStatic
    fun shouldBlockEarlyPing(label: String): Boolean {
        if (!RomagramPrefs.isDisableAnalyticsEnabled()) return false
        logTelemetryBlocked("early-ping", label)
        return true
    }

    @JvmStatic
    fun onAnalytics2Upload(callback: Any?): Boolean {
        if (!RomagramPrefs.cachedDisableAnalytics || callback == null) return false
        if (SystemClock.elapsedRealtime() < essentialAnalyticsUntilMs) return false
        if (!cUhChecked) {
            synchronized(reflectionLock) {
                if (!cUhChecked) {
                    val cls = callback.javaClass
                    cUhA00 = findFieldSafe(cls, "A00")
                    cUhA01 = findFieldSafe(cls, "A01")
                    cUhChecked = true
                }
            }
        }
        val batchField = cUhA00 ?: return false
        val listenerField = cUhA01 ?: return false
        val batch = try { batchField.get(callback) } catch (_: Throwable) { null } ?: return false
        val listener = try { listenerField.get(callback) } catch (_: Throwable) { null } ?: return false
        return try {
            val eme = batchEmeMethod ?: findMethodSafe(batch.javaClass, "Eme")?.also { batchEmeMethod = it }
                ?: return false
            val e5a = batchE5AMethod ?: findMethodSafe(batch.javaClass, "E5A")?.also { batchE5AMethod = it }
                ?: return false
            val unlock = batchUnlockMethod ?: findMethodSafe(batch.javaClass, "unlock")?.also { batchUnlockMethod = it }
                ?: return false
            val onSuccess = listenerOnSuccessMethod
                ?: findMethodSafe(listener.javaClass, "onSuccess")?.also { listenerOnSuccessMethod = it }
                ?: return false
            try {
                eme.invoke(batch)
                onSuccess.invoke(listener)
            } finally {
                if (e5a.invoke(batch) == true) {
                    unlock.invoke(batch)
                }
            }
            analytics2DroppedCount.incrementAndGet()
            if (!analytics2Logged) {
                analytics2Logged = true
                Log.i(TAG, "Analytics2 batch dropped before upload")
            }
            true
        } catch (t: Throwable) {
            if (!analytics2WarnLogged) {
                analytics2WarnLogged = true
                Log.w(TAG, "Analytics2 drop fallback: ${t.javaClass.simpleName}: ${t.message}")
            }
            false
        }
    }

    @Suppress("DEPRECATION")
    @JvmStatic
    fun mapTrimMemoryLevel(level: Int): Int {
        if (RomagramPrefs.cachedBackgroundSaver && level == ComponentCallbacks2.TRIM_MEMORY_UI_HIDDEN) {
            bgTrimEscalatedCount.incrementAndGet()
            if (!bgTrimEscalatedLogged) {
                bgTrimEscalatedLogged = true
                Log.i(TAG, "Background memory trim escalated (UI_HIDDEN -> MODERATE)")
            }
            return ComponentCallbacks2.TRIM_MEMORY_MODERATE
        }
        return level
    }

    @JvmStatic
    fun shouldBlockComponentEnable(className: String?): Boolean {
        if (BackgroundSaver.shouldBlockComponentEnable(className)) {
            componentReenableBlockedCount.incrementAndGet()
            return true
        }
        return false
    }

    @JvmStatic
    fun shouldBlockJobSchedule(serviceClass: Class<*>?): Boolean {
        return try {
            if (!RomagramPrefs.cachedBackgroundSaver || serviceClass == null) return false
            if (BackgroundSaver.shouldBlockJobSchedule(serviceClass.name, backgroundSaver = true)) {
                jobsBlockedCount.incrementAndGet()
                true
            } else {
                false
            }
        } catch (t: Throwable) {
            Log.w(TAG, "shouldBlockJobSchedule failed: ${t.javaClass.simpleName}: ${t.message}")
            false
        }
    }

    // --- Hide Meta AI & confirmation prompts -----------------------------

    private fun isRussianLocale(ctx: Context?): Boolean {
        val locales = ctx?.resources?.configuration?.locales
        val lang = if (locales != null && !locales.isEmpty) locales.get(0).language else Locale.getDefault().language
        return lang.equals("ru", ignoreCase = true)
    }

    private fun localizedSearchHint(ctx: Context?): String =
        if (isRussianLocale(ctx)) "Поиск" else "Search"

    private fun isMetaAiText(text: String?): Boolean {
        if (text.isNullOrEmpty()) return false
        return text.contains("meta ai", ignoreCase = true) ||
            text.contains("ask meta", ignoreCase = true) ||
            text.contains("спроси meta", ignoreCase = true)
    }

    private fun isMetaAiResName(name: String?): Boolean {
        if (name.isNullOrEmpty()) return false
        val lower = name.lowercase(Locale.US)
        return lower.contains("meta_ai") ||
            lower.contains("gen_ai") ||
            lower.contains("genai") ||
            lower.contains("ai_agent")
    }

    private fun ensureSearchFields(controller: Any) {
        if (searchFieldsReady) return
        synchronized(reflectionLock) {
            if (searchFieldsReady) return
            val vhField = findFieldSafe(controller.javaClass, "viewHolder")
            searchCtrlVhField = vhField
            val vh = try { vhField?.get(controller) } catch (_: Throwable) { null }
            if (vh != null) {
                searchVhBtnField = findFieldSafe(vh.javaClass, "A0E")
                searchVhShareField = findFieldSafe(vh.javaClass, "A0F")
                searchVhEditField = findFieldSafe(vh.javaClass, "A0I")
                searchFieldsReady = true
            }
        }
    }

    @JvmStatic
    fun onSearchControllerInit(controller: Any?) {
        if (controller == null || !RomagramPrefs.cachedHideMetaAi) return
        try {
            ensureSearchFields(controller)
            val vh = searchCtrlVhField?.get(controller) ?: return
            var hidden = 0
            for (field in arrayOf(searchVhBtnField, searchVhShareField)) {
                val btn = field?.get(vh) as? View ?: continue
                btn.visibility = View.GONE
                btn.setOnClickListener(null)
                if (btn is ImageView) btn.setImageDrawable(null)
                hidden++
            }
            val edit = searchVhEditField?.get(vh) as? TextView
            if (edit != null && isMetaAiText(edit.hint?.toString())) {
                edit.hint = localizedSearchHint(edit.context)
                hidden++
            }
            if (hidden > 0) {
                metaAiHiddenCount.addAndGet(hidden)
            }
        } catch (t: Throwable) {
            Log.w(TAG, "Hide Meta AI SearchController failed: ${t.javaClass.simpleName}: ${t.message}")
        }
    }

    @JvmStatic
    fun filterSearchHint(box: View, hint: String?): String? {
        return try {
            if (!RomagramPrefs.cachedHideMetaAi || hint == null) return hint
            if (!isMetaAiText(hint)) return hint
            metaAiHiddenCount.incrementAndGet()
            localizedSearchHint(box.context)
        } catch (t: Throwable) {
            Log.w(TAG, "filterSearchHint failed: ${t.javaClass.simpleName}: ${t.message}")
            hint
        }
    }

    @JvmStatic
    fun filterSearchHints(box: View, hints: List<*>?): List<*>? {
        return try {
            if (!RomagramPrefs.cachedHideMetaAi || hints == null || hints.isEmpty()) return hints
            var changed = false
            val filtered = ArrayList<Any?>(hints.size)
            for (item in hints) {
                if (isMetaAiText(item?.toString())) {
                    changed = true
                } else {
                    filtered.add(item)
                }
            }
            if (!changed) return hints
            metaAiHiddenCount.incrementAndGet()
            if (filtered.isEmpty()) listOf(localizedSearchHint(box.context)) else filtered
        } catch (t: Throwable) {
            Log.w(TAG, "filterSearchHints failed: ${t.javaClass.simpleName}: ${t.message}")
            hints
        }
    }

    @JvmStatic
    fun onDirectSearchModelInit(model: Any?) {
        if (model == null || !RomagramPrefs.cachedHideMetaAi) return
        try {
            if (!directSearchFieldsReady) {
                synchronized(reflectionLock) {
                    if (!directSearchFieldsReady) {
                        val cls = model.javaClass
                        dsModelA01 = findFieldSafe(cls, "A01")
                        dsModelA06 = findFieldSafe(cls, "A06")
                        dsModelA07 = findFieldSafe(cls, "A07")
                        dsModelA09 = findFieldSafe(cls, "A09")
                        dsModelA0A = findFieldSafe(cls, "A0A")
                        directSearchFieldsReady = true
                    }
                }
            }
            var changed = false
            val f1 = dsModelA01
            if (f1 != null && f1.getInt(model) != SEARCH_STRING_RES_ID) {
                f1.setInt(model, SEARCH_STRING_RES_ID)
                changed = true
            }
            val f7 = dsModelA07
            val f9 = dsModelA09
            val f10 = dsModelA0A
            if ((f7?.getBoolean(model) == true) ||
                (f9?.getBoolean(model) == true) ||
                (f10?.getBoolean(model) == true)
            ) {
                f7?.setBoolean(model, false)
                f9?.setBoolean(model, false)
                f10?.setBoolean(model, false)
                changed = true
            }
            val f6 = dsModelA06
            if (f6 != null && (f6.get(model) as? List<*>)?.isNotEmpty() == true) {
                f6.set(model, java.util.Collections.emptyList<Any>())
                changed = true
            }
            if (changed) metaAiHiddenCount.incrementAndGet()
        } catch (t: Throwable) {
            Log.w(TAG, "Direct search model Meta AI hide failed: ${t.javaClass.simpleName}: ${t.message}")
        }
    }

    @JvmStatic
    fun onDirectSearchAltModel(model: Any?) {
        if (model == null || !RomagramPrefs.cachedHideMetaAi) return
        try {
            val f1 = dsAltA01 ?: findFieldSafe(model.javaClass, "A01")?.also { dsAltA01 = it } ?: return
            if (f1.getInt(model) != SEARCH_STRING_RES_ID) {
                f1.setInt(model, SEARCH_STRING_RES_ID)
                metaAiHiddenCount.incrementAndGet()
            }
        } catch (t: Throwable) {
            Log.w(TAG, "Direct search alt model Meta AI hide failed: ${t.javaClass.simpleName}: ${t.message}")
        }
    }

    @JvmStatic
    fun shouldHideSearchCustomAction(box: View, iconResId: Int, descResId: Int): Boolean {
        if (!RomagramPrefs.cachedHideMetaAi) return false
        return try {
            val res = box.resources
            val iconName = cachedResEntryName(res, iconResId)
            val descName = cachedResEntryName(res, descResId)
            if (isMetaAiResName(iconName) || isMetaAiResName(descName)) {
                metaAiHiddenCount.incrementAndGet()
                true
            } else {
                false
            }
        } catch (_: Throwable) {
            false
        }
    }

    private fun resolveActivityFromFragmentField(caller: Any, field: Field?): Activity? {
        val frag = try { field?.get(caller) } catch (_: Throwable) { null }
        val act = if (frag != null) {
            try {
                val m = findMethodSafe(frag.javaClass, "getActivity")
                m?.invoke(frag) as? Activity
            } catch (_: Throwable) {
                null
            }
        } else {
            null
        } ?: currentActivity?.get()
        if (act == null || act.isFinishing || act.isDestroyed) return null
        return act
    }

    private fun showConfirmDialog(
        activity: Activity,
        title: String,
        positiveLabel: String,
        negativeLabel: String,
        onConfirm: () -> Unit
    ): Boolean {
        if (!confirmDialogShowing.compareAndSet(false, true)) return true
        return try {
            confirmPromptCount.incrementAndGet()
            val dialog = AlertDialog.Builder(activity)
                .setTitle(title)
                .setPositiveButton(positiveLabel) { _, _ ->
                    try {
                        onConfirm()
                    } catch (t: Throwable) {
                        Log.w(TAG, "Confirmed action failed: ${t.javaClass.simpleName}: ${t.message}")
                    }
                }
                .setNegativeButton(negativeLabel, null)
                .create()
            dialog.setOnDismissListener { confirmDialogShowing.set(false) }
            dialog.show()
            true
        } catch (t: Throwable) {
            confirmDialogShowing.set(false)
            Log.w(TAG, "Confirm dialog failed: ${t.javaClass.simpleName}: ${t.message}")
            false
        }
    }

    @JvmStatic
    fun onDirectCallStart(caller: Any, arg1: Any?, arg2: Any?, arg3: Any?, isVideo: Boolean): Boolean {
        return try {
            if (!RomagramPrefs.cachedConfirmDirectCall) return false
            val fragField = directCallFragField ?: findFieldSafe(caller.javaClass, "A03")?.also { directCallFragField = it }
            val activity = resolveActivityFromFragmentField(caller, fragField) ?: return false
            val orig = directCallOrigMethod ?: caller.javaClass.declaredMethods.firstOrNull {
                it.name == "A02\$romagram" && it.parameterTypes.size == 4
            }?.apply { isAccessible = true }?.also { directCallOrigMethod = it } ?: return false
            val ru = isRussianLocale(activity)
            val title = if (isVideo) {
                if (ru) "Начать видеозвонок?" else "Start video call?"
            } else {
                if (ru) "Начать аудиозвонок?" else "Start audio call?"
            }
            val pos = if (ru) "Позвонить" else "Call"
            val neg = if (ru) "Отмена" else "Cancel"
            showConfirmDialog(activity, title, pos, neg) {
                orig.invoke(caller, arg1, arg2, arg3, isVideo)
            }
        } catch (t: Throwable) {
            Log.w(TAG, "onDirectCallStart failed: ${t.javaClass.simpleName}: ${t.message}")
            false
        }
    }

    private fun isMediaAlreadyLiked(userSession: Any?, media: Any?): Boolean {
        if (userSession == null || media == null) return false
        return try {
            if (!likeCheckReady) {
                synchronized(reflectionLock) {
                    if (!likeCheckReady) {
                        val cl = userSession.javaClass.classLoader
                        val storeCls = loadHostClass("X.01gR", cl)
                        val sessionCls = loadHostClass("com.instagram.common.session.UserSession", cl)
                        val keyCls = loadHostClass("X.06wJ", cl)
                        val helperCls = loadHostClass("X.0JbI", cl)
                        val mediaCls = loadHostClass("X.06ym", cl)
                        if (storeCls != null && sessionCls != null && keyCls != null) {
                            likeStoreGetMethod = findMethodSafe(storeCls, "A01", sessionCls)
                            likeStoreIsLikedMethod = findMethodSafe(storeCls, "A0X", keyCls)
                        }
                        if (helperCls != null && mediaCls != null) {
                            likeMediaKeyMethod = findMethodSafe(helperCls, "A00", mediaCls)
                        }
                        likeCheckReady = true
                    }
                }
            }
            val getStore = likeStoreGetMethod ?: return false
            val isLiked = likeStoreIsLikedMethod ?: return false
            val mediaKeyFn = likeMediaKeyMethod ?: return false
            val store = getStore.invoke(null, userSession) ?: return false
            val mediaKey = mediaKeyFn.invoke(null, media) ?: return false
            isLiked.invoke(store, mediaKey) == true
        } catch (_: Throwable) {
            false
        }
    }

    @JvmStatic
    fun onFeedDoubleTapLike(
        caller: Any,
        view: View?,
        media: Any?,
        c0LOd: Any?,
        state: Any?,
        pos: Int
    ): Boolean {
        return try {
            if (!RomagramPrefs.cachedConfirmLike) return false
            val sessionField = feedDoubleTapSessionField
                ?: findFieldSafe(caller.javaClass, "A02")?.also { feedDoubleTapSessionField = it }
            val userSession = try { sessionField?.get(caller) } catch (_: Throwable) { null }
            if (isMediaAlreadyLiked(userSession, media)) return false
            val fragField = feedDoubleTapFragField
                ?: findFieldSafe(caller.javaClass, "A00")?.also { feedDoubleTapFragField = it }
            val activity = resolveActivityFromFragmentField(caller, fragField) ?: return false
            val orig = feedDoubleTapOrigMethod ?: caller.javaClass.declaredMethods.firstOrNull {
                it.name == "A08\$romagram" && it.parameterTypes.size == 5
            }?.apply { isAccessible = true }?.also { feedDoubleTapOrigMethod = it } ?: return false
            val ru = isRussianLocale(activity)
            showConfirmDialog(
                activity,
                if (ru) "Поставить лайк?" else "Like this post?",
                if (ru) "Лайк" else "Like",
                if (ru) "Отмена" else "Cancel"
            ) {
                orig.invoke(caller, view, media, c0LOd, state, pos)
            }
        } catch (t: Throwable) {
            Log.w(TAG, "onFeedDoubleTapLike failed: ${t.javaClass.simpleName}: ${t.message}")
            false
        }
    }

    @JvmStatic
    fun onFeedUfiLike(
        caller: Any,
        media: Any?,
        state: Any?,
        str: String?,
        fn: Any?,
        pos: Int
    ): Boolean {
        return try {
            if (!RomagramPrefs.cachedConfirmLike) return false
            val sessionField = feedUfiSessionField
                ?: findFieldSafe(caller.javaClass, "A01")?.also { feedUfiSessionField = it }
            val userSession = try { sessionField?.get(caller) } catch (_: Throwable) { null }
            if (isMediaAlreadyLiked(userSession, media)) return false
            val fragField = feedUfiFragField
                ?: findFieldSafe(caller.javaClass, "A00")?.also { feedUfiFragField = it }
            val activity = resolveActivityFromFragmentField(caller, fragField) ?: return false
            val orig = feedUfiOrigMethod ?: caller.javaClass.declaredMethods.firstOrNull {
                it.name == "Ffz\$romagram" && it.parameterTypes.size == 5
            }?.apply { isAccessible = true }?.also { feedUfiOrigMethod = it } ?: return false
            val ru = isRussianLocale(activity)
            showConfirmDialog(
                activity,
                if (ru) "Поставить лайк?" else "Like this post?",
                if (ru) "Лайк" else "Like",
                if (ru) "Отмена" else "Cancel"
            ) {
                orig.invoke(caller, media, state, str, fn, pos)
            }
        } catch (t: Throwable) {
            Log.w(TAG, "onFeedUfiLike failed: ${t.javaClass.simpleName}: ${t.message}")
            false
        }
    }

    @JvmStatic
    fun shouldForceHqUpload(): Boolean = RomagramPrefs.isHighQualityUploadEnabled()

    @JvmStatic
    fun onUploadBitrateComputed(fde: Any?) {
        if (fde == null || !RomagramPrefs.isHighQualityUploadEnabled()) return
        try {
            val f2 = fdeA02 ?: findFieldSafe(fde.javaClass, "A02")?.also { fdeA02 = it } ?: return
            val params = f2.get(fde) ?: return
            if (!bitrateChecked) {
                synchronized(reflectionLock) {
                    if (!bitrateChecked) {
                        bitrateA01 = findFieldSafe(params.javaClass, "A01")
                        bitrateA04 = findFieldSafe(params.javaClass, "A04")
                        bitrateChecked = true
                    }
                }
            }
            val target = 12_000_000
            val f1 = bitrateA01 ?: return
            val f4 = bitrateA04 ?: return
            val oldBase = f1.getInt(params)
            val oldMain = f4.getInt(params)
            val newBase = maxOf(oldBase, target)
            val newMain = maxOf(oldMain, target)
            f1.setInt(params, newBase)
            f4.setInt(params, newMain)
            if (!uploadQualityLogged) {
                uploadQualityLogged = true
                Log.i(TAG, "High Quality Upload: video bitrate $oldBase/$oldMain -> $newBase/$newMain bps")
            }
        } catch (t: Throwable) {
            Log.w(TAG, "Upload bitrate boost failed: ${t.javaClass.simpleName}: ${t.message}")
        }
    }

    // --- Tigon response pipeline ------------------------------------------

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
        @Volatile var accounted = 0L
        @Volatile var passthrough = false
        @Volatile var lastActivityAt: Long = createdAt
    }

    @JvmStatic
    fun onTigonError(owner: Any) {
        passthroughRing.remove(owner)
        synchronized(responseLock) {
            val removed = responseBuffers.remove(owner)
            if (removed != null) {
                responseBufferBytes = (responseBufferBytes - removed.accounted).coerceAtLeast(0L)
            }
            responsePassthroughOwners.remove(owner)
        }
    }

    @JvmStatic
    fun onTigonChunk(owner: Any, fl: Any?, uri: URI?, bb: ByteBuffer?): Boolean {
        var reservedBytes = 0L
        return try {
            if (adDispatchOwner.get() === owner) return false
            if (passthroughRing.contains(owner)) return false
            val now = SystemClock.elapsedRealtime()
            var state: ResponseBuffer?
            synchronized(responseLock) {
                if (now - lastStaleCleanupAt >= 5_000L) {
                    cleanupStaleResponseBuffersLocked(now)
                    lastStaleCleanupAt = now
                }
                if (responsePassthroughOwners.containsKey(owner)) {
                    passthroughRing.add(owner)
                    return false
                }
                state = responseBuffers[owner]
            }

            if (bb == null || fl == null) return false
            val remaining = bb.remaining()
            if (remaining <= 0) return false

            if (state == null) {
                val info = EndpointClassifier.classifyPath(uri?.rawPath)
                if (!info.isInteresting) {
                    markPassthrough(owner, now)
                    passthroughSkippedCount.incrementAndGet()
                    return false
                }
                val stripAds = info.adKind != null && RomagramPrefs.isRemoveAdsEnabled()
                val cleanFeed = info.adKind == "timeline" && RomagramPrefs.isCleanFeedEnabled()
                val quality = RomagramPrefs.feedQuality()
                val rewriteRequested = stripAds || cleanFeed || (info.indexable && quality != FeedQuality.AUTO)
                if (!rewriteRequested && !info.indexable) {
                    markPassthrough(owner, now)
                    passthroughSkippedCount.incrementAndGet()
                    return false
                }
                if (!rewriteRequested && info.indexable && !claimedIndexRequests.addIfAbsent(fl)) {
                    markPassthrough(owner, now)
                    passthroughSkippedCount.incrementAndGet()
                    return false
                }
                // Resolve dispatch method outside responseLock before suppressing the first chunk.
                val effectiveSuppress = rewriteRequested && ensureDispatchMethod(owner, fl) != null
                if (!effectiveSuppress && !info.indexable) {
                    markPassthrough(owner, now)
                    passthroughSkippedCount.incrementAndGet()
                    return false
                }
                synchronized(responseLock) {
                    if (responsePassthroughOwners.containsKey(owner)) return false
                    state = responseBuffers[owner]
                    if (state == null) {
                        if (responseBuffers.size >= MAX_RESPONSE_BUFFERS ||
                            responseBufferBytes + remaining > MAX_RESPONSE_TOTAL_BYTES
                        ) {
                            markPassthroughLocked(owner, now)
                            return false
                        }
                        state = ResponseBuffer(
                            suppress = effectiveSuppress,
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

            val buf = state ?: return false
            if (buf.passthrough) return false
            val overTotal = synchronized(responseLock) {
                if (buf.passthrough) return false
                val overBody = buf.accounted + remaining > MAX_BUFFERED_BODY
                if (overBody || responseBufferBytes + remaining > MAX_RESPONSE_TOTAL_BYTES) {
                    true
                } else {
                    responseBufferBytes += remaining
                    reservedBytes = remaining.toLong()
                    false
                }
            }
            if (overTotal) {
                flushResponseBuffer(owner, fl, buf)
                Log.w(TAG, "Response buffer cap reached; flushing and passing through")
                return false
            }
            buf.out.writeFrom(bb, buf.adler)
            buf.accounted += remaining
            reservedBytes = 0L
            buf.lastActivityAt = now
            buf.suppress
        } catch (t: Throwable) {
            Log.w(TAG, "onTigonChunk failed: ${t.javaClass.simpleName}: ${t.message}")
            val pendingBytes: ByteArray?
            synchronized(responseLock) {
                if (reservedBytes > 0L) {
                    responseBufferBytes = (responseBufferBytes - reservedBytes).coerceAtLeast(0L)
                    reservedBytes = 0L
                }
                val removed = responseBuffers.remove(owner)
                if (removed != null) {
                    responseBufferBytes = (responseBufferBytes - removed.accounted).coerceAtLeast(0L)
                    removed.accounted = 0L
                    pendingBytes = if (removed.suppress && !removed.passthrough && removed.out.size() > 0) {
                        removed.out.toByteArray()
                    } else {
                        null
                    }
                    removed.passthrough = true
                    removed.out.reset()
                } else {
                    pendingBytes = null
                }
                markPassthroughLocked(owner, SystemClock.elapsedRealtime())
            }
            if (pendingBytes != null && pendingBytes.isNotEmpty()) {
                dispatchResponseBuffer(owner, fl, pendingBytes, pendingBytes.size)
            }
            false
        }
    }

    @JvmStatic
    fun onTigonComplete(owner: Any, fl: Any?, uri: URI?) {
        if (adDispatchOwner.get() === owner) return
        passthroughRing.remove(owner)
        val state: ResponseBuffer
        synchronized(responseLock) {
            responsePassthroughOwners.remove(owner)
            state = responseBuffers.remove(owner) ?: return
            responseBufferBytes = (responseBufferBytes - state.accounted).coerceAtLeast(0L)
            if (state.passthrough) return
        }
        val originalLen = state.out.size()
        if (originalLen <= 0) return
        val originalBuf = state.out.internalBuffer()
        val url = uri?.toString() ?: ""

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
        // Zero-parse fast path: if raw ASCII markers prove neither ad filtering,
        // clean-feed filtering nor feed-quality rewriting can modify this body,
        // dispatch immediately and push media indexing off the network thread.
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
                indexRawBytesAsync(url, originalBuf, originalLen, fl)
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
        if (result.surgicalSpliced) surgicalSpliceCount.incrementAndGet()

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
            cleanFeedRemovedCount.addAndGet(result.removedCleanFeed)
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

    private fun markPassthrough(owner: Any, now: Long) {
        synchronized(responseLock) { markPassthroughLocked(owner, now) }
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
            // Evict only index-only buffers; never drop suppressed response bytes mid-stream.
            if (!entry.value.suppress && now - entry.value.lastActivityAt > STALE_RESPONSE_BUFFER_MS) {
                responseBufferBytes = (responseBufferBytes - entry.value.accounted).coerceAtLeast(0L)
                responsePassthroughOwners[entry.key] = now
                it.remove()
            }
        }
        val pit = responsePassthroughOwners.entries.iterator()
        while (pit.hasNext()) {
            if (now - pit.next().value > STALE_RESPONSE_BUFFER_MS) pit.remove()
        }
    }

    private fun flushResponseBuffer(owner: Any, fl: Any?, buf: ResponseBuffer) {
        val data: ByteArray
        synchronized(responseLock) {
            buf.passthrough = true
            if (buf.accounted > 0) {
                responseBufferBytes = (responseBufferBytes - buf.accounted).coerceAtLeast(0L)
                buf.accounted = 0
            }
            data = buf.out.toByteArray()
            buf.out.reset()
        }
        if (data.isNotEmpty()) dispatchResponseBuffer(owner, fl, data, data.size)
    }

    private fun ensureDispatchMethod(owner: Any, fl: Any?): Method? {
        if (olDispatchChecked) return olDispatchMethod
        synchronized(reflectionLock) {
            if (olDispatchChecked) return olDispatchMethod
            val flCls = fl?.javaClass ?: loadHostClass("X.04fl", owner.javaClass.classLoader) ?: return null
            // Prefer the un-wrapped original method A09$romagram created by :patcher.
            olDispatchMethod = findMethodSafe(owner.javaClass, "A09\$romagram", flCls, ByteBuffer::class.java)
                ?: findMethodSafe(owner.javaClass, "A09", flCls, ByteBuffer::class.java)
            olDispatchChecked = true
            return olDispatchMethod
        }
    }

    private fun dispatchResponseBuffer(owner: Any, fl: Any?, data: ByteArray, length: Int) {
        if (length <= 0) return
        val dispatch = ensureDispatchMethod(owner, fl) ?: return
        val prev = adDispatchOwner.get()
        adDispatchOwner.set(owner)
        try {
            var offset = 0
            while (offset < length) {
                val len = minOf(4096, length - offset)
                // Each chunk MUST be its own 0-based ByteBuffer.
                val chunk = ByteBuffer.allocate(len)
                chunk.put(data, offset, len)
                chunk.flip()
                dispatch.invoke(owner, fl, chunk)
                offset += len
            }
        } catch (t: Throwable) {
            Log.w(TAG, "Response dispatch error: ${t.javaClass.simpleName}: ${t.message}")
        } finally {
            adDispatchOwner.set(prev)
        }
    }

    private fun indexParsedDocsAsync(url: String, docs: List<JSONObject>, requestKey: Any?) {
        if (requestKey != null && !indexedResponseOwners.addIfAbsent(requestKey)) return
        try {
            indexExecutor.execute {
                try {
                    val added = MediaIndexer.indexParsedDocs(url, docs, mediaCache, userDirectory, avatarDirectory)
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
                    val added = MediaIndexer.indexRawBytes(url, bytes, length, mediaCache, userDirectory, avatarDirectory)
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

    // --- Native menu injection entrypoints --------------------------------

    @JvmStatic
    fun shouldSkipMediaMenuAdd(opt: Any?, list: ArrayList<*>?): Boolean {
        if (opt == null || list == null) return false
        ensureMenuOptions(opt.javaClass.classLoader)
        return opt === downloadOption && mediaMenuInjectedLists.contains(list)
    }

    @JvmStatic
    fun onMediaMenuAfterAdd(style: Any?, creator: Any?, list: ArrayList<*>?) {
        if (list == null) return
        ensureMenuOptions(creator?.javaClass?.classLoader ?: list.firstOrNull()?.javaClass?.classLoader)
        val dlOpt = downloadOption ?: return
        val itemCls = pkhClass ?: return
        if (!mediaMenuInjectedLists.addIfAbsent(list)) return
        for (existing in list) {
            val eo = try { pkhA01?.get(existing) } catch (_: Throwable) { null }
            if (eo === dlOpt) return
        }
        try {
            val item = allocateInstance(itemCls)
            val ctx = try { nelA02?.get(creator) as? Context } catch (_: Throwable) { null } ?: appContextRef
            pkhA01?.set(item, dlOpt)
            pkhA02?.set(item, localizedDownloadLabel(ctx))
            pkhA00?.set(item, style)
            pkhA03?.setBoolean(item, false)
            @Suppress("UNCHECKED_CAST")
            (list as ArrayList<Any>).add(0, item)
            Log.i(TAG, "Injected Download into media option menu")
        } catch (t: Throwable) {
            Log.w(TAG, "Menu inject failed: ${t.javaClass.simpleName}: ${t.message}")
        }
    }

    @JvmStatic
    fun onMediaMenuWhitelist(result: List<*>?): List<*>? {
        if (result == null) return null
        ensureMenuOptions(result.firstOrNull()?.javaClass?.classLoader)
        val dlOpt = downloadOption ?: return result
        if (result.contains(dlOpt)) return result
        val out = ArrayList<Any>(result.size + 1)
        out.add(dlOpt)
        for (x in result) if (x != null) out.add(x)
        return out
    }

    @JvmStatic
    fun onMediaMenuClick(helper: Any, opt: Any?): Boolean {
        if (opt == null) return false
        ensureMenuOptions(opt.javaClass.classLoader)
        if (opt !== downloadOption) return false
        val act = try { nqgA05?.get(helper) as? Activity } catch (_: Throwable) { null } ?: currentActivity?.get()
        if (act != null) mainHandler.post { onDownloadButtonClick(act) }
        return true
    }

    @JvmStatic
    fun shouldSkipReelsActionAdd(opt: Any?, builder: Any?): Boolean {
        if (opt == null || builder == null) return false
        if (reelsInjectingGuard.get() == true) return false
        ensureMenuOptions(opt.javaClass.classLoader)
        return opt === downloadOption && reelsInjectedBuilders.contains(builder)
    }

    @JvmStatic
    fun onReelsActionAfterAdd(owner: Any, opt: Any?, builder: Any?) {
        if (opt == null || builder == null) return
        ensureMenuOptions(opt.javaClass.classLoader)
        if (opt !== copyLinkOption) return
        val dlOpt = downloadOption ?: return
        if (!reelsInjectedBuilders.addIfAbsent(builder)) return
        try {
            val m = blyA0LMethod ?: run {
                val optCls = dlOpt.javaClass
                val bCls = builder.javaClass
                (findMethodSafe(owner.javaClass, "A0L\$romagram", optCls, bCls)
                    ?: owner.javaClass.declaredMethods.firstOrNull {
                        it.name == "A0L" && it.parameterTypes.size == 2
                    }?.apply { isAccessible = true })?.also { blyA0LMethod = it }
            } ?: return
            reelsInjectingGuard.set(true)
            m.invoke(owner, dlOpt, builder)
            Log.i(TAG, "Injected Download into clips action sheet")
        } catch (t: Throwable) {
            Log.w(TAG, "Reels menu inject failed: ${t.javaClass.simpleName}: ${t.message}")
        } finally {
            reelsInjectingGuard.set(null)
        }
    }

    @JvmStatic
    fun onClipsOptionsList(list: List<*>?): List<*>? {
        if (list == null) return null
        ensureMenuOptions(list.firstOrNull()?.javaClass?.classLoader)
        val dlOpt = downloadOption ?: return list
        if (list.contains(dlOpt)) return list
        val newList = ArrayList<Any>(list.size + 1)
        newList.add(dlOpt)
        for (x in list) if (x != null) newList.add(x)
        Log.i(TAG, "Injected Download into clips options list")
        return newList
    }

    @JvmStatic
    fun onClipsOptionClick(helper: Any, opt: Any?): Boolean {
        if (opt == null) return false
        ensureMenuOptions(opt.javaClass.classLoader)
        if (opt !== downloadOption) return false
        val act = try { bmjA0O?.get(helper) as? Activity } catch (_: Throwable) { null } ?: currentActivity?.get()
        if (act != null) mainHandler.post { onDownloadButtonClick(act) }
        return true
    }

    @JvmStatic
    fun onClipsSheetAddBefore(owner: Any, ctx: Any?, opt: Any?, sheetBuilder: Any?, c0Nzf: Any?) {
        if (reelsInjectingGuard.get() == true || opt == null || sheetBuilder == null || c0Nzf == null) return
        ensureMenuOptions(opt.javaClass.classLoader)
        val dlOpt = downloadOption ?: return
        if (opt === dlOpt) return
        if (!reelsInjectedBuilders.addIfAbsent(sheetBuilder)) return
        try {
            val m = bmjA0bMethod ?: owner.javaClass.declaredMethods.firstOrNull {
                it.name == "A0b" && it.parameterTypes.size == 4
            }?.apply { isAccessible = true }?.also { bmjA0bMethod = it } ?: return
            reelsInjectingGuard.set(true)
            m.invoke(owner, ctx, dlOpt, sheetBuilder, c0Nzf)
            Log.i(TAG, "Injected Download into clips menu (A0c)")
        } catch (t: Throwable) {
            Log.w(TAG, "Clips A0c inject failed: ${t.javaClass.simpleName}: ${t.message}")
        } finally {
            reelsInjectingGuard.set(null)
        }
    }

    @JvmStatic
    fun onMimicryViewCreated(fragment: Any, view: View?) {
        if (!mimicryMenuInjected.addIfAbsent(fragment)) return
        ensureMimicryReflection(fragment.javaClass.classLoader)
        val ctor = mimicryCtor ?: return
        val cbIface = mimicryCbIface ?: return
        val fList = mimicryFragA01 ?: return
        val fCb = mimicryFragA00 ?: return
        try {
            val oldList = fList.get(fragment) as? List<*> ?: return
            val viewCtx = view?.context ?: appContextRef
            val label = localizedDownloadLabel(viewCtx)
            val iconRes = downloadIconRes(viewCtx)
            for (r in oldList) {
                if (r == null) continue
                val title = try { mimicryRowA0A?.get(r) as? String } catch (_: Throwable) { null }
                if (title == label) return
            }
            val fn0 = getCachedFunction0(fragment.javaClass.classLoader) ?: return
            val row = ctor.newInstance(
                null, null, null,
                null, null, null, null,
                label, "", null,
                fn0, iconRes,
                false, false, false, true, false, false
            )
            mimicryInjectedRows.add(row)
            val newList = ArrayList<Any>(oldList.size + 1)
            newList.add(row)
            for (x in oldList) if (x != null) newList.add(x)
            fList.set(fragment, newList)

            val origCb = try { fCb.get(fragment) } catch (_: Throwable) { null }
            val getAct = findMethodSafe(fragment.javaClass, "getActivity")
            val wrapper = Proxy.newProxyInstance(
                cbIface.classLoader,
                arrayOf(cbIface),
                InvocationHandler { _, method, args ->
                    if (method.name == "G99" && args != null && args.isNotEmpty() && mimicryInjectedRows.contains(args[0])) {
                        val act = try { getAct?.invoke(fragment) as? Activity } catch (_: Throwable) { null }
                            ?: currentActivity?.get()
                        if (act != null) mainHandler.postDelayed({ onDownloadButtonClick(act) }, 250)
                        return@InvocationHandler null
                    }
                    if (origCb != null) {
                        try {
                            return@InvocationHandler method.invoke(origCb, *(args ?: emptyArray()))
                        } catch (t: Throwable) {
                            throw (t as? InvocationTargetException)?.targetException ?: t
                        }
                    }
                    null
                }
            )
            fCb.set(fragment, wrapper)
            Log.i(TAG, "Injected Download into mimicry bottom sheet (label=$label, icon=$iconRes)")
        } catch (t: Throwable) {
            Log.w(TAG, "Mimicry menu inject failed: ${t.javaClass.simpleName}: ${t.message}")
        }
    }

    @JvmStatic
    fun onMimicryBindHolder(adapter: Any, holder: Any?, pos: Int) {
        if (holder == null) return
        ensureMimicryReflection(adapter.javaClass.classLoader)
        try {
            val list = mimicryAdapterA02?.get(adapter) as? List<*> ?: return
            val row = list.getOrNull(pos) ?: return
            if (!mimicryInjectedRows.contains(row)) return
            val iconField = mimicryHolderA01
                ?: findFieldSafe(holder.javaClass, "A01")?.also { mimicryHolderA01 = it }
                ?: return
            val iconView = iconField.get(holder) as? ImageView ?: return
            iconView.setImageBitmap(BrandAssets.downloadIcon())
            iconView.scaleType = ImageView.ScaleType.FIT_CENTER
            iconView.imageTintList = null
            iconView.setColorFilter(null)
        } catch (t: Throwable) {
            Log.w(TAG, "Mimicry brand icon failed: ${t.javaClass.simpleName}: ${t.message}")
        }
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
        val result = if (resolved != 0) resolved else DOWNLOAD_ICON_RES_ID
        cachedDownloadIconRes = result
        return result
    }

    // --- Single-pass screen snapshot & media download ---------------------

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
                for (fieldName in IG_IMAGE_URL_FIELDS) {
                    val imgUrl = try {
                        findFieldSafe(view.javaClass, fieldName)?.get(view)
                    } catch (_: Throwable) {
                        null
                    } ?: continue
                    val url = try {
                        findMethodSafe(imgUrl.javaClass, "getUrl")?.invoke(imgUrl) as? String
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

    private fun onDownloadButtonClick(activity: Activity) {
        try {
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
                    showMediaChooser(activity, orderedMatches.take(10), "Choose media")
                    return
                }
            }
            val topScreenUrl = snapshot.imageUrls.firstOrNull()?.second
            if (cached.isEmpty()) {
                if (!topScreenUrl.isNullOrEmpty() && !snapshot.hasVideoSurface) {
                    val entry = MediaEntry(
                        key = "screen", username = "screen", aliases = emptySet(), fullName = "", caption = "",
                        mediaType = 1, imageUrl = topScreenUrl, videoUrl = null,
                        slides = listOf(MediaSlide(topScreenUrl, null)), matchPaths = emptySet(),
                        order = 0L, addedAt = System.currentTimeMillis()
                    )
                    startMediaDownload(activity, entry, entry.slides)
                } else {
                    Toast.makeText(activity, "Romagram: media cache is empty", Toast.LENGTH_SHORT).show()
                }
                return
            }
            val scored = MediaIndexer.scoreCandidates(cached, snapshot.visibleTexts.toList())
            if (scored.isEmpty()) {
                if (!topScreenUrl.isNullOrEmpty() && !snapshot.hasVideoSurface) {
                    AlertDialog.Builder(activity)
                        .setTitle("Media on screen")
                        .setItems(arrayOf("Download visible image", "Choose from recent (${cached.size})")) { _, which ->
                            if (which == 0) {
                                val entry = MediaEntry(
                                    key = "screen", username = "screen", aliases = emptySet(), fullName = "", caption = "",
                                    mediaType = 1, imageUrl = topScreenUrl, videoUrl = null,
                                    slides = listOf(MediaSlide(topScreenUrl, null)), matchPaths = emptySet(),
                                    order = 0L, addedAt = System.currentTimeMillis()
                                )
                                startMediaDownload(activity, entry, entry.slides)
                            } else {
                                showMediaChooser(activity, cached.take(20), "Choose media (recent)")
                            }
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
        } catch (t: Throwable) {
            Log.w(TAG, "onDownloadButtonClick failed: ${t.javaClass.simpleName}: ${t.message}")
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
        val options = ArrayList<String>(slides.size + 1)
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
        Toast.makeText(activity, "Romagram: downloading ${items.size} file(s)...", Toast.LENGTH_SHORT).show()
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
                if (conn.responseCode !in 200..299) {
                    ctx.contentResolver.delete(uri, null, null)
                    return false
                }
                val out = ctx.contentResolver.openOutputStream(uri) ?: run {
                    ctx.contentResolver.delete(uri, null, null)
                    return false
                }
                out.use { os -> conn.inputStream.use { input -> input.copyTo(os, 64 * 1024) } }
                ctx.contentResolver.update(uri, ContentValues().apply {
                    put(MediaStore.MediaColumns.IS_PENDING, 0)
                }, null, null)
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
                if (conn.responseCode !in 200..299) return false
                conn.inputStream.use { input -> file.outputStream().use { output -> input.copyTo(output, 64 * 1024) } }
                MediaScannerConnection.scanFile(ctx, arrayOf(file.absolutePath), arrayOf(mime), null)
                Log.i(TAG, "Downloaded $fileName ($host)")
                true
            }
        } catch (t: Throwable) {
            Log.w(TAG, "Download failed: ${t.javaClass.simpleName}: ${t.message}")
            try { mediaUri?.let { ctx.contentResolver.delete(it, null, null) } } catch (_: Throwable) {}
            false
        } finally {
            try { conn?.disconnect() } catch (_: Throwable) {}
        }
    }
}
