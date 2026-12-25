// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.micheledg.openvolume.audio

import android.media.AudioDeviceInfo
import android.media.MediaRouter

/** What kind of output media plays on; it picks the icon and the fallback name. */
enum class OutputKind { Phone, Wired, Bluetooth, Usb, Other }

/** The output media plays on: its kind and the device's own name, if it has a useful one. */
data class Output(val kind: OutputKind, val name: String?)

/** True for what usually plays in the ears; Android does not tell a Bluetooth speaker apart. */
val Output?.isHeadphones: Boolean
    get() = this?.kind in setOf(OutputKind.Wired, OutputKind.Bluetooth, OutputKind.Usb)

/**
 * Tells one pair of headphones, or car, from another; null for the phone itself. The device's name
 * is not kept, only a number made from it.
 */
val Output.deviceKey: String?
    get() = if (!isHeadphones) null else kind.name + name?.let { "-" + it.hashCode().toUInt().toString(16) }.orEmpty()

/** Maps an [AudioDeviceInfo] type to the kind of output it is. */
fun outputKindFor(deviceType: Int): OutputKind = when (deviceType) {
    AudioDeviceInfo.TYPE_BUILTIN_SPEAKER,
    AudioDeviceInfo.TYPE_BUILTIN_EARPIECE,
    AudioDeviceInfo.TYPE_BUILTIN_SPEAKER_SAFE,
    -> OutputKind.Phone

    AudioDeviceInfo.TYPE_WIRED_HEADPHONES,
    AudioDeviceInfo.TYPE_WIRED_HEADSET,
    AudioDeviceInfo.TYPE_LINE_ANALOG,
    AudioDeviceInfo.TYPE_LINE_DIGITAL,
    -> OutputKind.Wired

    AudioDeviceInfo.TYPE_BLUETOOTH_A2DP,
    AudioDeviceInfo.TYPE_BLUETOOTH_SCO,
    AudioDeviceInfo.TYPE_HEARING_AID,
    AudioDeviceInfo.TYPE_BLE_HEADSET,
    AudioDeviceInfo.TYPE_BLE_SPEAKER,
    AudioDeviceInfo.TYPE_BLE_BROADCAST,
    -> OutputKind.Bluetooth

    AudioDeviceInfo.TYPE_USB_DEVICE,
    AudioDeviceInfo.TYPE_USB_HEADSET,
    AudioDeviceInfo.TYPE_USB_ACCESSORY,
    -> OutputKind.Usb

    else -> OutputKind.Other
}

/** The same mapping for the legacy [MediaRouter] route types, used before Android 13. */
fun outputKindForRoute(routeDeviceType: Int): OutputKind = when (routeDeviceType) {
    MediaRouter.RouteInfo.DEVICE_TYPE_BLUETOOTH -> OutputKind.Bluetooth
    MediaRouter.RouteInfo.DEVICE_TYPE_SPEAKER -> OutputKind.Phone
    else -> OutputKind.Other
}
