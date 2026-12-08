package io.github.kimbohy.mobilecontroller.core

/**
 * Battement de cœur entre le téléphone et le pont. Ce sont des SysEx de la plage « non commerciale »
 * (0x7D) suivis de « MC » : le pont ne les transmet jamais au VST.
 * Doivent rester identiques à bridge/mc_bridge.py.
 */
object WifiProtocol {
    val PING = byteArrayOf(0xF0.toByte(), 0x7D, 0x4D, 0x43, 0x01, 0xF7.toByte())
    val PONG = byteArrayOf(0xF0.toByte(), 0x7D, 0x4D, 0x43, 0x02, 0xF7.toByte())

    fun isControl(data: ByteArray): Boolean =
        data.size >= 4 && (0 until 4).all { data[it] == PING[it] }

    fun isPing(data: ByteArray): Boolean = data.contentEquals(PING)
    fun isPong(data: ByteArray): Boolean = data.contentEquals(PONG)
}
