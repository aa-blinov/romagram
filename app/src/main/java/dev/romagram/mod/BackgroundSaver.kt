package dev.romagram.mod

import android.app.job.JobScheduler
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.util.Log

/**
 * Manages OS-level component enablement and pending JobScheduler jobs to
 * reduce background wakeups, wakelocks, CPU, and radio usage. Zero Xposed or
 * DexKit dependencies so this class stays inside the native payload DEX.
 */
object BackgroundSaver {
    private const val TAG = "Romagram"

    val BACKGROUND_SAVER_DISABLEABLE_COMPONENTS: List<String> = listOf(
        "com.instagram.jobscheduler.SchedulerNetworkChangeReceiver",
        "com.instagram.gallery.scanner.MediaScannerWorkerService",
        "com.facebook.errorreporting.lacrima.detector.broadcast.ProtectedLockScreenBroadcastReceiver",
        "com.facebook.errorreporting.lacrima.detector.broadcast.PublicLockScreenBroadcastReceiver",
        "com.instagram.analytics.uploadscheduler.AnalyticsUploadAlarmReceiver",
        "com.facebook.analytics2.fabric.onefabric.OneFabricUploadAlarmReceiver",
        "com.facebook.analytics2.logger.legacy.uploader.AlarmBasedUploadService",
        "com.facebook.analytics2.logger.legacy.uploader.HighPriUploadRetryReceiver",
        "com.google.android.gms.analytics.AnalyticsService",
        "com.google.android.gms.analytics.AnalyticsReceiver",
        "com.facebook.browser.helium.preload.AppZygoteWarmerService",
        "com.instagram.direct.stella.StellaDirectMessagingService",
        "com.meta.wearable.acdc.sdk.service.ACDCRegistrationService",
        "com.facebook.odinusecases.devicestatesnapshot.ig4a.PreloadsFbnsUnlockSignalReceiver",
        "com.instagram.metacasper.receiverfeatures.IgPreloadsFbnsClientSignalStaticBroadcastReceiver",
        "com.instagram.jobscheduler.bgfetch.scheduler.IgBgFetchTaskLifeService",
    )

    // Keep BIND_JOB_SERVICE components enabled in PackageManager because AOSP
    // JobScheduler.schedule() throws IllegalArgumentException ("No such service")
    // when scheduling a disabled JobService. Instead, block scheduling in X.06h4.A04
    // and cancel any already-pending jobs here.
    val BACKGROUND_SAVER_JOB_SERVICES: List<String> = listOf(
        "com.instagram.util.offline.BackgroundPrefetchJobService",
        "com.instagram.jobscheduler.bgfetch.scheduler.IgBgFetchSchedulerService",
        "com.instagram.backgroundsync.BackgroundSyncJobService",
        "com.facebook.papaya.fb.instagram.papaya.PapayaExecutionJobService",
        "com.facebook.common.errorreporting.memory.service.jobschedulercompat.igsvc.DumperUploadService",
        "com.instagram.gallery.scanner.MediaScannerJobService",
        "com.instagram.contacts.ccu.impl.CCUJobService",
        "com.google.android.gms.analytics.AnalyticsJobService",
    )

    val BACKGROUND_SAVER_COMPONENTS: List<String> =
        BACKGROUND_SAVER_DISABLEABLE_COMPONENTS + BACKGROUND_SAVER_JOB_SERVICES

    val FBNS_MQTT_COMPONENTS: List<String> = listOf(
        "com.facebook.rti.push.service.FbnsService",
        "com.facebook.rti.pushv2.inapp.InappFbnsService",
        "com.instagram.push.FbnsInitBroadcastReceiver",
        "com.instagram.notifications.push.fbns.IgPushSdkFbnsReceiverShim",
    )

    private val FBNS_STOPPABLE_SERVICES: List<String> = listOf(
        "com.facebook.rti.push.service.FbnsService",
        "com.facebook.rti.pushv2.inapp.InappFbnsService",
    )

    private val BACKGROUND_SAVER_DISABLEABLE_SET: Set<String> =
        BACKGROUND_SAVER_DISABLEABLE_COMPONENTS.toHashSet()
    private val BACKGROUND_SAVER_JOB_SET: Set<String> = BACKGROUND_SAVER_JOB_SERVICES.toHashSet()
    private val BACKGROUND_SAVER_SET: Set<String> = BACKGROUND_SAVER_COMPONENTS.toHashSet()
    private val FBNS_MQTT_SET: Set<String> = FBNS_MQTT_COMPONENTS.toHashSet()

    data class ApplyStats(
        val disabledCount: Int,
        val changedCount: Int,
        val cancelledJobs: Int,
        val fbnsDisabled: Boolean
    )

    @Volatile
    var lastStats: ApplyStats? = null
        private set

    fun planComponentStates(
        backgroundSaver: Boolean,
        disableFbnsMqtt: Boolean
    ): Map<String, Boolean> {
        val plan = LinkedHashMap<String, Boolean>(
            BACKGROUND_SAVER_COMPONENTS.size + FBNS_MQTT_COMPONENTS.size
        )
        for (name in BACKGROUND_SAVER_DISABLEABLE_COMPONENTS) {
            plan[name] = backgroundSaver
        }
        // Always reset JobServices to DEFAULT so upgrades from 0.3.4-0.3.6 recover cleanly.
        for (name in BACKGROUND_SAVER_JOB_SERVICES) {
            plan[name] = false
        }
        for (name in FBNS_MQTT_COMPONENTS) {
            plan[name] = disableFbnsMqtt
        }
        return plan
    }

    fun shouldCancelJob(
        serviceClassName: String,
        backgroundSaver: Boolean,
        disableFbnsMqtt: Boolean
    ): Boolean {
        if (backgroundSaver && serviceClassName in BACKGROUND_SAVER_SET) return true
        if (disableFbnsMqtt && serviceClassName in FBNS_MQTT_SET) return true
        return false
    }

    fun shouldBlockJobSchedule(
        serviceClassName: String?,
        backgroundSaver: Boolean = RomagramPrefs.isBackgroundSaverEnabled()
    ): Boolean {
        if (!backgroundSaver || serviceClassName.isNullOrEmpty()) return false
        return serviceClassName in BACKGROUND_SAVER_JOB_SET
    }

    fun shouldBlockComponentEnable(
        className: String?,
        backgroundSaver: Boolean = RomagramPrefs.isBackgroundSaverEnabled(),
        disableFbnsMqtt: Boolean = RomagramPrefs.isDisableFbnsMqttEnabled()
    ): Boolean {
        if (className.isNullOrEmpty()) return false
        return (backgroundSaver && className in BACKGROUND_SAVER_DISABLEABLE_SET) ||
            (disableFbnsMqtt && className in FBNS_MQTT_SET)
    }

    fun apply(
        context: Context,
        backgroundSaver: Boolean = RomagramPrefs.isBackgroundSaverEnabled(),
        disableFbnsMqtt: Boolean = RomagramPrefs.isDisableFbnsMqttEnabled()
    ): ApplyStats {
        val appCtx = context.applicationContext ?: context
        val pkg = appCtx.packageName
        val pm = appCtx.packageManager
        val plan = planComponentStates(backgroundSaver, disableFbnsMqtt)

        var disabledCount = 0
        var changedCount = 0

        for ((className, shouldDisable) in plan) {
            try {
                val cn = ComponentName(pkg, className)
                val desiredState = if (shouldDisable) {
                    PackageManager.COMPONENT_ENABLED_STATE_DISABLED
                } else {
                    PackageManager.COMPONENT_ENABLED_STATE_DEFAULT
                }
                val currentState = pm.getComponentEnabledSetting(cn)
                if (currentState != desiredState) {
                    pm.setComponentEnabledSetting(cn, desiredState, PackageManager.DONT_KILL_APP)
                    changedCount++
                }
                if (shouldDisable) disabledCount++
            } catch (t: Throwable) {
                Log.w(TAG, "BackgroundSaver skip $className: ${t.javaClass.simpleName}: ${t.message}")
            }
        }

        var cancelledJobs = 0
        try {
            val scheduler = appCtx.getSystemService(Context.JOB_SCHEDULER_SERVICE) as? JobScheduler
            val pending = scheduler?.allPendingJobs
            if (pending != null) {
                for (job in pending) {
                    val cls = job.service.className
                    if (shouldCancelJob(cls, backgroundSaver, disableFbnsMqtt)) {
                        scheduler.cancel(job.id)
                        cancelledJobs++
                    }
                }
            }
        } catch (t: Throwable) {
            Log.w(TAG, "BackgroundSaver job cancel failed: ${t.javaClass.simpleName}: ${t.message}")
        }

        if (disableFbnsMqtt) {
            for (svc in FBNS_STOPPABLE_SERVICES) {
                try {
                    appCtx.stopService(Intent().setComponent(ComponentName(pkg, svc)))
                } catch (_: Throwable) {
                }
            }
        }

        val stats = ApplyStats(
            disabledCount = disabledCount,
            changedCount = changedCount,
            cancelledJobs = cancelledJobs,
            fbnsDisabled = disableFbnsMqtt
        )
        lastStats = stats
        Log.i(
            TAG,
            "Background saver applied: disabled=${stats.disabledCount}/${plan.size} " +
                "(changed=${stats.changedCount}), jobs cancelled=${stats.cancelledJobs}, fbnsOff=$disableFbnsMqtt"
        )
        return stats
    }
}
