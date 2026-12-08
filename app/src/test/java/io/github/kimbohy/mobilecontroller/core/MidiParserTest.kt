package io.github.kimbohy.mobilecontroller.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MidiParserTest {

    private fun bytes(vararg v: Int) = ByteArray(v.size) { v[it].toByte() }
    private fun parse(vararg v: Int) = MidiParser.controlChanges(bytes(*v))

    @Test
    fun fragmented_usb_cc_and_running_status_survive_interleaved_clock() {
        val parser = MidiParser()
        assertTrue(parser.feed(bytes(0xb4, 12, 0xf8)).isEmpty())
        assertEquals(listOf(ControlChangeEvent(5, 12, 77)), parser.feed(bytes(77, 13)))
        assertEquals(listOf(ControlChangeEvent(5, 13, 78)), parser.feed(bytes(0xfa, 78)))
        assertTrue(MidiParser.controlChanges(bytes(13, 78)).isEmpty())
    }

    @Test
    fun a_single_control_change_is_parsed() {
        assertEquals(listOf(ControlChangeEvent(1, 12, 64)), parse(0xB0, 12, 64))
    }

    @Test
    fun the_channel_is_counted_from_1_to_16() {
        assertEquals(1, parse(0xB0, 1, 1).single().channel)
        assertEquals(16, parse(0xBF, 1, 1).single().channel)
    }

    @Test
    fun several_messages_in_one_buffer_are_all_parsed() {
        val result = parse(0xB0, 12, 10, 0xB0, 13, 20, 0xB1, 14, 30)
        assertEquals(
            listOf(ControlChangeEvent(1, 12, 10), ControlChangeEvent(1, 13, 20), ControlChangeEvent(2, 14, 30)),
            result,
        )
    }

    @Test
    fun running_status_reuses_the_previous_status_byte() {
        val result = parse(0xB0, 12, 10, 13, 20, 14, 30)
        assertEquals(listOf(12, 13, 14), result.map { it.cc })
        assertEquals(listOf(10, 20, 30), result.map { it.value })
        assertTrue(result.all { it.channel == 1 })
    }

    @Test
    fun note_on_and_other_messages_are_ignored() {
        assertTrue(parse(0x90, 60, 100).isEmpty())          // note on
        assertTrue(parse(0xC0, 5).isEmpty())                // program change (1 octet de données)
        assertTrue(parse(0xE0, 0, 64).isEmpty())            // pitch bend
    }

    @Test
    fun a_program_change_does_not_shift_the_parsing_of_the_next_message() {
        assertEquals(listOf(ControlChangeEvent(1, 12, 64)), parse(0xC0, 5, 0xB0, 12, 64))
    }

    @Test
    fun realtime_clock_bytes_between_messages_are_skipped() {
        assertEquals(listOf(ControlChangeEvent(1, 12, 64)), parse(0xF8, 0xB0, 12, 64, 0xF8))
    }

    @Test
    fun a_sysex_is_skipped_entirely() {
        assertEquals(
            listOf(ControlChangeEvent(1, 12, 64)),
            parse(0xF0, 0x7D, 0x4D, 0x43, 0x02, 0xF7, 0xB0, 12, 64),
        )
    }

    @Test
    fun a_truncated_message_is_ignored_without_crashing() {
        assertTrue(parse(0xB0, 12).isEmpty())
        assertTrue(parse(0xB0).isEmpty())
    }

    @Test
    fun orphan_data_bytes_are_ignored() {
        assertEquals(listOf(ControlChangeEvent(1, 12, 64)), parse(5, 6, 0xB0, 12, 64))
    }

    @Test
    fun a_message_interrupted_by_a_new_status_byte_does_not_produce_a_wrong_event() {
        assertTrue(parse(0xB0, 0x90, 0x3C, 0x40).isEmpty())   // CC tronqué puis note on
        assertTrue(parse(0xB0, 0x0C, 0x90, 0x3C, 0x40).isEmpty())
    }

    @Test
    fun a_valid_message_after_an_interrupted_one_is_still_parsed() {
        assertEquals(listOf(ControlChangeEvent(1, 12, 64)), parse(0xB0, 0xB0, 12, 64))
    }

    @Test
    fun an_empty_buffer_gives_nothing() {
        assertTrue(MidiParser.controlChanges(ByteArray(0)).isEmpty())
    }

    @Test
    fun random_garbage_never_throws() {
        val random = java.util.Random(42)
        repeat(2000) {
            val data = ByteArray(random.nextInt(20)).also { random.nextBytes(it) }
            MidiParser.controlChanges(data) // ne doit jamais lever d'exception
        }
    }

    @Test
    fun the_parser_reads_what_the_engine_writes() {
        val message = MidiMessages.controlChange(channel = 5, cc = 40, value = 127)
        assertEquals(listOf(ControlChangeEvent(5, 40, 127)), MidiParser.controlChanges(message))
    }
}
