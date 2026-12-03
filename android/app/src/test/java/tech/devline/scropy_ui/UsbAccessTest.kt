package tech.devline.scropy_ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class UsbAccessTest {
    @Test fun grantingPermissionChangesTheSnapshotWithoutReconnectingTheDevice() {
        val attached = listOf("aura-1", "aura-2")
        val before = usbAccessSnapshot(attached) { false }
        val after = usbAccessSnapshot(attached) { it == "aura-1" }

        assertNotEquals(before, after)
        assertEquals(listOf(true, false), after.map { it.granted })
        assertEquals(before, usbAccessSnapshot(attached) { false })
        assertTrue(usbAccessSnapshot(emptyList<String>()) { true }.isEmpty())
    }

    @Test fun onlyTheCurrentPermissionDialogCanDeliverAResultOnce() {
        val requests = UsbPermissionRequest()
        val results = mutableListOf<Pair<String, Boolean>>()
        val old = requests.begin { results += "detached" to it }
        val current = requests.begin { results += "current" to it }

        requests.complete(old, true)
        requests.complete(null, true)
        assertTrue(results.isEmpty())
        requests.complete(current, false)
        requests.complete(current, true)
        assertEquals(listOf("current" to false), results)

        val closed = requests.begin { results += "closed" to it }
        requests.clear()
        requests.complete(closed, true)
        assertEquals(listOf("current" to false), results)
    }
}
