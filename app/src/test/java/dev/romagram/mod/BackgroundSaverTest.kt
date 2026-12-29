package dev.romagram.mod

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BackgroundSaverTest {
    @Test
    fun componentListsAreExactDisjointAndDuplicateFree() {
        val bg = BackgroundSaver.BACKGROUND_SAVER_COMPONENTS
        val fbns = BackgroundSaver.FBNS_MQTT_COMPONENTS
        assertEquals(24, bg.size)
        assertEquals(4, fbns.size)
        assertEquals(bg.size, bg.toSet().size)
        assertEquals(fbns.size, fbns.toSet().size)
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
        assertEquals(24, bgOnly.values.count { it })
        assertEquals(4, bgOnly.values.count { !it })
        for (name in BackgroundSaver.BACKGROUND_SAVER_COMPONENTS) {
            assertTrue(bgOnly[name] == true)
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
        assertEquals(28, bothOn.values.count { it })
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
    fun shouldBlockComponentEnableMatchesEnabledTiers() {
        val bgComp = "com.instagram.util.offline.BackgroundPrefetchJobService"
        val fbnsComp = "com.facebook.rti.pushv2.inapp.InappFbnsService"
        val safeComp = "com.instagram.notifications.push.fcm.IgFirebaseMessagingService"

        assertFalse(BackgroundSaver.shouldBlockComponentEnable(null, true, true))
        assertFalse(BackgroundSaver.shouldBlockComponentEnable("", true, true))
        assertFalse(BackgroundSaver.shouldBlockComponentEnable(safeComp, true, true))

        assertFalse(BackgroundSaver.shouldBlockComponentEnable(bgComp, false, false))
        assertTrue(BackgroundSaver.shouldBlockComponentEnable(bgComp, true, false))
        assertFalse(BackgroundSaver.shouldBlockComponentEnable(bgComp, false, true))
        assertTrue(BackgroundSaver.shouldBlockComponentEnable(bgComp, true, true))

        assertFalse(BackgroundSaver.shouldBlockComponentEnable(fbnsComp, false, false))
        assertFalse(BackgroundSaver.shouldBlockComponentEnable(fbnsComp, true, false))
        assertTrue(BackgroundSaver.shouldBlockComponentEnable(fbnsComp, false, true))
        assertTrue(BackgroundSaver.shouldBlockComponentEnable(fbnsComp, true, true))
    }
}
