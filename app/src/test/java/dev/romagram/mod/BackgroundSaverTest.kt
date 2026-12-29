package dev.romagram.mod

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BackgroundSaverTest {
    @Test
    fun componentListsAreExactDisjointAndDuplicateFree() {
        val disableable = BackgroundSaver.BACKGROUND_SAVER_DISABLEABLE_COMPONENTS
        val jobServices = BackgroundSaver.BACKGROUND_SAVER_JOB_SERVICES
        val bg = BackgroundSaver.BACKGROUND_SAVER_COMPONENTS
        val fbns = BackgroundSaver.FBNS_MQTT_COMPONENTS
        assertEquals(16, disableable.size)
        assertEquals(8, jobServices.size)
        assertEquals(24, bg.size)
        assertEquals(4, fbns.size)
        assertEquals(disableable.size, disableable.toSet().size)
        assertEquals(jobServices.size, jobServices.toSet().size)
        assertEquals(bg.size, bg.toSet().size)
        assertEquals(fbns.size, fbns.toSet().size)
        assertTrue(disableable.toSet().intersect(jobServices.toSet()).isEmpty())
        assertEquals(bg.toSet(), disableable.toSet() + jobServices.toSet())
        assertTrue(bg.toSet().intersect(fbns.toSet()).isEmpty())
    }

    @Test
    fun criticalComponentsAreNeverDisabled() {
        val all = (BackgroundSaver.BACKGROUND_SAVER_COMPONENTS + BackgroundSaver.FBNS_MQTT_COMPONENTS).toSet()
        val mustKeep = listOf(
            "com.instagram.notifications.push.fcm.IgFirebaseMessagingService",
            "com.facebook.pushlite.tokenprovider.fcm.PushLiteFirebaseMessagingService",
            "com.facebook.analytics2.logger.service.LollipopUploadSafeService",
            "com.instagram.pendingmedia.service.impl.RetryUploadingBroadcastReceiver",
            "com.instagram.rtc.connectionservice.RtcConnectionService"
        )
        for (component in mustKeep) {
            assertFalse("must never disable $component", component in all)
        }
    }

    @Test
    fun planComponentStatesCoversAllFlagCombinations() {
        val bothOff = BackgroundSaver.planComponentStates(backgroundSaver = false, disableFbnsMqtt = false)
        assertEquals(28, bothOff.size)
        assertTrue(bothOff.values.none { it })

        val bgOnly = BackgroundSaver.planComponentStates(backgroundSaver = true, disableFbnsMqtt = false)
        assertEquals(16, bgOnly.values.count { it })
        assertEquals(12, bgOnly.values.count { !it })
        for (name in BackgroundSaver.BACKGROUND_SAVER_DISABLEABLE_COMPONENTS) {
            assertTrue(bgOnly[name] == true)
        }
        // JobServices stay enabled in PackageManager to avoid JobScheduler IllegalArgumentException.
        for (name in BackgroundSaver.BACKGROUND_SAVER_JOB_SERVICES) {
            assertFalse("JobService must stay enabled: $name", bgOnly[name] == true)
        }
        for (name in BackgroundSaver.FBNS_MQTT_COMPONENTS) {
            assertFalse(bgOnly[name] == true)
        }

        val fbnsOnly = BackgroundSaver.planComponentStates(backgroundSaver = false, disableFbnsMqtt = true)
        assertEquals(4, fbnsOnly.values.count { it })
        assertEquals(24, fbnsOnly.values.count { !it })
        for (name in BackgroundSaver.FBNS_MQTT_COMPONENTS) {
            assertTrue(fbnsOnly[name] == true)
        }

        val bothOn = BackgroundSaver.planComponentStates(backgroundSaver = true, disableFbnsMqtt = true)
        assertEquals(20, bothOn.values.count { it })
        for (name in BackgroundSaver.BACKGROUND_SAVER_JOB_SERVICES) {
            assertFalse("JobService must stay enabled even with both flags: $name", bothOn[name] == true)
        }
    }

    @Test
    fun shouldCancelJobMatchesEnabledTiers() {
        val bgJob = "com.instagram.util.offline.BackgroundPrefetchJobService"
        val fbnsJob = "com.facebook.rti.push.service.FbnsService"
        val safeJob = "com.facebook.analytics2.logger.service.LollipopUploadSafeService"

        assertFalse(BackgroundSaver.shouldCancelJob(bgJob, false, false))
        assertTrue(BackgroundSaver.shouldCancelJob(bgJob, true, false))
        assertFalse(BackgroundSaver.shouldCancelJob(bgJob, false, true))

        assertFalse(BackgroundSaver.shouldCancelJob(fbnsJob, false, false))
        assertFalse(BackgroundSaver.shouldCancelJob(fbnsJob, true, false))
        assertTrue(BackgroundSaver.shouldCancelJob(fbnsJob, false, true))

        assertFalse(BackgroundSaver.shouldCancelJob(safeJob, true, true))
    }

    @Test
    fun shouldBlockJobScheduleMatchesJobServices() {
        val safeJob = "com.facebook.analytics2.logger.service.LollipopUploadSafeService"
        assertFalse(BackgroundSaver.shouldBlockJobSchedule(null, true))
        assertFalse(BackgroundSaver.shouldBlockJobSchedule("", true))
        assertFalse(BackgroundSaver.shouldBlockJobSchedule(safeJob, true))
        for (svc in BackgroundSaver.BACKGROUND_SAVER_JOB_SERVICES) {
            assertTrue("should block schedule for $svc", BackgroundSaver.shouldBlockJobSchedule(svc, true))
            assertFalse("should allow schedule when off for $svc", BackgroundSaver.shouldBlockJobSchedule(svc, false))
        }
        for (comp in BackgroundSaver.BACKGROUND_SAVER_DISABLEABLE_COMPONENTS) {
            assertFalse(BackgroundSaver.shouldBlockJobSchedule(comp, true))
        }
    }

    @Test
    fun shouldBlockComponentEnableMatchesEnabledTiers() {
        val bgComp = "com.instagram.jobscheduler.SchedulerNetworkChangeReceiver"
        val fbnsComp = "com.facebook.rti.pushv2.inapp.InappFbnsService"
        val safeComp = "com.instagram.notifications.push.fcm.IgFirebaseMessagingService"

        assertFalse(BackgroundSaver.shouldBlockComponentEnable(null, true, true))
        assertFalse(BackgroundSaver.shouldBlockComponentEnable("", true, true))
        assertFalse(BackgroundSaver.shouldBlockComponentEnable(safeComp, true, true))

        assertFalse(BackgroundSaver.shouldBlockComponentEnable(bgComp, false, false))
        assertTrue(BackgroundSaver.shouldBlockComponentEnable(bgComp, true, false))
        assertFalse(BackgroundSaver.shouldBlockComponentEnable(bgComp, false, true))
        assertTrue(BackgroundSaver.shouldBlockComponentEnable(bgComp, true, true))

        // JobServices are never blocked from being re-enabled.
        for (svc in BackgroundSaver.BACKGROUND_SAVER_JOB_SERVICES) {
            assertFalse(BackgroundSaver.shouldBlockComponentEnable(svc, true, true))
        }

        assertFalse(BackgroundSaver.shouldBlockComponentEnable(fbnsComp, false, false))
        assertFalse(BackgroundSaver.shouldBlockComponentEnable(fbnsComp, true, false))
        assertTrue(BackgroundSaver.shouldBlockComponentEnable(fbnsComp, false, true))
        assertTrue(BackgroundSaver.shouldBlockComponentEnable(fbnsComp, true, true))
    }
}
