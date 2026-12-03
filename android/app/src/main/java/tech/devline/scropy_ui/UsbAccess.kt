package tech.devline.scropy_ui

import java.util.UUID

internal data class UsbDeviceAccess<T>(val device: T, val granted: Boolean)

internal fun <T> usbAccessSnapshot(devices: List<T>, hasPermission: (T) -> Boolean) =
    devices.map { UsbDeviceAccess(it, hasPermission(it)) }

/** Only the current Android permission dialog may deliver its result. */
internal class UsbPermissionRequest {
    private var pending: Pair<String, (Boolean) -> Unit>? = null

    fun begin(onResult: (Boolean) -> Unit): String =
        UUID.randomUUID().toString().also { pending = it to onResult }

    fun complete(id: String?, granted: Boolean) {
        val (expectedId, onResult) = pending ?: return
        if (id != expectedId) return
        pending = null
        onResult(granted)
    }

    fun clear() { pending = null }
}
