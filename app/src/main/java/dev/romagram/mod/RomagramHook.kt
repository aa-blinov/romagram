package dev.romagram.mod

import android.app.Activity
import android.app.AlertDialog
import android.content.res.Configuration
import android.content.BroadcastReceiver
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Color
import android.graphics.Rect
import android.graphics.drawable.GradientDrawable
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
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import de.robv.android.xposed.IXposedHookLoadPackage
import de.robv.android.xposed.XC_MethodHook
import de.robv.android.xposed.XposedBridge
import de.robv.android.xposed.XposedHelpers
import de.robv.android.xposed.callbacks.XC_LoadPackage
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.lang.ref.WeakReference
import java.lang.reflect.InvocationTargetException
import java.lang.reflect.Method
import java.net.HttpURLConnection
import java.net.URI
import java.net.URL
import java.nio.ByteBuffer
import java.text.SimpleDateFormat
import java.util.Date
import java.util.IdentityHashMap
import java.util.Locale
import java.util.WeakHashMap
import java.util.concurrent.ArrayBlockingQueue
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors
import java.util.concurrent.ThreadFactory
import java.util.concurrent.ThreadPoolExecutor
import java.util.concurrent.TimeUnit

class RomagramHook : IXposedHookLoadPackage {
    companion object {
        private const val TAG = "Romagram"
        private const val TARGET_PKG = "com.instagram.android"
        private const val CLONE_PKG = "com.romagram.clone"
        const val ACTION_OPEN_SETTINGS = "dev.romagram.mod.OPEN_SETTINGS"

        // Local sink for analytics requests when "Disable Analytics" is enabled.
        // Connection to 127.0.0.1:9 is refused immediately; no data leaves the device.
        private const val ANALYTICS_SINK_HOST = "http://127.0.0.1:9"

        @Volatile
        private var currentActivity: WeakReference<Activity>? = null

        @Volatile
        private var receiverRegistered = false

        @Volatile
        private var analyticsBlockLogged = false
        private var uploadQualityLogged = false
        private val telemetryBlockedSeen = java.util.Collections.synchronizedSet(HashSet<String>())

        @Volatile
        private var storiesGateLogged = false

        @Volatile
        private var lastPagerLockLogged: Boolean? = null

        @Volatile
        private var linkifyLogged = false

        // Optional UI hooks are installed on demand from the persisted toggles
        // instead of hooking TextView/Activity/ViewPager hot paths for every user.
        private val optionalHookLock = Any()
        @Volatile
        private var mainProcess = false
        @Volatile
        private var mainProcessClassLoader: ClassLoader? = null
        @Volatile
        private var swipeHooksInstalled = false
        @Volatile
        private var externalBrowserHooksInstalled = false
        @Volatile
        private var linkifyHookInstalled = false

        // Response pipeline: buffers Tigon response chunks per X.04ol dispatcher
        // instance (there are two dispatcher objects per request sharing one C04fl).
        // Used both for response rewriting (ads/feed quality) and media-indexing
        // for downloads. The map and its byte budget are bounded so a stalled
        // dispatcher cannot grow memory forever or slow down feed loading.
        private val responseBuffers = LinkedHashMap<Any, ResponseBuffer>()
        // Per-dispatcher request plan (URL, endpoint kind, prefs snapshot) is
        // resolved once on the first response chunk instead of reflecting the
        // request URL and scanning it on every chunk.
        private val responsePlans = LinkedHashMap<Any, ResponsePlan>()
        // The same request body reaches two X.04ol dispatchers sharing one
        // X.04fl; cache the rewritten body by request identity so ads/quality
        // JSON is parsed and serialized only once.
        private val transformCache = IdentityHashMap<Any, TransformEntry>()
        private var transformCacheBytes = 0L
        // Dispatcher owners whose body is already passing through unfiltered because
        // we ran out of response buffer budget. Bounded + timestamped by cleanup.
        private val responsePassthroughOwners = LinkedHashMap<Any, Long>()
        // The same request body reaches two X.04ol dispatchers sharing one X.04fl;
        // remember the recent request objects so media JSON is indexed only once.
        private val indexedResponseOwners = BoundedIdentitySet(128)
        private val responseLock = Any()
        private var responseBufferBytes = 0L
        private var lastResponseCleanupAt = 0L
        private val adDispatchOwner = ThreadLocal<Any?>()
        private val dispatchMethods = ConcurrentHashMap<Class<*>, Method>()
        private const val MAX_BUFFERED_BODY = 8_000_000
        private const val MAX_RESPONSE_BUFFERS = 8
        private const val MAX_RESPONSE_PLANS = 32
        private const val MAX_RESPONSE_TOTAL_BYTES = 24_000_000L
        private const val STALE_RESPONSE_BUFFER_MS = 20_000L
        private const val MAX_TRANSFORM_CACHE_ENTRIES = 4
        private const val MAX_TRANSFORM_CACHE_BYTES = 8_000_000L
        // Touch pager sync is cached per container so ACTION_DOWN events do not
        // walk the view tree and call back into ViewPager2 on every gesture.
        private val swipeStates = WeakHashMap<View, SwipeState>()

        // Media cache for the download feature (in-memory, process lifetime).
        private val mediaCache = LinkedHashMap<String, MediaEntry>()
        private val mediaCacheLock = Any()
        private var mediaOrder = 0L
        private const val MAX_CACHED_MEDIA = 300
        private val userDirectory = HashMap<String, String>()
        private const val MAX_USER_DIRECTORY = 4000
        private val USER_ID_KEYS = arrayOf("pk", "id", "strong_id__", "pk_id")

        @Volatile
        private var appContextRef: Context? = null

        // Native menu injection state (identity guard sets are capped so they cannot leak)
        private val mediaMenuInjectedLists = BoundedIdentitySet(256)
        private val reelsInjectedBuilders = BoundedIdentitySet(512)
        private val reelsInjectingGuard = ThreadLocal<Boolean?>()
        private val mimicryMenuInjected = BoundedIdentitySet(128)
        @Volatile
        private var nativeMenuHooksReady = false

        private val bgExecutor = Executors.newSingleThreadExecutor(namedThreadFactory("RomagramDex"))
        private val indexExecutor = ThreadPoolExecutor(
            1, 1, 0L, TimeUnit.MILLISECONDS,
            ArrayBlockingQueue(4),
            namedThreadFactory("RomagramIndex"),
            ThreadPoolExecutor.DiscardOldestPolicy()
        )
        private val downloadExecutor = Executors.newSingleThreadExecutor(namedThreadFactory("RomagramDownload"))
        private val mainHandler = Handler(Looper.getMainLooper())

        private fun namedThreadFactory(name: String): ThreadFactory = ThreadFactory { runnable ->
            Thread({
                // Indexing, DexKit scans and downloads must never compete with
                // the UI or network threads for CPU; background priority keeps
                // frame pacing and lowers wakeup energy.
                try {
                    Process.setThreadPriority(Process.THREAD_PRIORITY_BACKGROUND)
                } catch (_: Throwable) {
                }
                runnable.run()
            }, name).apply { isDaemon = true }
        }

        private class SwipeState(var pager: WeakReference<View>?, var inputEnabled: Boolean?)

        fun runtimeStats(): String {
            val bufferCount: Int
            val bufferBytes: Long
            synchronized(responseLock) {
                bufferCount = responseBuffers.size
                bufferBytes = responseBufferBytes
            }
            val mediaCount = synchronized(mediaCacheLock) { mediaCache.size }
            val userCount = synchronized(userDirectory) { userDirectory.size }
            return "Response buffers: $bufferCount/$MAX_RESPONSE_BUFFERS (${bufferBytes / 1024} KiB / ${MAX_RESPONSE_TOTAL_BYTES / 1024} KiB), " +
                "media cache: $mediaCount/$MAX_CACHED_MEDIA, users: $userCount/$MAX_USER_DIRECTORY, " +
                "index queue: ${indexExecutor.queue.size}/4"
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
            RomagramPrefs.setChangeListener { _, enabled ->
                if (enabled) {
                    val cl = mainProcessClassLoader
                    if (cl != null) syncOptionalUiHooks(cl)
                }
            }
        }

        hookAppShell(lpparam)
        if (isMainProcess) {
            hookActivityLifecycle()
            hookActionBarLongPress(lpparam.classLoader)
            hookSettingsEntry(lpparam.classLoader)
            hookBrandDownloadIcon()
            hookNativeMenus(lpparam.classLoader)
        }

        // Verified against Instagram 459.1.0.56.68 (versionCode 386514807)
        // Network/response hooks stay active in every process that can send
        // requests; optional UI hooks are installed after prefs are loaded.
        hookGhostStories(lpparam.classLoader)
        hookGhostTyping(lpparam.classLoader)
        hookGhostDirect(lpparam.classLoader)
        hookRequestPathFilter(lpparam.classLoader)
        hookAnalytics(lpparam.classLoader)
        hookTelemetryBlocking(lpparam.classLoader)
        hookUploadQuality(lpparam.classLoader)
        hookAdResponseFilter(lpparam.classLoader)
    }

    private fun syncOptionalUiHooks(cl: ClassLoader) {
        if (!mainProcess) return
        synchronized(optionalHookLock) {
            if (RomagramPrefs.isEnabled(RomagramPrefs.KEY_DISABLE_SWIPE) && !swipeHooksInstalled) {
                swipeHooksInstalled = true
                hookSwipeNavigation(cl)
            }
            if (RomagramPrefs.isEnabled(RomagramPrefs.KEY_EXTERNAL_BROWSER) && !externalBrowserHooksInstalled) {
                externalBrowserHooksInstalled = true
                hookExternalBrowser()
            }
            if (RomagramPrefs.isEnabled(RomagramPrefs.KEY_LINKIFY_COMMENTS) && !linkifyHookInstalled) {
                linkifyHookInstalled = true
                hookCommentLinkify()
            }
        }
    }

    private fun newFunction0(cl: ClassLoader): Any {
        val fnIface = XposedHelpers.findClass("kotlin.jvm.functions.Function0", cl)
        val unitCls = XposedHelpers.findClass("kotlin.Unit", cl)
        val unit = XposedHelpers.getStaticObjectField(unitCls, "INSTANCE")
        return java.lang.reflect.Proxy.newProxyInstance(cl, arrayOf(fnIface), java.lang.reflect.InvocationHandler { proxy, method, _ ->
            when (method.name) {
                "invoke" -> unit
                "toString" -> "RomagramDownloadRowAction"
                "hashCode" -> System.identityHashCode(proxy)
                "equals" -> false
                else -> null
            }
        })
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
                    if (mimicryMenuInjected.contains(fragment)) return
                    mimicryMenuInjected.add(fragment)
                    try {
                        val oldList = XposedHelpers.getObjectField(fragment, "A01") as? List<*> ?: return
                        val viewCtx = (param.args.getOrNull(0) as? View)?.context
                        val label = localizedDownloadLabel(viewCtx ?: appContextRef)
                        val iconRes = downloadIconRes(viewCtx ?: appContextRef)
                        for (r in oldList) {
                            if (r == null) continue
                            val title = try {
                                XposedHelpers.getObjectField(r, "A0A") as? String
                            } catch (t: Throwable) {
                                null
                            }
                            if (title == label) return
                        }
                        val row = ctor.newInstance(
                            null, null, null,
                            null, null, null, null,
                            label, "", null,
                            newFunction0(cl), iconRes,
                            false, false, false, true, false, false
                        )
                        injectedRows.add(row)
                        val newList = ArrayList<Any>(oldList.size + 1)
                        newList.add(row)
                        for (x in oldList) if (x != null) newList.add(x)
                        XposedHelpers.setObjectField(fragment, "A01", newList)

                        val origCb = try {
                            XposedHelpers.getObjectField(fragment, "A00")
                        } catch (t: Throwable) {
                            null
                        }
                        val wrapper = java.lang.reflect.Proxy.newProxyInstance(
                            cl,
                            arrayOf(cbIface),
                            java.lang.reflect.InvocationHandler { _, method, args ->
                                if (method.name == "G99" && args != null && args.isNotEmpty() && injectedRows.contains(args[0])) {
                                    val act = try {
                                        XposedHelpers.callMethod(fragment, "getActivity") as? Activity
                                    } catch (t: Throwable) {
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
                        XposedHelpers.setObjectField(fragment, "A00", wrapper)
                        Log.i(TAG, "Injected Download into mimicry bottom sheet (label=$label, icon=$iconRes)")
                    } catch (t: Throwable) {
                        Log.w(TAG, "Mimicry menu inject failed: ${t.javaClass.simpleName}: ${t.message}")
                    }
                }
            })
            val adapterCls = XposedHelpers.findClass("X.0HUf", cl)
            XposedBridge.hookAllMethods(adapterCls, "A0c", object : XC_MethodHook() {
                override fun afterHookedMethod(param: MethodHookParam) {
                    try {
                        val pos = param.args.getOrNull(1) as? Int ?: return
                        val list = XposedHelpers.getObjectField(param.thisObject, "A02") as? List<*> ?: return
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
        val unsafeCls = Class.forName("sun.misc.Unsafe")
        val f = unsafeCls.getDeclaredField("theUnsafe")
        f.isAccessible = true
        val unsafe = f.get(null)
        val m = unsafeCls.getMethod("allocateInstance", Class::class.java)
        return m.invoke(unsafe, clazz)!!
    }

    private fun localizedDownloadLabel(context: Context?): String {
        val res = context?.resources
        if (res != null) {
            // IG 459 native "Download" string used by MediaOption.Option.DOWNLOAD
            try {
                val s = res.getString(2131958248)
                if (s.isNotBlank()) return s
            } catch (t: Throwable) {
            }
            try {
                val packages = listOfNotNull(context?.packageName, "com.instagram.android").distinct()
                for (pkg in packages) {
                    val id = res.getIdentifier("download", "string", pkg)
                    if (id != 0) {
                        val s = res.getString(id)
                        if (s.isNotBlank()) return s
                    }
                }
            } catch (t: Throwable) {
            }
        }
        val locales = res?.configuration?.locales
        val locale = if (locales != null && !locales.isEmpty) locales.get(0) else java.util.Locale.getDefault()
        val lang = locale.language.lowercase(java.util.Locale.US)
        return when (lang) {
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
    }

    private fun downloadIconRes(context: Context?): Int {
        try {
            val packages = listOfNotNull(context?.packageName, "com.instagram.android").distinct()
            for (pkg in packages) {
                val id = context?.resources?.getIdentifier(
                    "instagram_download_outline_24", "drawable", pkg
                ) ?: 0
                if (id != 0) return id
            }
        } catch (t: Throwable) {
        }
        return 2131234847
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
                        if (mediaMenuInjectedLists.contains(list)) return
                        mediaMenuInjectedLists.add(list)
                        for (existing in list) {
                            val eo = try {
                                XposedHelpers.getObjectField(existing, "A01")
                            } catch (t: Throwable) {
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
                            } catch (t: Throwable) {
                                null
                            } ?: appContextRef
                            XposedHelpers.setObjectField(item, "A01", downloadOpt)
                            XposedHelpers.setObjectField(item, "A02", localizedDownloadLabel(ctx))
                            // A00 is the option style enum (X.001J), not the icon;
                            // the icon comes from MediaOption.Option.DOWNLOAD itself.
                            val style = param.args.getOrNull(0)
                            XposedHelpers.setObjectField(item, "A00", style)
                            XposedHelpers.setBooleanField(item, "A03", false)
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
                XposedBridge.hookAllMethods(helperCls, "A09", object : XC_MethodHook() {
                    override fun beforeHookedMethod(param: MethodHookParam) {
                        val opt = param.args.getOrNull(0) ?: return
                        if (opt !== downloadOpt) return
                        val act = try {
                            XposedHelpers.getObjectField(param.thisObject, "A05") as? Activity
                        } catch (t: Throwable) {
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
                        if (reelsInjectedBuilders.contains(builder)) return
                        reelsInjectedBuilders.add(builder)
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
                            XposedHelpers.getObjectField(param.thisObject, "A0O") as? Activity
                        } catch (t: Throwable) {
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
            // A0c(Context, Option, 0mLI menuBuilder, C0Nzf, Integer, String) adds one item
            // to the same 0mLI builder (arg 2) for the whole menu, so key the guard on it.
            runSafe("X.0Bmj clips A0c inject") {
                val bmjCls = XposedHelpers.findClass("X.0Bmj", cl)
                XposedBridge.hookAllMethods(bmjCls, "A0c", object : XC_MethodHook() {
                    override fun beforeHookedMethod(param: MethodHookParam) {
                        if (reelsInjectingGuard.get() == true) return
                        val opt = param.args.getOrNull(1) ?: return
                        if (opt === downloadOpt) return
                        val sheetBuilder = param.args.getOrNull(2) ?: return
                        val c0Nzf = param.args.getOrNull(3) ?: return
                        if (reelsInjectedBuilders.contains(sheetBuilder)) return
                        reelsInjectedBuilders.add(sheetBuilder)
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
            nativeMenuHooksReady = true
        } catch (t: Throwable) {
            Log.w(TAG, "Native menu hooks failed: ${t.javaClass.simpleName}: ${t.message}")
        }
    }

    private fun requestUrl(fl: Any?): String {
        if (fl == null) return ""
        return try {
            XposedHelpers.getObjectField(fl, "A08").toString()
        } catch (t: Throwable) {
            ""
        }
    }

    private fun adEndpointKind(url: String): String? = when {
        url.isEmpty() -> null
        url.contains("/api/v1/feed/timeline") -> "timeline"
        url.contains("/api/v1/feed/reels_tray") -> "tray"
        url.contains("/api/v1/feed/reels_media_stream") -> "reels_media_stream"
        url.contains("/api/v1/feed/injected_reels_media") -> "injected_reels"
        url.contains("/api/v1/clips/discover") -> "clips"
        url.contains("/api/v1/discover/topical_explore") -> "explore"
        url.contains("/api/v1/ads/async_ads") -> "async_ads"
        else -> null
    }

    private class ResponsePlan(
        val request: Any?,
        val url: String,
        val rewriteKind: String?,
        val indexable: Boolean,
        val stripAds: Boolean,
        val quality: FeedQuality,
        val suppress: Boolean
    ) {
        val active: Boolean get() = suppress || indexable
    }

    private class TransformEntry(
        val kind: String?,
        val stripAds: Boolean,
        val quality: FeedQuality,
        val sourceSize: Int,
        val bytes: ByteArray,
        val createdAt: Long
    )

    private class ResponseBuffer(
        val suppress: Boolean,
        val stripAds: Boolean,
        val rewriteKind: String?,
        val quality: FeedQuality,
        val createdAt: Long,
        initialCapacity: Int = 4096
    ) {
        val out = ByteArrayOutputStream(initialCapacity)
        var accounted = 0L
        var passthrough = false
        var lastActivityAt: Long = createdAt
    }

    private data class MediaSlide(val imageUrl: String?, val videoUrl: String?)

    private data class MediaEntry(
        val key: String,
        val username: String,
        val aliases: Set<String>,
        val fullName: String,
        val caption: String,
        val mediaType: Int,
        val imageUrl: String?,
        val videoUrl: String?,
        val slides: List<MediaSlide>,
        val matchPaths: Set<String>,
        val order: Long,
        val addedAt: Long
    )

    private fun isIndexableEndpoint(url: String): Boolean =
        url.contains("/api/v1/feed/") || url.contains("/api/v1/clips/") ||
            url.contains("/api/v1/discover/") || url.contains("/api/v1/media/") ||
            url.contains("/api/v1/users/") || url.contains("/api/v1/explore/") ||
            url.contains("/api/v1/stories/") || url.contains("/api/v1/tags/") ||
            url.contains("/api/v1/highlights/") || url.contains("/api/v1/reels/")

    /**
     * IG 459 delivers API responses through Tigon -> C04ol.A00 (headers) ->
     * C04ol.A09 (body chunks) -> C04ol.A03 (completion). Two C04ol dispatchers
     * receive the same chunks for one request, so buffers are keyed by the
     * dispatcher instance (param.thisObject), not by the request object.
     *
     * Buffering is bounded by count, total bytes and per-body size. If a body
     * exceeds the budget, already-withheld chunks are flushed and the remaining
     * stream passes through unfiltered instead of stalling or crashing.
     */
    private fun hookAdResponseFilter(cl: ClassLoader) {
        runSafe("X.04ol response pipeline") {
            val cls = XposedHelpers.findClass("X.04ol", cl)
            XposedBridge.hookAllMethods(cls, "A08", object : XC_MethodHook() {
                override fun beforeHookedMethod(param: MethodHookParam) {
                    val owner = param.thisObject ?: return
                    synchronized(responseLock) {
                        val removed = responseBuffers.remove(owner)
                        if (removed != null) {
                            responseBufferBytes = (responseBufferBytes - removed.accounted).coerceAtLeast(0L)
                        }
                        responsePassthroughOwners.remove(owner)
                        responsePlans.remove(owner)
                    }
                }
            })
            XposedBridge.hookAllMethods(cls, "A09", object : XC_MethodHook() {
                override fun beforeHookedMethod(param: MethodHookParam) {
                    val owner = param.thisObject ?: return
                    if (adDispatchOwner.get() === owner) return
                    val fl = param.args.getOrNull(0) ?: return
                    // Resolve the URL/kind/preferences once per response instead of
                    // reflecting and scanning the URL on every 4 KiB chunk.
                    var plan = synchronized(responseLock) {
                        val cached = responsePlans[owner]
                        if (cached != null && cached.request === fl) cached else null
                    }
                    if (plan == null) {
                        val built = buildResponsePlan(fl)
                        plan = synchronized(responseLock) {
                            val cached = responsePlans[owner]
                            if (cached != null && cached.request === fl) {
                                cached
                            } else {
                                responsePlans[owner] = built
                                while (responsePlans.size > MAX_RESPONSE_PLANS) {
                                    val it = responsePlans.entries.iterator()
                                    if (!it.hasNext()) break
                                    it.next()
                                    it.remove()
                                }
                                built
                            }
                        }
                    }
                    val activePlan = plan ?: return
                    if (!activePlan.active) return
                    val bb = param.args.getOrNull(1) as? ByteBuffer ?: return
                    val remaining = bb.remaining()
                    if (remaining <= 0) return
                    val now = SystemClock.elapsedRealtime()
                    var state: ResponseBuffer? = null
                    synchronized(responseLock) {
                        cleanupStaleResponseBuffersLocked(now)
                        if (responsePassthroughOwners.containsKey(owner)) return
                        state = responseBuffers[owner]
                        if (state == null) {
                            if (responseBuffers.size >= MAX_RESPONSE_BUFFERS ||
                                responseBufferBytes + remaining > MAX_RESPONSE_TOTAL_BYTES) {
                                // Budget exhausted: mark this dispatcher as pass-through so
                                // later chunks cannot start a partial response buffer.
                                responsePassthroughOwners[owner] = now
                                while (responsePassthroughOwners.size > MAX_RESPONSE_BUFFERS * 4) {
                                    val it = responsePassthroughOwners.entries.iterator()
                                    if (!it.hasNext()) break
                                    it.next()
                                    it.remove()
                                }
                                return
                            }
                            state = ResponseBuffer(
                                suppress = activePlan.suppress,
                                stripAds = activePlan.stripAds,
                                rewriteKind = activePlan.rewriteKind,
                                quality = activePlan.quality,
                                createdAt = now,
                                initialCapacity = maxOf(4096, minOf(remaining, 65_536))
                            )
                            responseBuffers[owner] = state
                        }
                    }
                    val buf = state ?: return
                    if (buf.passthrough) return
                    val overBody = buf.accounted + remaining > MAX_BUFFERED_BODY
                    val overTotal = synchronized(responseLock) {
                        responseBufferBytes + remaining > MAX_RESPONSE_TOTAL_BYTES
                    }
                    if (overBody || overTotal) {
                        flushResponseBuffer(owner, fl, buf)
                        buf.passthrough = true
                        Log.w(TAG, "Response buffer cap reached; flushing and passing through")
                        return
                    }
                    // Write the chunk directly from the backing array when
                    // possible, avoiding a temporary ByteArray copy per chunk.
                    if (bb.hasArray()) {
                        try {
                            buf.out.write(bb.array(), bb.arrayOffset() + bb.position(), remaining)
                        } catch (t: Throwable) {
                            val dup = bb.duplicate()
                            val arr = ByteArray(remaining)
                            dup.get(arr)
                            buf.out.write(arr)
                        }
                    } else {
                        val dup = bb.duplicate()
                        val arr = ByteArray(remaining)
                        dup.get(arr)
                        buf.out.write(arr)
                    }
                    buf.accounted += remaining
                    buf.lastActivityAt = now
                    synchronized(responseLock) { responseBufferBytes += remaining }
                    if (buf.suppress) param.result = null
                }
            })
            XposedBridge.hookAllMethods(cls, "A03", object : XC_MethodHook() {
                override fun beforeHookedMethod(param: MethodHookParam) {
                    val owner = param.thisObject ?: return
                    if (adDispatchOwner.get() === owner) return
                    val state: ResponseBuffer
                    val original: ByteArray
                    var plan: ResponsePlan? = null
                    synchronized(responseLock) {
                        responsePassthroughOwners.remove(owner)
                        plan = responsePlans.remove(owner)
                        state = responseBuffers.remove(owner) ?: return
                        responseBufferBytes = (responseBufferBytes - state.accounted).coerceAtLeast(0L)
                        if (state.passthrough) return
                        original = state.out.toByteArray()
                    }
                    val fl = param.args.getOrNull(0)
                    val url = plan?.url?.takeIf { it.isNotEmpty() } ?: requestUrl(fl)
                    val transformed = if (state.suppress) {
                        cachedTransform(fl, state, original)
                    } else {
                        original
                    }
                    if (state.suppress) {
                        dispatchResponseBuffer(owner, fl, transformed)
                    }
                    if (state.suppress || state.stripAds) {
                        if (transformed.isNotEmpty()) indexMediaAsync(url, transformed, fl)
                    } else if (original.isNotEmpty()) {
                        indexMediaAsync(url, original, fl)
                    }
                }
            })
        }
    }

    private fun buildResponsePlan(fl: Any?): ResponsePlan {
        val url = requestUrl(fl)
        val rewriteKind = adEndpointKind(url)
        val indexable = isIndexableEndpoint(url)
        val stripAds = rewriteKind != null &&
            RomagramPrefs.isEnabled(RomagramPrefs.KEY_REMOVE_ADS, true)
        val quality = FeedQuality.fromKey(RomagramPrefs.getFeedQuality())
        val suppress = stripAds || (indexable && quality != FeedQuality.AUTO)
        return ResponsePlan(
            request = fl,
            url = url,
            rewriteKind = rewriteKind,
            indexable = indexable,
            stripAds = stripAds,
            quality = quality,
            suppress = suppress
        )
    }

    private fun cachedTransform(fl: Any?, state: ResponseBuffer, original: ByteArray): ByteArray {
        val now = SystemClock.elapsedRealtime()
        if (fl != null) {
            val hit = synchronized(responseLock) {
                val entry = transformCache[fl]
                if (entry != null && entry.kind == state.rewriteKind &&
                    entry.stripAds == state.stripAds &&
                    entry.quality == state.quality &&
                    entry.sourceSize == original.size
                ) entry else null
            }
            if (hit != null) return hit.bytes
        }
        val transformed = try {
            transformResponse(state.rewriteKind, state.stripAds, state.quality, original)
        } catch (t: Throwable) {
            Log.w(TAG, "Response rewrite error [${state.rewriteKind ?: "quality"}]: ${t.javaClass.simpleName}: ${t.message}")
            original
        }
        if (fl != null && transformed.size <= MAX_TRANSFORM_CACHE_BYTES) {
            synchronized(responseLock) {
                val previous = transformCache.put(fl, TransformEntry(
                    kind = state.rewriteKind,
                    stripAds = state.stripAds,
                    quality = state.quality,
                    sourceSize = original.size,
                    bytes = transformed,
                    createdAt = now
                ))
                if (previous != null) {
                    transformCacheBytes = (transformCacheBytes - previous.bytes.size).coerceAtLeast(0L)
                }
                transformCacheBytes += transformed.size
                pruneTransformCacheLocked(now)
            }
        }
        return transformed
    }

    private fun pruneTransformCacheLocked(now: Long) {
        val it = transformCache.entries.iterator()
        while (it.hasNext()) {
            val entry = it.next()
            if (now - entry.value.createdAt > STALE_RESPONSE_BUFFER_MS) {
                transformCacheBytes = (transformCacheBytes - entry.value.bytes.size).coerceAtLeast(0L)
                it.remove()
            }
        }
        while (transformCache.size > MAX_TRANSFORM_CACHE_ENTRIES ||
            transformCacheBytes > MAX_TRANSFORM_CACHE_BYTES
        ) {
            var oldestKey: Any? = null
            var oldestAt = Long.MAX_VALUE
            for ((key, value) in transformCache) {
                if (value.createdAt < oldestAt) {
                    oldestAt = value.createdAt
                    oldestKey = key
                }
            }
            if (oldestKey == null) break
            val removed = transformCache.remove(oldestKey)
            if (removed != null) {
                transformCacheBytes = (transformCacheBytes - removed.bytes.size).coerceAtLeast(0L)
            }
        }
    }

    private fun cleanupStaleResponseBuffersLocked(now: Long) {
        // Cleanup only needs second-level precision; skip the map scans for
        // every 4 KiB chunk inside a fast response.
        if (now - lastResponseCleanupAt < 1000L) return
        lastResponseCleanupAt = now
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
        pruneTransformCacheLocked(now)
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
        if (data.isNotEmpty()) dispatchResponseBuffer(owner, fl, data)
    }

    private fun dispatchResponseBuffer(owner: Any, fl: Any?, data: ByteArray) {
        if (data.isEmpty()) return
        val previousOwner = adDispatchOwner.get()
        adDispatchOwner.set(owner)
        try {
            // Stream in <=4096-byte chunks: listeners such as X.03m2 copy each
            // onNewData() buffer into a 4096-byte staging buffer.
            var offset = 0
            while (offset < data.size) {
                val len = minOf(4096, data.size - offset)
                // Each chunk needs its own 0-based buffer: some listeners read
                // ByteBuffer.array() from index 0 and ignore position.
                val chunk = ByteBuffer.allocate(len)
                chunk.put(data, offset, len)
                chunk.flip()
                invokeDispatch(owner, fl, chunk)
                offset += len
            }
        } catch (t: Throwable) {
            Log.w(TAG, "Response dispatch error: ${t.javaClass.simpleName}: ${t.message}")
        } finally {
            adDispatchOwner.set(previousOwner)
        }
    }

    private fun invokeDispatch(owner: Any, fl: Any?, chunk: ByteBuffer) {
        val cls = owner.javaClass
        var method = dispatchMethods[cls]
        if (method == null) {
            method = resolveDispatchMethod(cls, fl)
            if (method == null) {
                XposedHelpers.callMethod(owner, "A09", fl, chunk)
                return
            }
            dispatchMethods[cls] = method
        }
        try {
            method.invoke(owner, fl, chunk)
        } catch (t: InvocationTargetException) {
            throw t.targetException ?: t
        } catch (t: IllegalAccessException) {
            dispatchMethods.remove(cls)
            XposedHelpers.callMethod(owner, "A09", fl, chunk)
        } catch (t: IllegalArgumentException) {
            dispatchMethods.remove(cls)
            XposedHelpers.callMethod(owner, "A09", fl, chunk)
        }
    }

    private fun resolveDispatchMethod(cls: Class<*>, fl: Any?): Method? {
        val flCls = fl?.javaClass
        for (method in cls.methods) {
            if (method.name != "A09") continue
            val types = method.parameterTypes
            if (types.size != 2) continue
            if (!types[1].isAssignableFrom(ByteBuffer::class.java)) continue
            if (flCls != null && !types[0].isAssignableFrom(flCls)) continue
            try {
                method.isAccessible = true
            } catch (_: Throwable) {
            }
            return method
        }
        return null
    }

    private data class FilterResult(val removed: Int)

    private fun filterResponseDoc(kind: String, obj: JSONObject): Int = when (kind) {
        "timeline" -> filterTimelineDoc(obj).removed
        "tray" -> filterTrayDoc(obj).removed
        "reels_media_stream" -> filterReelsMediaStreamDoc(obj).removed
        "injected_reels" -> filterInjectedReelsDoc(obj).removed
        "clips" -> filterClipsDoc(obj).removed
        "explore" -> filterExploreDoc(obj).removed
        "async_ads" -> filterAsyncAdsDoc(obj).removed
        else -> 0
    }

    private fun transformResponse(
        kind: String?,
        stripAds: Boolean,
        quality: FeedQuality,
        bytes: ByteArray
    ): ByteArray {
        if (bytes.isEmpty()) return bytes
        // Check ASCII markers directly on bytes so clean responses skip both
        // UTF-8 decoding and JSON parsing/allocations.
        val adsPossible = stripAds && ResponseRewriteRules.adsMayChange(kind, bytes)
        val qualityPossible = quality != FeedQuality.AUTO && ResponseRewriteRules.qualityMayChange(bytes)
        if (!adsPossible && !qualityPossible) return bytes
        val text = String(bytes, Charsets.UTF_8)
        if (text.indexOf('\n') < 0) {
            val obj = try {
                JSONObject(text)
            } catch (t: Throwable) {
                return bytes
            }
            val removed = if (adsPossible && kind != null) filterResponseDoc(kind, obj) else 0
            val qualityChanged = if (qualityPossible) FeedQualityPatcher.rewriteInPlace(obj, quality) else 0
            if (removed <= 0 && qualityChanged <= 0) return bytes
            return finalizeResponseRewrite(
                kind, bytes, obj.toString().toByteArray(Charsets.UTF_8), removed, qualityChanged, quality
            )
        }
        val lines = text.split('\n')
        val outLines = ArrayList<String>(lines.size)
        var changed = false
        var removedTotal = 0
        var qualityChanged = 0
        for (line in lines) {
            if (line.isBlank()) {
                outLines.add(line)
                continue
            }
            val lineAds = adsPossible && ResponseRewriteRules.adsMayChange(kind, line)
            val lineQuality = qualityPossible && ResponseRewriteRules.qualityMayChange(line)
            if (!lineAds && !lineQuality) {
                outLines.add(line)
                continue
            }
            val obj = try {
                JSONObject(line)
            } catch (t: Throwable) {
                outLines.add(line)
                continue
            }
            var lineChanged = false
            if (lineAds && kind != null) {
                val removed = filterResponseDoc(kind, obj)
                if (removed > 0) {
                    removedTotal += removed
                    lineChanged = true
                }
            }
            if (lineQuality) {
                val q = FeedQualityPatcher.rewriteInPlace(obj, quality)
                if (q > 0) {
                    qualityChanged += q
                    lineChanged = true
                }
            }
            if (lineChanged) {
                changed = true
                outLines.add(obj.toString())
            } else {
                outLines.add(line)
            }
        }
        if (!changed) return bytes
        val modified = outLines.joinToString("\n").toByteArray(Charsets.UTF_8)
        return finalizeResponseRewrite(kind, bytes, modified, removedTotal, qualityChanged, quality)
    }

    private fun finalizeResponseRewrite(
        kind: String?,
        original: ByteArray,
        modified: ByteArray,
        removedTotal: Int,
        qualityChanged: Int,
        quality: FeedQuality
    ): ByteArray {
        // Downstream listeners size their buffers from the original Content-Length
        // header, so the rewritten body must keep the exact original byte length.
        // JSON ignores trailing whitespace, but padding must be inserted before
        // trailing newlines: spaces appended after a final newline would become a
        // separate blank line and fail with "Empty response body with status 200".
        if (modified.size > original.size) {
            Log.w(TAG, "Response rewrite skipped [${kind ?: "quality"}]: rewritten body larger (${modified.size} > ${original.size})")
            return original
        }
        val result = ResponsePadding.padToOriginalLength(modified, original.size)
            ?: return original
        if (removedTotal > 0) {
            Log.i(TAG, "Ads filtered [$kind]: removed $removedTotal item(s), size ${original.size} -> ${result.size}")
        }
        if (qualityChanged > 0) {
            Log.i(TAG, "Feed quality [${quality.key}] applied to ${kind ?: "response"} (${original.size} bytes)")
        }
        return result
    }

    private fun isAdMarked(obj: JSONObject?): Boolean {
        if (obj == null) return false
        val productType = obj.optString("product_type", "")
        if (productType == "ad" || productType == "ad_preview") return true
        if (obj.has("ad_id") && !obj.isNull("ad_id")) {
            val v = obj.opt("ad_id")
            if (v is Number && v.toLong() != 0L) return true
            if (v is String && v.isNotEmpty() && v != "0") return true
        }
        val injected = obj.opt("injected")
        if (injected is JSONObject && injected.length() > 0) return true
        if (obj.optBoolean("is_sponsored", false) || obj.optBoolean("is_ad", false) ||
            obj.optBoolean("sponsored", false)
        ) return true
        val adTag = obj.optJSONObject("ad_tag")
        if (adTag != null && adTag.length() > 0) return true
        return false
    }

    private fun isAdEntry(entry: JSONObject): Boolean {
        if (isAdMarked(entry)) return true
        val adObj = entry.optJSONObject("ad")
        if (adObj != null && adObj.length() > 0) return true
        for (key in arrayOf("media", "media_or_ad", "clips", "clip", "reel", "item")) {
            val wrapper = entry.optJSONObject(key) ?: continue
            if (isAdMarked(wrapper)) return true
            for (innerKey in arrayOf("media", "media_or_ad", "clip", "reel")) {
                val inner = wrapper.optJSONObject(innerKey) ?: continue
                if (isAdMarked(inner)) return true
            }
            val items = wrapper.optJSONArray("items") ?: continue
            for (i in 0 until items.length()) {
                val item = items.optJSONObject(i) ?: continue
                if (isAdMarked(item) || isAdMarked(item.optJSONObject("media"))) return true
            }
        }
        return false
    }

    private fun isFilteredReelType(reelType: String?): Boolean {
        if (reelType.isNullOrEmpty()) return false
        val r = reelType.lowercase()
        return r.contains("netego") || r.contains("suggested") ||
            r == "ad" || r.startsWith("ad_") || r.endsWith("_ad") || r.contains("_ad_")
    }

    private fun filterTimelineDoc(obj: JSONObject): FilterResult {
        val items = obj.optJSONArray("feed_items") ?: return FilterResult(0)
        var removed = 0
        val kept = JSONArray()
        for (i in 0 until items.length()) {
            val item = items.optJSONObject(i)
            if (item == null) {
                kept.put(items.opt(i))
                continue
            }
            val drop = isAdEntry(item) || item.has("stories_netego")
            if (drop) removed++ else kept.put(item)
        }
        if (removed > 0) obj.put("feed_items", kept)
        return FilterResult(removed)
    }

    private fun filterTrayDoc(obj: JSONObject): FilterResult {
        val tray = obj.optJSONArray("tray") ?: return FilterResult(0)
        var removed = 0
        val kept = JSONArray()
        for (i in 0 until tray.length()) {
            val entry = tray.optJSONObject(i)
            if (entry == null) {
                kept.put(tray.opt(i))
                continue
            }
            val drop = isAdEntry(entry) ||
                isFilteredReelType(entry.optString("reel_type", "")) ||
                entry.optJSONObject("user") == null
            if (drop) removed++ else kept.put(entry)
        }
        if (removed > 0) obj.put("tray", kept)
        return FilterResult(removed)
    }

    private fun filterReelsMediaStreamDoc(obj: JSONObject): FilterResult {
        val reels = obj.optJSONObject("reels") ?: return FilterResult(0)
        var removed = 0
        val keys = ArrayList<String>()
        val it = reels.keys()
        while (it.hasNext()) keys.add(it.next())
        for (key in keys) {
            val reel = reels.optJSONObject(key) ?: continue
            val drop = isAdEntry(reel) ||
                isFilteredReelType(reel.optString("reel_type", "")) ||
                reel.optJSONObject("user") == null
            if (drop) {
                reels.remove(key)
                removed++
            }
        }
        return FilterResult(removed)
    }

    private fun filterInjectedReelsDoc(obj: JSONObject): FilterResult {
        val reels = obj.optJSONObject("reels") ?: return FilterResult(0)
        if (reels.length() == 0) return FilterResult(0)
        val removed = reels.length()
        obj.put("reels", JSONObject())
        return FilterResult(removed)
    }

    private fun filterClipsDoc(obj: JSONObject): FilterResult {
        var removedTotal = 0
        for (key in arrayOf("items", "items_with_ads")) {
            val items = obj.optJSONArray(key) ?: continue
            val kept = JSONArray()
            var removed = 0
            for (i in 0 until items.length()) {
                val item = items.optJSONObject(i)
                if (item == null) {
                    kept.put(items.opt(i))
                    continue
                }
                if (isAdEntry(item)) removed++ else kept.put(item)
            }
            if (removed > 0) {
                obj.put(key, kept)
                removedTotal += removed
            }
        }
        return FilterResult(removedTotal)
    }

    private fun filterExploreDoc(obj: JSONObject): FilterResult {
        val sections = obj.optJSONArray("sectional_items") ?: return FilterResult(0)
        var removed = 0
        val keptSections = JSONArray()
        for (s in 0 until sections.length()) {
            val section = sections.optJSONObject(s)
            if (section == null) {
                keptSections.put(sections.opt(s))
                continue
            }
            val layout = section.optJSONObject("layout_content")
            val medias = layout?.optJSONArray("medias")
            if (layout != null && medias != null) {
                val kept = JSONArray()
                var localRemoved = 0
                for (m in 0 until medias.length()) {
                    val media = medias.optJSONObject(m)
                    if (media == null) {
                        kept.put(medias.opt(m))
                        continue
                    }
                    if (isAdEntry(media)) localRemoved++ else kept.put(media)
                }
                if (localRemoved > 0) {
                    layout.put("medias", kept)
                    removed += localRemoved
                }
                if (kept.length() == 0) continue
            }
            keptSections.put(section)
        }
        if (removed > 0) obj.put("sectional_items", keptSections)
        return FilterResult(removed)
    }

    private fun filterAsyncAdsDoc(obj: JSONObject): FilterResult {
        var removed = 0
        for (key in arrayOf("ad_media_items", "netego_media_items")) {
            val arr = obj.optJSONArray(key) ?: continue
            if (arr.length() > 0) {
                removed += arr.length()
                obj.put(key, JSONArray())
            }
        }
        if (removed > 0) obj.put("more_available_ad_media", false)
        return FilterResult(removed)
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
                    // early startup telemetry, so a disabled analytics toggle is honored
                    // even for the first requests of a cold process.
                    val app = param.thisObject as? Context ?: return
                    RomagramPrefs.init(app)
                }

                override fun afterHookedMethod(param: MethodHookParam) {
                    val app = param.thisObject as? Context ?: return
                    RomagramPrefs.init(app)
                    appContextRef = app.applicationContext
                    if (mainProcess) {
                        mainProcessClassLoader?.let { syncOptionalUiHooks(it) }
                        Log.i(TAG, "InstagramAppShell initialized; starting DexKit scan")
                        scheduleDexScan(app, lpparam.appInfo.sourceDir, lpparam.classLoader, force = false)
                    }
                }
            })
        }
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
                        appContextRef = activity.applicationContext
                        currentActivity = WeakReference(activity)
                        registerSettingsReceiver(activity)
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
                                scheduleDexScan(appCtx, appCtx.applicationInfo.sourceDir, act.classLoader, force = true)
                            },
                            onRestart = { restartInstagram(act) }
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
     * place; every hook reads its toggle from SharedPreferences on each call.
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
                                    scheduleDexScan(act.applicationContext, act.applicationInfo.sourceDir, cl, force = true)
                                },
                                onRestart = { restartInstagram(act) }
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
            XposedBridge.hookAllMethods(ImageView::class.java, "setImageResource", object : XC_MethodHook() {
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
            })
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
                        val row = buildRomagramSettingsRow(ctx, cl)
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
        val lang = ctx.resources.configuration.locales.let { locs ->
            if (locs != null && !locs.isEmpty) locs.get(0).language else Locale.getDefault().language
        }.lowercase(Locale.US)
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

    private fun buildRomagramSettingsRow(ctx: Context, cl: ClassLoader): View {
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
            } catch (t: Throwable) {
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
                    scheduleDexScan(act.applicationContext, act.applicationInfo.sourceDir, cl, force = true)
                },
                onRestart = { restartInstagram(act) }
            )
        }
        return row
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
                        if (swipeLocked(param)) {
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
                        if (swipeLocked(param)) {
                            param.result = false
                        }
                    }
                }
            )
        }
    }

    private fun swipeLocked(param: XC_MethodHook.MethodHookParam): Boolean {
        val disabled = RomagramPrefs.isEnabled(RomagramPrefs.KEY_DISABLE_SWIPE)
        val event = param.args.getOrNull(0) as? MotionEvent ?: return disabled
        if (event.actionMasked != MotionEvent.ACTION_DOWN) return disabled
        val container = param.thisObject as? View ?: return disabled
        // The ViewPager2 child is enabled by default. When swipe lock is off
        // and this container was never touched, skip the tree walk and the
        // reflective call entirely. Only react to state changes otherwise.
        val existing = swipeStates[container]
        if (disabled || existing != null) {
            syncSwipePager(container, disabled)
        }
        return disabled
    }

    private fun syncSwipePager(container: View, disabled: Boolean) {
        val desired = !disabled
        val existing = swipeStates[container]
        var pager = existing?.pager?.get()
        if (pager == null) {
            pager = findViewPager2(container) ?: return
            if (existing != null) {
                existing.pager = WeakReference(pager)
                // A new pager starts enabled; force a sync below.
                existing.inputEnabled = null
            }
        }
        val state = existing ?: SwipeState(WeakReference(pager), null).also {
            swipeStates[container] = it
        }
        if (state.inputEnabled == desired) return
        try {
            XposedHelpers.callMethod(pager, "setUserInputEnabled", desired)
            state.inputEnabled = desired
            if (lastPagerLockLogged != disabled) {
                lastPagerLockLogged = disabled
                Log.i(TAG, "Swipe tab pager userInputEnabled=$desired")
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

    /**
     * IG 459 opens bio/caption links via BrowserLiteInMainProcessIGActivity with
     * data https://l.instagram.com/?u=<target> (no ACTION_VIEW, component set).
     * Instander's Main.openNormalBrowser() extracts ?u= and fires a plain
     * ACTION_VIEW + FLAG_ACTIVITY_NEW_TASK to the system browser; we do the same
     * by rewriting the intent before Activity.startActivity runs.
     */
    private fun redirectToExternalBrowser(param: XC_MethodHook.MethodHookParam) {
        if (!RomagramPrefs.isEnabled(RomagramPrefs.KEY_EXTERNAL_BROWSER)) return
        val original = param.args.getOrNull(0) as? Intent ?: return
        val data = original.data ?: return
        val scheme = data.scheme?.lowercase()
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
                        if (!RomagramPrefs.isEnabled(RomagramPrefs.KEY_LINKIFY_COMMENTS)) return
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

    /**
     * Ghost: Stories.
     * IG 459: X.01ga.A0B() returns true when there is nothing to mark as seen.
     * Its caller (X.01gZ.A0W) returns early when A0B() is true, so forcing `true`
     * suppresses the outgoing `media/seen` request (same trick as Instander's
     * TogglesUtil.getStoriesSeen override for IG 300).
     */
    private fun hookGhostStories(cl: ClassLoader) {
        runSafe("X.01ga.A0B stories seen gate") {
            val cls = XposedHelpers.findClass("X.01ga", cl)
            XposedBridge.hookAllMethods(cls, "A0B", object : XC_MethodHook() {
                override fun afterHookedMethod(param: MethodHookParam) {
                    if (RomagramPrefs.isEnabled(RomagramPrefs.KEY_GHOST_STORIES)) {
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

    /**
     * Ghost: Typing.
     * IG 459: X.03Yu.A0R(boolean) sends the `indicate_activity` typing command
     * over MQTT. Skipping it while the toggle is on hides the typing indicator.
     */
    private fun hookGhostTyping(cl: ClassLoader) {
        runSafe("X.03Yu.A0R typing indicator") {
            val cls = XposedHelpers.findClass("X.03Yu", cl)
            XposedBridge.hookAllMethods(cls, "A0R", object : XC_MethodHook() {
                override fun beforeHookedMethod(param: MethodHookParam) {
                    if (!RomagramPrefs.isEnabled(RomagramPrefs.KEY_GHOST_TYPING)) return
                    if (param.args.size == 1 && param.args[0] == true) {
                        param.result = null
                        Log.i(TAG, "Suppressed typing indicator (indicate_activity)")
                    }
                }
            })
        }
    }

    /**
     * Ghost: Direct.
     * IG 459: X.0Arh.A0A(UserSession, 04qL, String, String, String) enqueues
     * the `mark_thread_seen` action (read receipt). Skipping it keeps Direct
     * messages unread on the other side.
     */
    private fun hookGhostDirect(cl: ClassLoader) {
        runSafe("X.0Arh.A0A mark_thread_seen") {
            val cls = XposedHelpers.findClass("X.0Arh", cl)
            XposedBridge.hookAllMethods(cls, "A0A", object : XC_MethodHook() {
                override fun beforeHookedMethod(param: MethodHookParam) {
                    if (!RomagramPrefs.isEnabled(RomagramPrefs.KEY_GHOST_DIRECT)) return
                    if (param.args.size == 5) {
                        param.result = null
                        Log.i(TAG, "Suppressed direct mark_thread_seen")
                    }
                }
            })
        }
    }

    /**
     * Ghost: Live + backup for Ghost: Stories.
     * All IG API requests go through X.08e6.A0O(String format, Object... args),
     * which sets the request path. For Ghost: Live we mirror Instander's
     * GhostMode.getLivesSeen(): the `heartbeat_and_get_viewer_count` format
     * string is replaced with an empty path so viewer heartbeat is not sent.
     * Media seen requests are neutralised the same way as a fallback.
     */
    private fun hookRequestPathFilter(cl: ClassLoader) {
        runSafe("X.08e6.A0O request path filter") {
            val cls = XposedHelpers.findClass("X.08e6", cl)
            XposedBridge.hookAllMethods(cls, "A0O", object : XC_MethodHook() {
                override fun beforeHookedMethod(param: MethodHookParam) {
                    if (param.args.size != 2) return
                    val fmt = param.args[0] as? String ?: return
                    if (fmt.contains("heartbeat_and_get_viewer_count")) {
                        if (RomagramPrefs.isEnabled(RomagramPrefs.KEY_GHOST_LIVE)) {
                            param.args[0] = ""
                            Log.i(TAG, "Neutralized live heartbeat path")
                        }
                    } else if (fmt.contains("media/seen")) {
                        if (RomagramPrefs.isEnabled(RomagramPrefs.KEY_GHOST_STORIES)) {
                            param.args[0] = ""
                            Log.i(TAG, "Neutralized media/seen path")
                        }
                    }
                }
            })
        }
    }

    /**
     * Disable Analytics / telemetry.
     * X.06ju.A01 and X.06jv.A00 build the graph.instagram.com telemetry URLs
     * (logging_client_events / pigeon_nest). Redirecting them to a closed local
     * port means the upload fails immediately without leaving the device.
     */
    private fun hookAnalytics(cl: ClassLoader) {
        runSafe("X.06ju.A01 analytics endpoint") {
            val cls = XposedHelpers.findClass("X.06ju", cl)
            XposedBridge.hookAllMethods(cls, "A01", object : XC_MethodHook() {
                override fun beforeHookedMethod(param: MethodHookParam) {
                    if (!RomagramPrefs.isEnabled(RomagramPrefs.KEY_DISABLE_ANALYTICS, true)) return
                    val pigeon = param.args.size > 1 && param.args[1] == true
                    param.result = if (pigeon) {
                        "$ANALYTICS_SINK_HOST/pigeon_nest"
                    } else {
                        "$ANALYTICS_SINK_HOST/logging_client_events"
                    }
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
                    if (!RomagramPrefs.isEnabled(RomagramPrefs.KEY_DISABLE_ANALYTICS, true)) return
                    if (param.args.size < 2) return
                    val pigeon = param.args[1] == true
                    param.result = if (pigeon) {
                        "$ANALYTICS_SINK_HOST/pigeon_nest"
                    } else {
                        "$ANALYTICS_SINK_HOST/logging_client_events"
                    }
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
            XposedBridge.hookAllConstructors(flCls, object : XC_MethodHook() {
                override fun afterHookedMethod(param: MethodHookParam) {
                    if (!RomagramPrefs.isEnabled(RomagramPrefs.KEY_DISABLE_ANALYTICS, true)) return
                    val fl = param.thisObject ?: return
                    val uri = try {
                        XposedHelpers.getObjectField(fl, "A09") as? URI
                    } catch (t: Throwable) {
                        null
                    } ?: return
                    val raw = uri.toString()
                    if (raw.startsWith(ANALYTICS_SINK_HOST)) return
                    if (!TelemetryUrlMatcher.isTelemetryUrl(raw)) return
                    try {
                        val sink = URI.create("$ANALYTICS_SINK_HOST/blocked")
                        XposedHelpers.setObjectField(fl, "A08", sink)
                        XposedHelpers.setObjectField(fl, "A09", sink)
                        XposedHelpers.setObjectField(fl, "A07", sink.toString())
                        logTelemetryBlocked("tigon", raw)
                    } catch (t: Throwable) {
                        Log.w(TAG, "Telemetry URL rewrite failed: ${t.javaClass.simpleName}: ${t.message}")
                    }
                }
            })
        }
        // MQTT analytics endpoint (X.06BQ.A0S) defaults to graph.facebook.com/logging_client_events.
        runSafe("X.06BQ mqtt analytics endpoint") {
            val cfgCls = XposedHelpers.findClass("X.06BQ", cl)
            XposedBridge.hookAllConstructors(cfgCls, object : XC_MethodHook() {
                override fun afterHookedMethod(param: MethodHookParam) {
                    if (!RomagramPrefs.isEnabled(RomagramPrefs.KEY_DISABLE_ANALYTICS, true)) return
                    val cfg = param.thisObject ?: return
                    val url = try {
                        XposedHelpers.getObjectField(cfg, "A0S") as? String
                    } catch (t: Throwable) {
                        null
                    } ?: return
                    if (url.contains("logging_client_events") || TelemetryUrlMatcher.isTelemetryUrl(url)) {
                        try {
                            XposedHelpers.setObjectField(cfg, "A0S", "$ANALYTICS_SINK_HOST/logging_client_events")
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
                        if (!RomagramPrefs.isEnabled(RomagramPrefs.KEY_DISABLE_ANALYTICS, true)) return
                        param.result = null
                        logTelemetryBlocked("early-ping", label)
                    }
                })
            }
        }
    }

    /**
     * High Quality Upload.
     * IG 459 gates high quality video uploads behind the account setting
     * `high_quality_media_upload` (X.0BW4.A00) and computes video bitrate in
     * X.0gNr.A07(C0fde) (6/9 Mbps depending on share type). When the toggle is
     * enabled we force the setting on and raise transcode bitrate to 12 Mbps.
     */
    private fun hookUploadQuality(cl: ClassLoader) {
        runSafe("X.0BW4 high quality media upload flag") {
            val cls = XposedHelpers.findClass("X.0BW4", cl)
            XposedBridge.hookAllMethods(cls, "A00", object : XC_MethodHook() {
                override fun beforeHookedMethod(param: MethodHookParam) {
                    if (!RomagramPrefs.isEnabled(RomagramPrefs.KEY_HIGH_QUALITY_UPLOAD, true)) return
                    param.result = true
                }
            })
        }
        runSafe("X.0gNr upload video bitrate boost") {
            val cls = XposedHelpers.findClass("X.0gNr", cl)
            XposedBridge.hookAllMethods(cls, "A07", object : XC_MethodHook() {
                override fun afterHookedMethod(param: MethodHookParam) {
                    if (!RomagramPrefs.isEnabled(RomagramPrefs.KEY_HIGH_QUALITY_UPLOAD, true)) return
                    val fde = param.args.getOrNull(0) ?: return
                    val params = try {
                        XposedHelpers.getObjectField(fde, "A02")
                    } catch (t: Throwable) {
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

    // --- Media indexing & download -------------------------------------

    private fun indexMediaAsync(url: String, bytes: ByteArray, requestKey: Any? = null) {
        if (!isIndexableEndpoint(url)) return
        if (requestKey != null) {
            if (indexedResponseOwners.contains(requestKey)) return
            indexedResponseOwners.add(requestKey)
        }
        try {
            indexExecutor.execute {
                try {
                    val text = String(bytes, Charsets.UTF_8)
                    val directoryEndpoint = url.contains("/api/v1/feed/") ||
                        url.contains("/api/v1/clips/") || url.contains("/api/v1/users/") ||
                        url.contains("/api/v1/discover/")
                    var added = 0
                    var start = 0
                    val length = text.length
                    while (start < length) {
                        var end = text.indexOf('\n', start)
                        if (end < 0) end = length
                        if (end > start) {
                            val line = text.substring(start, end)
                            if (line.isNotBlank()) {
                                val hasMediaHints = line.contains("\"image_versions2\"") ||
                                    line.contains("\"video_versions\"") ||
                                    line.contains("\"carousel_media\"")
                                val directorySource = directoryEndpoint && line.contains("\"username\"")
                                if (hasMediaHints || directorySource) {
                                    val root = try {
                                        JSONObject(line)
                                    } catch (t: Throwable) {
                                        null
                                    }
                                    if (root != null) {
                                        if (hasMediaHints) {
                                            val found = ArrayList<MediaEntry>()
                                            walkMedia(root, "", "", found)
                                            for (entry in found) {
                                                putMediaEntry(entry)
                                                added++
                                            }
                                        } else {
                                            collectUsers(root)
                                        }
                                    }
                                }
                            }
                        }
                        start = end + 1
                    }
                    if (added > 0) {
                        val path = url.substringAfter("i.instagram.com", "").substringBefore('?')
                        Log.i(TAG, "Indexed $added media reference(s) from $path (cache=${mediaCacheSize()})")
                    }
                } catch (t: Throwable) {
                    Log.w(TAG, "Media index error: ${t.javaClass.simpleName}: ${t.message}")
                }
            }
        } catch (t: Throwable) {
            Log.w(TAG, "Media index enqueue failed: ${t.javaClass.simpleName}: ${t.message}")
        }
    }

    private fun putUser(id: String, username: String) {
        synchronized(userDirectory) {
            if (userDirectory.containsKey(id)) return
            if (userDirectory.size >= MAX_USER_DIRECTORY) return
            userDirectory[id] = username
        }
    }

    private fun lookupUser(id: String): String? = synchronized(userDirectory) {
        userDirectory[id]
    }

    private fun collectUsers(node: Any?) {
        when (node) {
            is JSONObject -> {
                collectUserNode(node)
                val keys = node.keys()
                while (keys.hasNext()) collectUsers(node.opt(keys.next()))
            }
            is JSONArray -> {
                for (i in 0 until node.length()) collectUsers(node.opt(i))
            }
        }
    }

    private fun collectUserNode(node: JSONObject) {
        val un = node.optString("username", "")
        if (un.isNotEmpty() && !un.startsWith("http")) {
            for (k in USER_ID_KEYS) {
                val v = node.optString(k, "")
                if (v.isNotEmpty() && v != "0") putUser(v, un)
            }
        }
    }

    private fun resolveUserFromObject(u: JSONObject?): String {
        if (u == null) return ""
        val direct = u.optString("username", "")
        if (direct.isNotEmpty()) return direct
        for (k in USER_ID_KEYS) {
            val v = u.optString(k, "")
            if (v.isEmpty() || v == "0") continue
            lookupUser(v)?.let { return it }
            if (v.contains('_')) {
                lookupUser(v.substringBefore('_'))?.let { return it }
            }
        }
        return ""
    }

    private fun walkMedia(node: Any?, inheritedUser: String, inheritedFull: String, out: MutableList<MediaEntry>) {
        when (node) {
            is JSONArray -> {
                for (i in 0 until node.length()) {
                    walkMedia(node.opt(i), inheritedUser, inheritedFull, out)
                }
            }
            is JSONObject -> {
                collectUserNode(node)
                var user = inheritedUser
                var full = inheritedFull
                val u = node.optJSONObject("user")
                if (u != null) {
                    val un = resolveUserFromObject(u)
                    // Keep the inherited (container) owner when present: story items
                    // may carry a different/reshared user inside the item object.
                    if (un.isNotEmpty() && user.isEmpty()) user = un
                    val fn = u.optString("full_name", "")
                    if (fn.isNotEmpty() && full.isEmpty()) full = fn
                }
                val entry = tryBuildMediaEntry(node, user, full)
                if (entry != null) {
                    out.add(entry)
                    // This traversal also feeds the user directory; collect users
                    // from descendants without building nested media duplicates.
                    val childKeys = node.keys()
                    while (childKeys.hasNext()) {
                        val k = childKeys.next()
                        if (k == "client_hints") continue
                        collectUsers(node.opt(k))
                    }
                    return
                }
                val keys = node.keys()
                while (keys.hasNext()) {
                    val k = keys.next()
                    if (k == "client_hints") continue
                    walkMedia(node.opt(k), user, full, out)
                }
            }
        }
    }

    private fun tryBuildMediaEntry(node: JSONObject, user: String, full: String): MediaEntry? {
        // Only real media entries carry media_type; this skips client_hints
        // resource descriptors before doing any candidate URL scanning.
        if (!node.has("media_type")) return null
        val image = bestImageUrl(node.optJSONObject("image_versions2"))
        val video = bestVideoUrl(node.optJSONArray("video_versions"))
        val carousel = node.optJSONArray("carousel_media")
        val hasCarousel = carousel != null && carousel.length() > 0
        if (image == null && video == null && !hasCarousel) return null
        val pk = node.optString("pk", "").ifEmpty {
            node.optString("strong_id__", "")
        }.ifEmpty {
            node.optString("id", "")
        }
        if (pk.isEmpty()) return null
        val slides = ArrayList<MediaSlide>()
        if (hasCarousel) {
            for (i in 0 until carousel!!.length()) {
                val slide = carousel.optJSONObject(i) ?: continue
                val si = bestImageUrl(slide.optJSONObject("image_versions2"))
                val sv = bestVideoUrl(slide.optJSONArray("video_versions"))
                if (si != null || sv != null) slides.add(MediaSlide(si, sv))
            }
        }
        if (slides.isEmpty() && (image != null || video != null)) {
            slides.add(MediaSlide(image, video))
        }
        if (slides.isEmpty()) return null
        val caption = extractCaption(node.opt("caption"))
        val aliases = LinkedHashSet<String>()
        val matchPaths = LinkedHashSet<String>()
        fun addUrlPath(u: String?) {
            if (u.isNullOrEmpty()) return
            if (u.startsWith("http://") || u.startsWith("https://")) {
                matchPaths.add(u.substringBefore('?'))
            }
        }
        fun addCandidates(ivObj: JSONObject?) {
            val cands = ivObj?.optJSONArray("candidates") ?: return
            for (i in 0 until cands.length()) {
                addUrlPath(cands.optJSONObject(i)?.optString("url", ""))
            }
        }
        fun addVideos(vv: JSONArray?) {
            if (vv == null) return
            for (i in 0 until vv.length()) {
                addUrlPath(vv.optJSONObject(i)?.optString("url", ""))
            }
        }
        addCandidates(node.optJSONObject("image_versions2"))
        addVideos(node.optJSONArray("video_versions"))
        if (hasCarousel) {
            for (i in 0 until carousel!!.length()) {
                val slide = carousel.optJSONObject(i) ?: continue
                addCandidates(slide.optJSONObject("image_versions2"))
                addVideos(slide.optJSONArray("video_versions"))
            }
        }
        val owner = user.lowercase(Locale.US)
        if (owner.isNotEmpty() && owner != "unknown") aliases.add(owner)
        fun addAlias(obj: JSONObject?) {
            val un = resolveUserFromObject(obj)
            if (un.isNotEmpty()) aliases.add(un.lowercase(Locale.US))
        }
        addAlias(node.optJSONObject("user"))
        addAlias(node.optJSONObject("owner"))
        for (key in arrayOf("coauthor_producers", "invited_coauthor_producers", "sponsor_tags", "usertags")) {
            val arr = node.optJSONArray(key) ?: continue
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                addAlias(o.optJSONObject("user") ?: o)
            }
        }
        val now = System.currentTimeMillis()
        return MediaEntry(
            key = pk,
            username = user.ifEmpty { "unknown" },
            aliases = aliases,
            fullName = full,
            caption = caption,
            mediaType = node.optInt("media_type", 0),
            imageUrl = image,
            videoUrl = video,
            slides = slides,
            matchPaths = matchPaths,
            order = 0L,
            addedAt = now
        )
    }

    private fun bestImageUrl(iv: JSONObject?): String? {
        if (iv == null) return null
        val cands = iv.optJSONArray("candidates") ?: return null
        var best: String? = null
        var bestArea = -1L
        for (i in 0 until cands.length()) {
            val o = cands.optJSONObject(i) ?: continue
            val url = o.optString("url", "")
            if (url.isEmpty()) continue
            val area = o.optInt("width", 0).toLong() * o.optInt("height", 0).toLong()
            if (area > bestArea) {
                bestArea = area
                best = url
            }
        }
        return best
    }

    private fun bestVideoUrl(videos: JSONArray?): String? {
        if (videos == null) return null
        var best: String? = null
        var bestScore = -1L
        for (i in 0 until videos.length()) {
            val o = videos.optJSONObject(i) ?: continue
            val url = o.optString("url", "")
            if (url.isEmpty()) continue
            val area = o.optInt("width", 0).toLong() * o.optInt("height", 0).toLong()
            val bandwidth = o.optLong("bandwidth", 0L)
            val score = area * 1000 + (bandwidth % 1000)
            if (score > bestScore) {
                bestScore = score
                best = url
            }
        }
        return best
    }

    private fun extractCaption(caption: Any?): String = when (caption) {
        is String -> caption
        is JSONObject -> caption.optString("text", "")
        else -> ""
    }.trim()

    private fun putMediaEntry(entry: MediaEntry) {
        synchronized(mediaCacheLock) {
            mediaCache.remove(entry.key)
            val ordered = entry.copy(order = ++mediaOrder)
            mediaCache[entry.key] = ordered
            while (mediaCache.size > MAX_CACHED_MEDIA) {
                val it = mediaCache.entries.iterator()
                if (it.hasNext()) {
                    it.next()
                    it.remove()
                } else break
            }
        }
    }

    private fun mediaCacheSize(): Int = synchronized(mediaCacheLock) { mediaCache.size }

    private fun attachDownloadButton(activity: Activity) {
        val decor = activity.window?.decorView as? ViewGroup ?: return
        if (decor.findViewWithTag<View>("romagram_dl_fab") != null) return
        val density = activity.resources.displayMetrics.density
        val size = (42 * density).toInt().coerceAtLeast(42)
        val margin = (4 * density).toInt()
        val button = TextView(activity).apply {
            text = "↓"
            textSize = 20f
            gravity = Gravity.CENTER
            setTextColor(Color.WHITE)
            tag = "romagram_dl_fab"
            contentDescription = "Romagram download media"
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.argb(185, 24, 24, 24))
                setStroke((1 * density).toInt().coerceAtLeast(1), Color.argb(170, 255, 255, 255))
            }
            elevation = 8f * density
            setOnClickListener { onDownloadButtonClick(activity) }
        }
        try {
            val lp = FrameLayout.LayoutParams(size, size).apply {
                gravity = Gravity.START or Gravity.CENTER_VERTICAL
                setMargins(margin, 0, 0, 0)
            }
            decor.addView(button, lp)
        } catch (t: Throwable) {
            Log.w(TAG, "Download FAB attach failed: ${t.javaClass.simpleName}: ${t.message}")
        }
    }

    private data class ScoredMedia(val entry: MediaEntry, val score: Int, val order: Long)

    private class VisibleScan {
        val texts = LinkedHashSet<String>()
        val imageUrls = ArrayList<Pair<Long, String>>()
        var hasVideoSurface = false
    }

    /**
     * Collects visible texts, rendered image URLs and video surface presence in
     * one depth-first pass. The old code walked the whole decor view three times
     * and allocated a Rect per visible node, which could stall a tap frame.
     */
    private fun scanVisibleViews(view: View, screenW: Int, screenH: Int, scan: VisibleScan, rect: Rect) {
        if (view.visibility != View.VISIBLE) return
        if (view.tag == "romagram_dl_fab") return
        if (view is ViewGroup) {
            for (i in 0 until view.childCount) {
                scanVisibleViews(view.getChildAt(i), screenW, screenH, scan, rect)
            }
        }
        if (!view.isShown) return
        val cls = view.javaClass.name
        val isText = view is TextView
        val isImage = cls.contains("IgImageView")
        val isTexture = cls.contains("TextureView") || cls.contains("SurfaceView")
        val cdSeq = view.contentDescription
        if (!isText && !isImage && !isTexture && cdSeq.isNullOrBlank()) return
        if (!view.getGlobalVisibleRect(rect)) return
        if (isTexture && !scan.hasVideoSurface &&
            rect.width() > screenW / 4 && rect.height() > screenH / 4
        ) {
            scan.hasVideoSurface = true
        }
        if (rect.width() <= 0 || rect.height() <= 0) return
        if (rect.right <= 0 || rect.bottom <= 0 || rect.left >= screenW || rect.top >= screenH) return
        if (isText) {
            val text = (view as TextView).text?.toString()
            if (!text.isNullOrBlank()) scan.texts.add(text)
        }
        val cd = if (cdSeq != null) cdSeq.toString() else null
        if (!cd.isNullOrBlank() && cd != "Romagram download media") scan.texts.add(cd)
        if (isImage) {
            val area = rect.width().toLong() * rect.height().toLong()
            if (area < (screenW.toLong() * screenH.toLong()) / 12) return
            for (field in arrayOf("A0F", "A0E", "A0D")) {
                val imgUrl = try {
                    XposedHelpers.getObjectField(view, field)
                } catch (t: Throwable) {
                    null
                } ?: continue
                val url = try {
                    XposedHelpers.callMethod(imgUrl, "getUrl") as? String
                } catch (t: Throwable) {
                    null
                }
                if (!url.isNullOrEmpty()) {
                    scan.imageUrls.add(area to url)
                    break
                }
            }
        }
    }

    private fun urlPathKey(url: String): String = url.substringBefore('?').substringBefore('#')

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
        val scan = VisibleScan()
        try {
            scanVisibleViews(decor, screenW, screenH, scan, Rect())
        } catch (t: Throwable) {
            Log.w(TAG, "Visible view scan failed: ${t.message}")
        }
        val visible = scan.texts
        val imageUrLs = scan.imageUrls
        imageUrLs.sortByDescending { it.first }
        val visiblePaths = imageUrLs.map { urlPathKey(it.second) }.toSet()
        val snapshot = synchronized(mediaCacheLock) {
            mediaCache.values.sortedByDescending { it.order }
        }
        // 1) Match by the actually rendered image URL (works for stories/photos even with stale text)
        if (visiblePaths.isNotEmpty()) {
            val urlMatches = snapshot.filter { e -> e.matchPaths.any { visiblePaths.contains(it) } }
            val orderedMatches = ArrayList<MediaEntry>()
            for (pair in imageUrLs) {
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
        val topScreenUrl = imageUrLs.firstOrNull()?.second
        val hasVideoSurface = scan.hasVideoSurface
        if (snapshot.isEmpty()) {
            if (!topScreenUrl.isNullOrEmpty() && !hasVideoSurface) {
                startDirectImageDownload(activity, topScreenUrl)
            } else {
                Toast.makeText(activity, "Romagram: media cache is empty — открой пост/сторис/рилс", Toast.LENGTH_SHORT).show()
            }
            return
        }
        // 2) Fall back to visible-text matching (username/caption) against the media cache
        val scored = scoreCandidates(snapshot, visible.toList())
        Log.i(TAG, "Download tap: cache=${snapshot.size} urls=${imageUrLs.size} video=$hasVideoSurface scored=${scored.take(5).joinToString(",") { "${it.entry.username}:${it.score}" }}")
        if (scored.isEmpty()) {
            if (!topScreenUrl.isNullOrEmpty() && !hasVideoSurface) {
                AlertDialog.Builder(activity)
                    .setTitle("Media on screen")
                    .setItems(arrayOf("Download visible image", "Choose from recent (${snapshot.size})")) { _, which ->
                        if (which == 0) startDirectImageDownload(activity, topScreenUrl)
                        else showMediaChooser(activity, snapshot.take(20), "Choose media (recent)")
                    }
                    .setNegativeButton("Cancel", null)
                    .show()
            } else {
                showMediaChooser(activity, snapshot.take(20), "Choose media (recent)")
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

    private fun scoreCandidates(entries: List<MediaEntry>, visible: List<String>): List<ScoredMedia> {
        if (visible.isEmpty()) return emptyList()
        val lower = visible.map { it.lowercase(Locale.US) }
        val joined = lower.joinToString("\n")
        val result = ArrayList<ScoredMedia>()
        for (e in entries) {
            var score = 0
            var aliasHit = false
            for (alias in e.aliases) {
                if (alias.length < 2) continue
                val hit = if (alias.length >= 4) {
                    lower.any { it.contains(alias) }
                } else {
                    lower.any { it == alias || it.contains(" $alias ") || it.contains("@$alias") }
                }
                if (hit) {
                    aliasHit = true
                    break
                }
            }
            if (aliasHit) score += 100
            val fn = e.fullName.lowercase(Locale.US)
            if (fn.length >= 4 && lower.any { it.contains(fn) }) score += 50
            val cap = e.caption.replace(Regex("\\s+"), " ").trim().lowercase(Locale.US)
            if (cap.length >= 10) {
                val snippet = cap.take(minOf(30, cap.length))
                if (joined.contains(snippet)) {
                    score += 80
                } else if (cap.length > 30) {
                    val start = cap.length / 3
                    val mid = cap.substring(start, minOf(cap.length, start + 20))
                    if (mid.length >= 10 && joined.contains(mid)) score += 50
                }
            }
            if (score > 0) result.add(ScoredMedia(e, score, e.order))
        }
        return result.sortedWith(
            compareByDescending<ScoredMedia> { it.score }.thenByDescending { it.order }
        )
    }

    private fun formatEntryLabel(e: MediaEntry): String {
        val type = when {
            e.slides.size > 1 -> "carousel ${e.slides.size}"
            !e.videoUrl.isNullOrEmpty() -> "video"
            else -> "photo"
        }
        val cap = e.caption.replace(Regex("\\s+"), " ").trim().take(40).ifEmpty { e.key.takeLast(8) }
        return "@${e.username} — $cap [$type]"
    }

    private fun showMediaChooser(activity: Activity, entries: List<MediaEntry>, title: String) {
        if (entries.isEmpty()) return
        val labels = entries.map { formatEntryLabel(it) }.toTypedArray()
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
            .replace(Regex("[^A-Za-z0-9._-]"), "_")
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
                conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
                    connectTimeout = 15000
                    readTimeout = 30000
                    instanceFollowRedirects = true
                    setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 15; Pixel 7) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36")
                    setRequestProperty("Accept", "*/*")
                }
                conn.connect()
                val code = conn.responseCode
                if (code !in 200..299) {
                    Log.w(TAG, "Download HTTP $code for ${URL(urlStr).host}")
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
                Log.i(TAG, "Downloaded $fileName (${URL(urlStr).host})")
                true
            } else {
                val dir = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS), "Romagram")
                if (!dir.exists() && !dir.mkdirs()) return false
                val file = File(dir, fileName)
                conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
                    connectTimeout = 15000
                    readTimeout = 30000
                    instanceFollowRedirects = true
                    setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 15; Pixel 7) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36")
                    setRequestProperty("Accept", "*/*")
                }
                conn.connect()
                val code = conn.responseCode
                if (code !in 200..299) {
                    Log.w(TAG, "Download HTTP $code for ${URL(urlStr).host}")
                    return false
                }
                conn.inputStream.use { input -> file.outputStream().use { output -> input.copyTo(output, 64 * 1024) } }
                MediaScannerConnection.scanFile(ctx, arrayOf(file.absolutePath), arrayOf(mime), null)
                Log.i(TAG, "Downloaded $fileName (${URL(urlStr).host})")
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

    private fun scheduleDexScan(context: Context, apkPath: String, cl: ClassLoader, force: Boolean) {
        bgExecutor.execute {
            try {
                BrandAssets.preload()
            } catch (t: Throwable) {
                Log.w(TAG, "Brand asset preload failed: ${t.javaClass.simpleName}: ${t.message}")
            }
            val report = DexTargets.resolve(context, apkPath, forceRescan = force)
            Log.i(TAG, "DexKit diagnostics ready: ${report.sumOf { it.descriptors.size }} cached match(es)")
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
