package com.moneysmart.app

import com.moneysmart.app.notification.NotificationProcessor
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NotificationRetryLogicTest {

    @Test
    fun `isLikelyOfflineError detects DNS and background network errors cleanly`() {
        assertTrue(
            NotificationProcessor.isLikelyOfflineError(
                "Network error: Unable to resolve host \"generativelanguage.googleapis.com\": No address associated with hostname"
            )
        )
        assertTrue(NotificationProcessor.isLikelyOfflineError("Network error: timeout"))
        assertFalse(NotificationProcessor.isLikelyOfflineError("Gemini free-tier rate limit reached (429)"))
        assertFalse(NotificationProcessor.isLikelyOfflineError("Invalid API key or request (403)"))
        assertFalse(NotificationProcessor.isLikelyOfflineError(null))
    }

    @Test
    fun `detectSummaryOrDigestReason ignores YouTrip recap and statement emails but keeps live alerts`() {
        val youTripSummary = NotificationProcessor.detectSummaryOrDigestReason(
            appName = "Gmail",
            title = "YouTrip",
            text = "Summary of your recent online purchases & ATM withdrawals\n" +
                "Review your latest transactions\n" +
                "Hello YouTrooper,\n" +
                "Thank you for using YouTrip! Here\u2019s a summary of your online purchases and ATM withdrawals in the last 24 hours. " +
                "The times shown are based on Singapore Time (UTC+8). CHAGEE M SDN. BHD.~33-3 JLN METRO"
        )
        assertNotNull(youTripSummary)

        assertNotNull(
            NotificationProcessor.detectSummaryOrDigestReason(
                appName = "Gmail",
                title = "Bank Alert",
                text = "Your monthly e-statement is ready for viewing."
            )
        )
        assertNotNull(
            NotificationProcessor.detectSummaryOrDigestReason(
                appName = "Gmail",
                title = "Daily transaction summary",
                text = "Here is a summary of your card transactions from yesterday."
            )
        )
        assertNotNull(
            NotificationProcessor.detectSummaryOrDigestReason(
                appName = "Gmail",
                title = "Activity recap",
                text = "You made 3 purchases in the past 24 hours."
            )
        )

        // Real-time single-transaction alerts must NOT be filtered out
        assertNull(
            NotificationProcessor.detectSummaryOrDigestReason(
                appName = "YouTrip",
                title = "Payment Successful",
                text = "You paid MYR 16.90 at CHAGEE M SDN. BHD."
            )
        )
        assertNull(
            NotificationProcessor.detectSummaryOrDigestReason(
                appName = "Gmail",
                title = "OCBC Bank",
                text = "Card Transaction Alert: SGD 6.50 was charged to your card (-0624) at COFFEE SHOP."
            )
        )
        assertNull(
            NotificationProcessor.detectSummaryOrDigestReason(
                appName = "Google Wallet",
                title = "COFFEE SHOP",
                text = "SGD 6.50 with Debit Card"
            )
        )
        assertNull(
            NotificationProcessor.detectSummaryOrDigestReason(
                appName = "MariBank",
                title = "Transfer Received",
                text = "You received SGD 20.00 via FAST."
            )
        )
    }
}
