package com.mojaloss.app

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NotificationAccessTest {
    @Test fun promptsOnAndroid13WhenOff() = assertTrue(NotificationAccess.shouldRequest(33, enabled = false))
    @Test fun neverPromptsWhenOn() = assertFalse(NotificationAccess.shouldRequest(35, enabled = true))
    @Test fun noRuntimePromptBeforeAndroid13() = assertFalse(NotificationAccess.shouldRequest(32, enabled = false))
}
