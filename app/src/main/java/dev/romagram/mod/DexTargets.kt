package dev.romagram.mod

import android.content.Context
import android.os.Build
import android.util.Log
import org.luckypray.dexkit.DexKitBridge
import org.luckypray.dexkit.result.MethodData

data class DexTargetResult(
    val name: String,
    val descriptors: List<String>
)

object DexTargets {
    private const val TAG = "Romagram"

    const val TARGET_LIVE_HEARTBEAT = "live_heartbeat"
    const val TARGET_STORIES_SEEN = "stories_seen"
    const val TARGET_TYPING = "typing_indicator"
    const val TARGET_ANALYTICS = "analytics_logging"
    const val TARGET_CAROUSEL = "carousel_start"
    const val TARGET_DIRECT_SEEN = "direct_seen"

    private val queries: Map<String, List<String>> = linkedMapOf(
        TARGET_LIVE_HEARTBEAT to listOf("heartbeat_and_get_viewer_count"),
        TARGET_STORIES_SEEN to listOf("media/seen"),
        TARGET_TYPING to listOf("indicate_activity"),
        TARGET_ANALYTICS to listOf("logging_client_events"),
        TARGET_CAROUSEL to listOf("main_feed_carousel_starting_media_id"),
        TARGET_DIRECT_SEEN to listOf("direct_v2/threads", "seen"),
    )

    @Volatile
    var lastReport: List<DexTargetResult> = emptyList()
        private set

    /** Load cached DexKit descriptors for this APK version without loading libdexkit.so. */
    fun loadCachedIfAvailable(context: Context): List<DexTargetResult> {
        val versionCode = getVersionCode(context)
        if (RomagramPrefs.getCachedVersion() != versionCode) return emptyList()
        val cached = queries.keys.mapNotNull { name ->
            val set = RomagramPrefs.getCachedTarget(name) ?: return@mapNotNull null
            DexTargetResult(name, set.toList().sorted())
        }
        if (cached.size == queries.size) {
            lastReport = cached
            Log.i(TAG, "Loaded DexKit cache for versionCode=$versionCode")
            return cached
        }
        return emptyList()
    }

    fun resolve(context: Context, apkPath: String, forceRescan: Boolean = false): List<DexTargetResult> {
        val versionCode = getVersionCode(context)
        if (!forceRescan) {
            val cached = loadCachedIfAvailable(context)
            if (cached.isNotEmpty()) return cached
        }

        val results = mutableListOf<DexTargetResult>()
        try {
            System.loadLibrary("dexkit")
            DexKitBridge.create(apkPath).use { bridge ->
                // Cap native worker threads to avoid thermal/battery spikes during manual rescans.
                val threads = minOf(2, Runtime.getRuntime().availableProcessors()).coerceAtLeast(1)
                bridge.setThreadNum(threads)
                for ((name, needles) in queries) {
                    val found: List<MethodData> = bridge.findMethod {
                        matcher {
                            usingStrings(*needles.toTypedArray())
                        }
                    }
                    // Keep concise descriptor format: LX/...;->method(params)ret
                    val descriptors = found
                        .take(12)
                        .map { it.descriptor }
                        .distinct()
                        .sorted()
                    results += DexTargetResult(name, descriptors)
                    RomagramPrefs.setCachedTarget(name, descriptors.toSet())
                    Log.i(TAG, "DexKit [$name]: ${found.size} match(es) (cached ${descriptors.size})")
                    descriptors.take(5).forEach { Log.i(TAG, "  • $it") }
                }
            }
            RomagramPrefs.setCachedVersion(versionCode)
        } catch (t: Throwable) {
            Log.e(TAG, "DexKit scan failed: ${t.javaClass.simpleName}: ${t.message}", t)
        }
        lastReport = results
        return results
    }

    private fun getVersionCode(context: Context): Long {
        val info = context.packageManager.getPackageInfo(context.packageName, 0)
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            info.longVersionCode
        } else {
            @Suppress("DEPRECATION")
            info.versionCode.toLong()
        }
    }
}
