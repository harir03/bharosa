package app.bharosa.core.entry

/**
 * Headsets. While Bharosa is open, or its assistant sheet is up, the headset's
 * button starts listening, and a second press stops it. When a Bluetooth
 * headset is connected, its microphone is used for listening, so an elder can
 * speak from across the room. Pure rules here; app/entry/HeadsetButton.kt
 * wires them to Android.
 */
object HeadsetKeys {
    // android.view.KeyEvent key codes (plain numbers so this stays pure Kotlin).
    const val HEADSETHOOK = 79
    const val MEDIA_PLAY_PAUSE = 85
    const val MEDIA_STOP = 86
    const val MEDIA_PLAY = 126
    const val MEDIA_PAUSE = 127

    /** Presses closer together than this are one press (the same press can come both as a key and from the media session). */
    const val DEBOUNCE_MS = 600L

    enum class Act { START, STOP, NONE }

    fun isHeadsetKey(keyCode: Int): Boolean =
        keyCode == HEADSETHOOK || keyCode == MEDIA_PLAY_PAUSE || keyCode == MEDIA_PLAY || keyCode == MEDIA_PAUSE || keyCode == MEDIA_STOP

    /**
     * What one key event does. Only the first key-down counts (a held button
     * repeats); pause or stop only ever stops; play only ever starts.
     */
    fun act(keyCode: Int, down: Boolean, repeat: Int, listening: Boolean, nowMs: Long, lastMs: Long?): Act {
        if (!isHeadsetKey(keyCode) || !down || repeat > 0) return Act.NONE
        if (lastMs != null && nowMs - lastMs in 0 until DEBOUNCE_MS) return Act.NONE
        return when (keyCode) {
            MEDIA_PAUSE, MEDIA_STOP -> if (listening) Act.STOP else Act.NONE
            MEDIA_PLAY -> if (listening) Act.NONE else Act.START
            else -> if (listening) Act.STOP else Act.START
        }
    }
}

/**
 * Which microphone to listen with when a Bluetooth headset is connected.
 * Android lists its audio devices with a type and an address; this picks the
 * headset one, matching the headset that sent the press when Android names
 * it (Android may mask some address octets as XX).
 */
class HeadsetRoute(private val address: String? = null, private val profile: Int = 0) {

    /** An audio device as Android lists it (AudioDeviceInfo id, type, address). */
    data class Device(val id: Int, val type: Int, val address: String)

    /** The device id to route to, or null to leave the phone's own mic. */
    fun choose(devices: List<Device>, activeId: Int?): Int? {
        val compatible = devices.filter {
            when (profile) {
                PROFILE_HEADSET -> it.type == TYPE_BLUETOOTH_SCO
                PROFILE_LE_AUDIO -> it.type == TYPE_BLE_HEADSET
                else -> it.type == TYPE_BLUETOOTH_SCO || it.type == TYPE_BLE_HEADSET
            }
        }
        val candidates = if (anonymous(address)) compatible else
            compatible.filter { it.address.equals(address, ignoreCase = true) }
                .ifEmpty { compatible.filter { maskedMatch(address.orEmpty(), it.address) } }
        return candidates.singleOrNull()?.id ?: candidates.firstOrNull { it.id == activeId }?.id
    }

    private fun anonymous(a: String?) = a.isNullOrBlank() || a == "02:00:00:00:00:00" || a == "00:00:00:00:00:00"

    private fun maskedMatch(request: String, candidate: String): Boolean {
        if (anonymous(candidate)) return true
        val a = request.split(':'); val b = candidate.split(':')
        return a.size == 6 && b.size == 6 && a.indices.all {
            a[it].equals(b[it], true) || a[it].equals("XX", true) || b[it].equals("XX", true)
        }
    }

    companion object {
        // android.media.AudioDeviceInfo types and android.bluetooth.BluetoothProfile ids.
        const val TYPE_BLUETOOTH_SCO = 7
        const val TYPE_BLE_HEADSET = 26
        const val PROFILE_HEADSET = 1
        const val PROFILE_LE_AUDIO = 22
    }
}
