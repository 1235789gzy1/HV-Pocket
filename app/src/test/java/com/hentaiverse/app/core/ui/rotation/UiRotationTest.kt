package com.hentaiverse.app.core.ui.rotation

import org.junit.Assert.assertEquals
import org.junit.Test

class UiRotationTest {

    @Test
    fun sensorToUiRotation_mapsAllQuadrantsCorrectly() {
        assertEquals(0, sensorToUiRotation(0))
        // 手机顺时针旋转 90°（左侧朝上）→ 控件需逆时针旋转 -90° 保持正向
        assertEquals(-90, sensorToUiRotation(90))
        // 手机倒置 → 控件旋转 180°
        assertEquals(180, sensorToUiRotation(180))
        // 手机逆时针旋转 90°（右侧朝上）→ 控件需顺时针旋转 +90° 保持正向
        assertEquals(90, sensorToUiRotation(270))
    }

    @Test
    fun snapOrientationWithHysteresis_preventsDiagonalJitter() {
        // 当前吸附在 0°，在 59° 以内保持 0°
        assertEquals(0, snapOrientationWithHysteresis(50, 0))
        assertEquals(0, snapOrientationWithHysteresis(310, 0))
        // 超过 60° 阈值才切换到 90° / 270°
        assertEquals(90, snapOrientationWithHysteresis(65, 0))
        assertEquals(270, snapOrientationWithHysteresis(295, 0))
        // 从 90° 回到 35°（偏离 55° < 60°）保持 90°，回到 25° 才切回 0°
        assertEquals(90, snapOrientationWithHysteresis(35, 90))
        assertEquals(0, snapOrientationWithHysteresis(25, 90))
    }

    @Test
    fun nearestTargetAngle_takesShortestPathWithout270Spin() {
        // 从 -90° 到 180° 应走 -90° → -180°（差值 -90°），而不是绕 +270°
        assertEquals(-180f, nearestTargetAngle(-90f, 180f), 0.001f)
        // 从 +90° 到 180° 应走 +90° → +180°
        assertEquals(180f, nearestTargetAngle(90f, 180f), 0.001f)
        // 从 -180° 回到 +90° 应走 -180° → -270°（等价于 +90°，步长 -90°）
        assertEquals(-270f, nearestTargetAngle(-180f, 90f), 0.001f)
        // 从 -270° 回到 0° 应走 -270° → -360°（等价于 0°，步长 -90°）
        assertEquals(-360f, nearestTargetAngle(-270f, 0f), 0.001f)
    }
}
