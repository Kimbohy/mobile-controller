package io.github.kimbohy.tirety.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WifiTests {

    // ---------- WifiTarget ----------

    @Test
    fun a_valid_address_and_port_are_accepted() {
        assertEquals(WifiTarget("192.168.1.20", 9000), WifiTarget.parse("192.168.1.20", "9000"))
    }

    @Test
    fun spaces_around_the_input_are_trimmed() {
        assertEquals(WifiTarget("pc.local", 9001), WifiTarget.parse("  pc.local ", " 9001 "))
    }

    @Test
    fun an_empty_address_is_rejected() {
        assertNull(WifiTarget.parse("", "9000"))
        assertNull(WifiTarget.parse("   ", "9000"))
    }

    @Test
    fun an_address_with_inner_spaces_is_rejected() {
        assertNull(WifiTarget.parse("192.168.1. 20", "9000"))
    }

    @Test
    fun ports_outside_1_to_65535_are_rejected() {
        assertNull(WifiTarget.parse("pc", "0"))
        assertNull(WifiTarget.parse("pc", "65536"))
        assertNull(WifiTarget.parse("pc", "-5"))
    }

    @Test
    fun a_non_numeric_port_is_rejected() {
        assertNull(WifiTarget.parse("pc", "abc"))
        assertNull(WifiTarget.parse("pc", ""))
    }

    @Test
    fun the_port_limits_are_accepted() {
        assertEquals(1, WifiTarget.parse("pc", "1")?.port)
        assertEquals(65535, WifiTarget.parse("pc", "65535")?.port)
    }

    @Test
    fun pairing_accepts_the_versioned_bridge_address() {
        assertEquals(WifiTarget("192.168.1.42", 9000), WifiTarget.fromPairingCode("tirety://bridge/v1/192.168.1.42/9000"))
        assertEquals(WifiTarget("10.0.2.2", 65535), WifiTarget.fromPairingCode("tirety://bridge/v1/10.0.2.2/65535"))
    }

    @Test
    fun unrelated_and_malformed_codes_are_rejected() {
        val prefix = "tirety://bridge/v1/"
        val invalid = listOf("127.0.0.1/9000", "224.0.0.1/9000", "0.0.0.0/1", "10.0.0.256/1",
            "10.0.00.2/1", "10.0.0.1/0", "10.0.0.1/65536", "10.0.0.1/9000?x", "pc.local/9000")
        invalid.forEach { assertNull(it, WifiTarget.fromPairingCode(prefix + it)) }
        for (code in listOf("", "https://example.com", "tirety://bridge/v2/10.0.0.1/9000")) {
            assertNull(code, WifiTarget.fromPairingCode(code))
        }
    }

    // ---------- WifiProtocol ----------

    private fun hex(b: ByteArray) = b.joinToString(" ") { "%02X".format(it.toInt() and 0xFF) }

    @Test
    fun the_ping_and_pong_frames_match_the_bridge() {
        assertEquals("F0 7D 4D 43 01 F7", hex(WifiProtocol.PING))
        assertEquals("F0 7D 4D 43 02 F7", hex(WifiProtocol.PONG))
    }

    @Test
    fun ping_and_pong_are_recognised_only_for_exact_frames() {
        assertTrue(WifiProtocol.isPing(WifiProtocol.PING))
        assertTrue(WifiProtocol.isPong(WifiProtocol.PONG))
        assertFalse(WifiProtocol.isPong(WifiProtocol.PING))
        assertFalse(WifiProtocol.isPing(byteArrayOf(0xB0.toByte(), 12, 64)))
    }

    // ---------- LocalNetworkPermission ----------

    @Test
    fun the_permission_is_requested_only_on_android_17_with_target_37() {
        assertTrue(LocalNetworkPermission.mustBeRequested(sdkInt = 37, targetSdk = 37))
        assertFalse(LocalNetworkPermission.mustBeRequested(sdkInt = 37, targetSdk = 36))
        assertFalse(LocalNetworkPermission.mustBeRequested(sdkInt = 36, targetSdk = 37))
        assertFalse(LocalNetworkPermission.mustBeRequested(sdkInt = 34, targetSdk = 34))
    }
}
