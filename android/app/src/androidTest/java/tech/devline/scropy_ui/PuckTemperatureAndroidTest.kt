package tech.devline.scropy_ui

import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class PuckTemperatureAndroidTest {
    @Test fun streamStatisticsAndThermalParserInitializeOnAndroid() {
        assertEquals(
            listOf("USB 接続中", "1280×800", "59.8fps 2.43Mbps"),
            streamStatisticsParts("USB 接続中", "1280 × 800\n受信 59.8fps / 映像 2.43Mbps"),
        )
        val readings = """
            Cached temperatures:
                Temperature{mValue=49.5, mType=3, mName=VIRTUAL-SKIN, mStatus=0}
            Current temperatures from HAL:
                Temperature{mValue=35.8, mType=3, mName=VIRTUAL-SKIN, mStatus=0}
            Current cooling devices from HAL:
        """.trimIndent()
        assertEquals("Puck 36°C", puckTemperatureLabel(parseLivePuckTemperature(readings)))
        assertNull(parseLivePuckTemperature(""))
    }
}
