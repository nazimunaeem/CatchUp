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
        assertNotNull(result.extractedDateText)
        assertTrue(result.extractedDateText!!.contains("Tomorrow"))
        assertTrue(result.extractedDateText!!.contains("10:30 AM"))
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
}
