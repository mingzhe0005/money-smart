package com.moneysmart.app

import com.moneysmart.app.data.local.entity.AccountEntity
import com.moneysmart.app.data.local.entity.AccountType
import com.moneysmart.app.data.local.entity.CategoryEntity
import com.moneysmart.app.data.local.entity.CategoryType
import com.moneysmart.app.data.local.entity.TransactionEntity
import com.moneysmart.app.data.local.entity.TransactionType
import com.moneysmart.app.data.repository.HabitLearningEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class HabitLearningTest {

    @Test
    fun extractsFrequentMerchantHabitsAndMatchesIncomingNotification() {
        val accounts = listOf(
            AccountEntity(id = 1L, name = "OCBC", type = AccountType.BANK, currency = "SGD"),
            AccountEntity(id = 2L, name = "PayLah", type = AccountType.E_WALLET, currency = "SGD")
        )
        val categories = listOf(
            CategoryEntity(id = 10L, name = "🍿Snacks", type = CategoryType.EXPENSE),
            CategoryEntity(id = 11L, name = "🍜 Food", type = CategoryType.EXPENSE)
        )

        val history = listOf(
            TransactionEntity(id = 1, type = TransactionType.EXPENSE, amount = 3.58, currency = "SGD", baseAmount = 3.58, accountId = 1L, categoryId = 10L, merchant = "luckin coffee"),
            TransactionEntity(id = 2, type = TransactionType.EXPENSE, amount = 4.20, currency = "SGD", baseAmount = 4.20, accountId = 1L, categoryId = 10L, merchant = "Luckin Coffee"),
            TransactionEntity(id = 3, type = TransactionType.EXPENSE, amount = 6.60, currency = "SGD", baseAmount = 6.60, accountId = 2L, categoryId = 11L, merchant = "koufu"),
            TransactionEntity(id = 4, type = TransactionType.EXPENSE, amount = 7.20, currency = "SGD", baseAmount = 7.20, accountId = 2L, categoryId = 11L, merchant = "Koufu")
        )

        val habits = HabitLearningEngine.extractTopHabits(history, accounts, categories)
        assertEquals(2, habits.size)

        val selected = HabitLearningEngine.selectRelevantHabitsForNotification(
            habits = habits,
            appName = "OCBC Digital",
            title = "Card Payment",
            text = "SGD 3.90 paid at LUCKIN COFFEE SINGAPORE"
        )
        assertTrue(selected.isNotEmpty())
        assertEquals("luckin coffee", selected.first().keyword)
        assertEquals(10L, selected.first().categoryId)

        val promptSection = HabitLearningEngine.buildHabitPromptSection(selected)
        assertTrue(promptSection.contains("luckin coffee"))
        assertTrue(promptSection.contains("🍿Snacks"))
        assertTrue(promptSection.contains("OCBC"))
    }

    @Test
    fun suggestPayeesAndNotesPrioritizesPrefixFrequencyRecencyAndPayeeMatch() {
        val now = 1_700_000_000_000L
        val txs = listOf(
            TransactionEntity(
                id = 1L, type = TransactionType.EXPENSE, amount = 4.5, currency = "SGD",
                accountId = 1L, categoryId = 10L, merchant = "grabfood", note = "Chicken rice",
                timestamp = now - 5_000L
            ),
            TransactionEntity(
                id = 2L, type = TransactionType.EXPENSE, amount = 5.5, currency = "SGD",
                accountId = 1L, categoryId = 10L, merchant = "GrabFood", note = "Lunch bento",
                timestamp = now - 1_000L
            ),
            TransactionEntity(
                id = 3L, type = TransactionType.EXPENSE, amount = 12.0, currency = "SGD",
                accountId = 1L, categoryId = 11L, merchant = "McGrab", note = "Supper fries",
                timestamp = now - 2_000L
            ),
            TransactionEntity(
                id = 4L, type = TransactionType.EXPENSE, amount = 6.0, currency = "SGD",
                accountId = 1L, categoryId = 12L, merchant = "Starbucks", note = "Iced latte",
                timestamp = now - 3_000L
            ),
            TransactionEntity(
                id = 5L, type = TransactionType.EXPENSE, amount = 9.0, currency = "SGD",
                accountId = 1L, categoryId = 10L, merchant = "GrabMart", note = "Milk & fruit",
                timestamp = now - 4_000L, isDeleted = true
            )
        )

        // Prefix match ("GrabFood") ranks ahead of substring match ("McGrab"), deleted ("GrabMart") excluded
        val payeeSuggestions = HabitLearningEngine.suggestPayees(txs, query = "grab", txType = TransactionType.EXPENSE)
        assertEquals(listOf("GrabFood", "McGrab"), payeeSuggestions.map { it.text })
        assertEquals(2, payeeSuggestions.first().count)
        assertEquals(10L, payeeSuggestions.first().topCategoryId)

        // Exact match is suppressed when query matches the selected text
        val exactOnly = HabitLearningEngine.suggestPayees(txs, query = "GrabFood", txType = TransactionType.EXPENSE)
        assertTrue(exactOnly.isEmpty())

        // Empty query returns recent/frequent notes; filtering by merchant prioritizes notes used with that payee
        val notesForGrab = HabitLearningEngine.suggestNotes(
            transactions = txs,
            query = "",
            merchantFilter = "grabfood",
            txType = TransactionType.EXPENSE
        )
        assertEquals(listOf("Lunch bento", "Chicken rice"), notesForGrab.take(2).map { it.text })

        val noteSearch = HabitLearningEngine.suggestNotes(txs, query = "lat", txType = TransactionType.EXPENSE)
        assertEquals(listOf("Iced latte"), noteSearch.map { it.text })
    }
}
