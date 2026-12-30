package com.example

import com.example.data.model.AlertCategory
import com.example.data.model.AlertPriority
import com.example.domain.SmartNotificationParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SmartNotificationParserTest {

    @Test
    fun detectsPostponedExamWithDateAndTime() {
        val result = SmartNotificationParser.parse(
            title = "Department Notice",
            body = "CS201 midterm postponed to tomorrow 10:30 AM in Hall B",
        )
        assertTrue(result.isImportant)
        assertTrue(
            result.category == AlertCategory.EXAM || result.category == AlertCategory.CLASS_UPDATE,
        )
        assertEquals(AlertPriority.CRITICAL, result.priority)
        val dateText = result.extractedDateText
        assertNotNull(dateText)
        assertTrue(dateText!!.contains("Tomorrow"))
        assertTrue(dateText.contains("10:30 AM"))
    }

    @Test
    fun detectsBeneficialOfferPercentageAndExpiry() {
        val result = SmartNotificationParser.parse(
            title = "Student Deal",
            body = "Get 50% off certification voucher, offer expires tomorrow",
        )
        assertTrue(result.isImportant)
        assertEquals(AlertCategory.OFFER, result.category)
        assertEquals(AlertPriority.CRITICAL, result.priority)
        assertNotNull(result.extractedDateText)
    }

    @Test
    fun detectsScholarshipFeeWaiver() {
        val result = SmartNotificationParser.parse(
            title = "Financial Aid",
            body = "Merit scholarship fee waiver last date 15 Jan",
        )
        assertTrue(result.isImportant)
        assertEquals(AlertCategory.OFFER, result.category)
        assertNotNull(result.extractedDateText)
    }

    @Test
    fun detectsMeetingWithTime() {
        val result = SmartNotificationParser.parse(
            title = "Advisor Sync",
            body = "Project advisor Google Meet tomorrow at 3:15 PM",
        )
        assertTrue(result.isImportant)
        assertEquals(AlertCategory.MEETING, result.category)
        assertTrue(result.extractedDateText!!.contains("3:15 PM"))
    }

    @Test
    fun detectsBanglishPostponedClassAndTime() {
        val result = SmartNotificationParser.parse(
            title = "CR Group",
            body = "Kal sokal 10 tay class hobe na, exam pichano hoyeche",
        )
        assertTrue(result.isImportant)
        assertEquals(AlertCategory.CLASS_UPDATE, result.category)
        assertEquals(AlertPriority.CRITICAL, result.priority)
        val dateText = result.extractedDateText
        assertNotNull(dateText)
        assertTrue(dateText!!.contains("Tomorrow"))
        assertTrue(dateText.contains("10:00 AM"))
    }

    @Test
    fun detectsBanglaMeetingWithBengaliDigits() {
        val result = SmartNotificationParser.parse(
            title = "টিম গ্রুপ",
            body = "কাল বিকাল ৪ টায় মিটিং আছে",
        )
        assertTrue(result.isImportant)
        assertEquals(AlertCategory.MEETING, result.category)
        val dateText = result.extractedDateText
        assertNotNull(dateText)
        assertTrue(dateText!!.contains("Tomorrow"))
        assertTrue(dateText.contains("4:00 PM"))
    }

    @Test
    fun detectsBanglaBeneficialOffer() {
        val result = SmartNotificationParser.parse(
            title = "অফার",
            body = "স্টুডেন্ট অফার: ৫০% ছাড় আগামীকাল পর্যন্ত",
        )
        assertTrue(result.isImportant)
        assertEquals(AlertCategory.OFFER, result.category)
        assertEquals(AlertPriority.CRITICAL, result.priority)
        assertNotNull(result.extractedDateText)
    }

    @Test
    fun detectsBanglaDeadlineWithMonth() {
        val result = SmartNotificationParser.parse(
            title = "নোটিশ",
            body = "বৃত্তি ফর্ম জমা দেওয়ার শেষ তারিখ ১৫ জানুয়ারি",
        )
        assertTrue(result.isImportant)
        assertNotNull(result.extractedDateText)
        assertTrue(result.extractedDateText!!.contains("Jan 15"))
    }

    @Test
    fun blocksFacebookReactionNoise() {
        val result = SmartNotificationParser.parse(
            title = "Facebook",
            body = "Sarah reacted to your photo",
        )
        assertTrue(result.isMutedNoise)
        assertEquals(false, result.isImportant)
    }

    @Test
    fun blocksWeatherForecastEvenWithDateAndTime() {
        val result = SmartNotificationParser.parse(
            title = "Weather",
            body = "Mostly cloudy today, 28°C. Heavy rain expected tomorrow at 3 PM",
        )
        assertTrue(result.isMutedNoise)
        assertEquals(false, result.isImportant)
    }

    @Test
    fun keepsCriticalExamEvenIfRainMentioned() {
        val result = SmartNotificationParser.parse(
            title = "Dept Notice",
            body = "Exam postponed tomorrow due to heavy rain",
        )
        assertEquals(false, result.isMutedNoise)
        assertTrue(result.isImportant)
        assertEquals(AlertPriority.CRITICAL, result.priority)
    }

    @Test
    fun blocksBanglaWeatherAndReactionNoise() {
        val weather = SmartNotificationParser.parse(
            title = "আবহাওয়া",
            body = "আজকে বৃষ্টির পূর্বাভাস রয়েছে",
        )
        val reaction = SmartNotificationParser.parse(
            title = "Facebook",
            body = "রহিম আপনার পোস্টে রিয়াক্ট দিয়েছেন",
        )
        assertTrue(weather.isMutedNoise)
        assertTrue(reaction.isMutedNoise)
    }

    @Test
    fun suggestsCleanMutePhraseForReaction() {
        val suggestions = SmartNotificationParser.suggestTrainPhrases(
            title = "Facebook",
            body = "Sarah reacted to your photo",
        )
        assertTrue(suggestions.contains("reacted to your"))
    }
}
