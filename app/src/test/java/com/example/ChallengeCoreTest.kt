package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.ChallengeDatabase
import com.example.data.local.SavingEntryEntity
import com.example.data.repository.ChallengeRepository
import com.example.data.repository.SaveResult
import com.example.util.ChallengeConstants
import com.example.util.CsvExporter
import com.example.util.CurrencyFormatter
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ChallengeCoreTest {

    private lateinit var database: ChallengeDatabase
    private lateinit var repository: ChallengeRepository

    @Before
    fun setup() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        database = Room.inMemoryDatabaseBuilder(context, ChallengeDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repository = ChallengeRepository(database.savingDao())
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun targetAmountMatchesExactSum1To365() {
        assertEquals(66_795, ChallengeConstants.TOTAL_TARGET_AMOUNT)
        assertEquals((1..365).sum(), ChallengeConstants.TOTAL_TARGET_AMOUNT)
    }

    @Test
    fun indianCurrencyFormattingUsesRupeeSymbolAndIndianGrouping() {
        val formatted = CurrencyFormatter.formatInr(66_795)
        assertTrue("Expected ₹66,795 in '$formatted'", formatted.contains("66,795") && formatted.contains("₹"))
    }

    @Test
    fun repositorySupportsFlexibleSavingBlocksDuplicatesAndValidatesRange() = runTest {
        assertEquals(SaveResult.InvalidAmount, repository.saveAmount(0, 1000L))
        assertEquals(SaveResult.InvalidAmount, repository.saveAmount(366, 1000L))

        assertEquals(SaveResult.Success, repository.saveAmount(10, 1000L, "Coffee"))
        assertEquals(SaveResult.Success, repository.saveAmount(150, 2000L, "Lunch"))
        assertEquals(SaveResult.Success, repository.saveAmount(365, 3000L, "Bonus"))

        // Duplicate blocked
        assertEquals(SaveResult.AlreadySaved, repository.saveAmount(150, 4000L, "Duplicate"))

        val saved = repository.getAllEntriesOnce()
        assertEquals(3, saved.size)
        assertEquals(525, saved.sumOf { it.amount })

        // Undo makes amount available again
        assertTrue(repository.undoAmount(150))
        assertEquals(2, repository.getAllEntriesOnce().size)
        assertEquals(SaveResult.Success, repository.saveAmount(150, 5000L, "Re-saved"))

        // Reset clears all
        repository.resetAll()
        assertTrue(repository.getAllEntriesOnce().isEmpty())
    }

    @Test
    fun csvExporterEscapesQuotesAndCalculatesCumulativeTotals() {
        val entries = listOf(
            SavingEntryEntity(amount = 10, savedAtMillis = 1_700_000_000_000L, note = "Day \"one\""),
            SavingEntryEntity(amount = 150, savedAtMillis = 1_700_086_400_000L, note = "Saved, bonus")
        )
        val csv = CsvExporter.buildCsvContent(entries)
        assertTrue(csv.contains("Amount (INR),Saved Date & Time,Note,Cumulative Total (INR)"))
        assertTrue(csv.contains("\"Day \"\"one\"\"\",10"))
        assertTrue(csv.contains("\"Saved, bonus\",160"))
    }
}
