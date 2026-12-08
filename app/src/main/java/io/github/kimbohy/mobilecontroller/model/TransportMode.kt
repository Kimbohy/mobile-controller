package io.github.kimbohy.mobilecontroller.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** Par où partent les messages MIDI. */
@Serializable
enum class TransportMode {
    @SerialName("usb") USB,
    @SerialName("wifi") WIFI,
}
