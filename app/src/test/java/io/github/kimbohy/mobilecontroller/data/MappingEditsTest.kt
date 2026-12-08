package io.github.kimbohy.mobilecontroller.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MappingEditsTest {

    private val base = Settings(midiChannel = 5, mappingProfileId = "setbfree")

    @Test
    fun a_new_cc_is_stored_as_an_override() {
        val s = MappingEdits.withCc(base, "db16", cc = 90, profileCc = 70)
        assertEquals(mapOf("db16" to 90), s.ccOverrides)
    }

    @Test
    fun going_back_to_the_profile_cc_removes_the_override() {
        val modified = MappingEdits.withCc(base, "db16", 90, 70)
        val back = MappingEdits.withCc(modified, "db16", 70, 70)
        assertTrue(back.ccOverrides.isEmpty())
    }

    @Test
    fun a_cc_override_is_clamped() {
        assertEquals(127, MappingEdits.withCc(base, "db16", 999, 70).ccOverrides["db16"])
        assertEquals(0, MappingEdits.withCc(base, "db16", -4, 70).ccOverrides["db16"])
    }

    @Test
    fun inverting_like_the_profile_means_following_the_profile() {
        assertNull(MappingEdits.withInvert(base, invert = true, profileInvert = true).invertDrawbars)
        assertEquals(false, MappingEdits.withInvert(base, invert = false, profileInvert = true).invertDrawbars)
    }

    @Test
    fun choosing_a_profile_clears_the_previous_modifications() {
        val modified = MappingEdits.withInvert(MappingEdits.withCc(base, "db16", 90, 70), false, true)
        val s = MappingEdits.withProfile(modified, "ni-b4")
        assertEquals("ni-b4", s.mappingProfileId)
        assertTrue(s.ccOverrides.isEmpty())
        assertNull(s.invertDrawbars)
    }

    @Test
    fun reset_removes_every_modification_but_keeps_the_profile_and_other_settings() {
        val modified = MappingEdits.withInvert(MappingEdits.withCc(base, "db16", 90, 70), false, true)
        val s = MappingEdits.reset(modified)
        assertTrue(s.ccOverrides.isEmpty())
        assertNull(s.invertDrawbars)
        assertEquals("setbfree", s.mappingProfileId)
        assertEquals(5, s.midiChannel)
    }

    @Test
    fun hasChanges_is_true_only_when_there_is_something_to_cancel() {
        assertFalse(MappingEdits.hasChanges(base))
        assertTrue(MappingEdits.hasChanges(MappingEdits.withCc(base, "db16", 90, 70)))
        assertTrue(MappingEdits.hasChanges(MappingEdits.withInvert(base, false, true)))
        assertFalse(MappingEdits.hasChanges(MappingEdits.reset(MappingEdits.withCc(base, "db16", 90, 70))))
    }
}
