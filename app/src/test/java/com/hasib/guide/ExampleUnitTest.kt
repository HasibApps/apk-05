package com.hasib.guide

import com.hasib.guide.data.BengaliFormatter
import com.hasib.guide.data.GuideStore
import com.hasib.guide.data.ThemeMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ExampleUnitTest {

    @Test
    fun `bengali formatter converts digits and MB accurately`() {
        assertEquals("২৪", BengaliFormatter.digits(24))
        assertEquals("০", BengaliFormatter.digits(0))
        assertEquals("১.৫", BengaliFormatter.formatMb((1.5 * 1_048_576).toLong()))
    }

    @Test
    fun `theme mode resolves from key with fallback`() {
        assertEquals(ThemeMode.DARK, ThemeMode.fromKey("dark"))
        assertEquals(ThemeMode.LIGHT, ThemeMode.fromKey("light"))
        assertEquals(ThemeMode.SYSTEM, ThemeMode.fromKey("unknown"))
    }

    @Test
    fun `guide store defines all 13 HSC subjects with single ICT paper`() {
        val subjects = GuideStore.SUBJECTS
        assertEquals(13, subjects.size)
        assertTrue(subjects.contains("বাংলা ১ম পত্র"))
        assertTrue(subjects.contains("বাংলা ২য় পত্র"))
        assertTrue(subjects.contains("ইংরেজি ১ম পত্র"))
        assertTrue(subjects.contains("ইংরেজি ২য় পত্র"))
        assertTrue(subjects.contains("আইসিটি"))
        assertFalse(subjects.contains("আইসিটি ১ম পত্র"))
        assertFalse(subjects.contains("আইসিটি ২য় পত্র"))
        assertTrue(subjects.contains("পদার্থবিজ্ঞান ১ম পত্র"))
        assertTrue(subjects.contains("পদার্থবিজ্ঞান ২য় পত্র"))
        assertTrue(subjects.contains("রসায়ন ১ম পত্র"))
        assertTrue(subjects.contains("রসায়ন ২য় পত্র"))
        assertTrue(subjects.contains("জীববিজ্ঞান ১ম পত্র"))
        assertTrue(subjects.contains("জীববিজ্ঞান ২য় পত্র"))
        assertTrue(subjects.contains("উচ্চতর গণিত ১ম পত্র"))
        assertTrue(subjects.contains("উচ্চতর গণিত ২য় পত্র"))
    }

    @Test
    fun `guide store defines all 9 top-level categories including ACS Compact 2027`() {
        val categories = GuideStore.CATEGORIES
        assertEquals(9, categories.size)
        assertEquals("acs_compact_2027", GuideStore.DEFAULT_CATEGORY)
        assertTrue(categories.contains("hsc_qb_2027"))
        assertTrue(categories.contains("acs_compact_2027"))
        assertTrue(categories.contains("science_books"))
        assertTrue(categories.contains("panjeree_2027"))
        assertTrue(categories.contains("royal_2027"))
        assertTrue(categories.contains("parallel_text_2027"))
        assertTrue(categories.contains("lecture_2027"))
        assertTrue(categories.contains("science_group_guide"))
        assertTrue(categories.contains("acs_cycle_2027"))
    }

    @Test
    fun `sha256 produces 64-char hex digest and verifies admin credentials`() {
        val digest = GuideStore.sha256("test")
        assertEquals(64, digest.length)
        assertEquals(64, GuideStore.ADMIN_HASH.length)
        assertEquals(GuideStore.ADMIN_HASH, GuideStore.sha256("hasib99"))
        assertTrue(GuideStore.verifyAdmin("hasib@gmail.com", "hasib99"))
        assertTrue(GuideStore.verifyAdmin("Hasib@Gmail.Com ", "hasib99"))
        assertFalse(GuideStore.verifyAdmin("other@gmail.com", "hasib99"))
        assertFalse(GuideStore.verifyAdmin("hasib@gmail.com", "wrong"))
        assertEquals(9, GuideStore.DEFAULT_CATEGORIES.size)
        assertEquals(13, GuideStore.DEFAULT_SUBJECTS.size)
    }
}
