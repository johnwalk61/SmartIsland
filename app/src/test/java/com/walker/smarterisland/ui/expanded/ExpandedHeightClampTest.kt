package com.walker.smarterisland.ui.expanded

import androidx.compose.ui.unit.dp
import com.walker.smarterisland.model.IslandMode
import org.junit.Assert.assertEquals
import org.junit.Test

class ExpandedHeightClampTest {

    @Test
    fun userCeilingCapsEveryMode() {
        assertEquals(300.dp, clampCardHeightForMode(IslandMode.Notification, 500.dp, maxHeightDp = 300.dp))
        assertEquals(250.dp, clampCardHeightForMode(IslandMode.Music, 500.dp, maxHeightDp = 250.dp))
        assertEquals(200.dp, clampCardHeightForMode(null, 500.dp, maxHeightDp = 200.dp))
    }

    @Test
    fun modeCapStillAppliesBelowTheCeiling() {
        assertEquals(300.dp, clampCardHeightForMode(IslandMode.Music, 500.dp, maxHeightDp = 400.dp))
        assertEquals(180.dp, clampCardHeightForMode(IslandMode.Timer, 500.dp, maxHeightDp = 400.dp))
    }

    @Test
    fun heightInsideTheRangeIsUntouched() {
        assertEquals(200.dp, clampCardHeightForMode(IslandMode.Notification, 200.dp, maxHeightDp = 600.dp))
    }
}
