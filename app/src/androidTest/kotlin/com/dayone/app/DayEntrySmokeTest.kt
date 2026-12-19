package com.dayone.app

import androidx.compose.runtime.getValue
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.dayone.app.data.local.DayOneDatabase
import com.dayone.app.data.repository.DayOneRepositoryImpl
import com.dayone.app.domain.usecase.ManageFeedingSlotUseCase
import com.dayone.app.domain.usecase.ResolveWeightCarryForwardUseCase
import com.dayone.app.domain.usecase.SaveDayRecordUseCase
import com.dayone.app.ui.dayentry.DayEntryScreen
import com.dayone.app.ui.dayentry.DayEntryViewModel
import com.dayone.app.ui.theme.DayOneTheme
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate

/**
 * Compose UI smoke test exercising logging diaper counts and weight on [DayEntryScreen] and
 * verifying persistence through [DayEntryViewModel] and an in-memory Room database.
 */
@RunWith(AndroidJUnit4::class)
class DayEntrySmokeTest {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var database: DayOneDatabase
    private lateinit var repository: DayOneRepositoryImpl

    @Before
    fun setUp() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        database = Room.inMemoryDatabaseBuilder(context, DayOneDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repository = DayOneRepositoryImpl(database.dayOneDao())
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun logDiaperAndWeight_andSaveRecord_persistsToRoom() {
        val testDate = LocalDate.of(2026, 12, 19)
        val viewModel = DayEntryViewModel(
            initialDate = testDate,
            repository = repository,
            manageFeedingSlot = ManageFeedingSlotUseCase(repository),
            saveDayRecord = SaveDayRecordUseCase(repository),
            resolveWeightCarryForward = ResolveWeightCarryForwardUseCase(),
        )

        composeRule.setContent {
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()
            DayOneTheme {
                DayEntryScreen(
                    uiState = uiState,
                    onBack = {},
                    onSelectDate = viewModel::onSelectDate,
                    onOpenAddSlot = viewModel::onOpenAddSlotDialog,
                    onOpenEditSlot = viewModel::onOpenEditSlotDialog,
                    onDismissSlotDialog = viewModel::onDismissSlotDialog,
                    onSaveSlot = viewModel::onSaveSlot,
                    onDeleteSlot = viewModel::onDeleteSlot,
                    onToggleUrineChecked = viewModel::onToggleUrineChecked,
                    onUrineCountChange = viewModel::onUrineCountChange,
                    onToggleStoolChecked = viewModel::onToggleStoolChecked,
                    onStoolCountChange = viewModel::onStoolCountChange,
                    onWeightGramsChange = viewModel::onWeightGramsChange,
                    onClearTodayWeight = viewModel::onClearTodayWeight,
                    onSaveRecord = viewModel::onSaveRecord,
                    onDismissFeedback = viewModel::onDismissFeedback,
                    onDismissRecordAlerts = viewModel::onDismissRecordAlerts,
                )
            }
        }

        composeRule.onNodeWithContentDescription("Αύξηση Ούρηση")
            .performScrollTo()
            .performClick()

        composeRule.onNodeWithText("Νέα σημερινή ζύγιση (γραμμάρια)")
            .performScrollTo()
            .performTextReplacement("3450")

        composeRule.onNodeWithContentDescription("Αποθήκευση").performClick()
        composeRule.waitForIdle()

        val persisted = runBlocking {
            repository.observeDayRecord(testDate).first()
        }
        assertNotNull(persisted)
        assertEquals(1, persisted!!.urineCount)
        assertEquals(3450f, persisted.weightGrams!!, 0.01f)
        assertTrue(persisted.isActualWeightMeasurement)
    }
}
