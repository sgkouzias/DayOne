package com.dayone.app.ui.calendar

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.dayone.app.domain.formatter.BabyTitleFormatter
import com.dayone.app.domain.formatter.PeriodShareSummaryInput
import com.dayone.app.domain.formatter.SelectedDatesShareSummaryInput
import com.dayone.app.domain.formatter.SummaryShareFormatter
import com.dayone.app.domain.formatter.WeightDeltaFormatter
import com.dayone.app.domain.model.BabyProfile
import com.dayone.app.domain.model.DayRecord
import com.dayone.app.domain.model.ResolvedDaySummary
import com.dayone.app.domain.model.SelectedDatesSummary
import com.dayone.app.domain.model.SummaryNoteEntry
import com.dayone.app.domain.model.WeightDeltaSummary
import com.dayone.app.domain.model.WeightDisplay
import com.dayone.app.domain.model.collectSummaryNotesFromRecords
import com.dayone.app.domain.repository.DayOneRepository
import com.dayone.app.domain.repository.observeBabyProfileWithBirthWeight
import com.dayone.app.domain.usecase.BuildSelectedDatesSummaryUseCase
import com.dayone.app.domain.usecase.ComputeWeightDeltaUseCase
import com.dayone.app.domain.usecase.ResolveWeightCarryForwardUseCase
import com.dayone.app.ui.util.GreekFormatters
import com.dayone.app.ui.util.singleViewModelFactory
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.flow.updateAndGet
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth

/**
 * Grid cell model for [CalendarMonthGrid]; [displayContent] is precomputed off the UI thread
 * inside [buildCalendarUiState] to avoid formatting work during composition.
 */
data class CalendarDayCell(
    val date: LocalDate?,
    val isToday: Boolean = false,
    val isDayOne: Boolean = false,
    val isWeekend: Boolean = false,
    val isSelected: Boolean = false,
    val summary: ResolvedDaySummary? = null,
    val displayContent: CalendarCellDisplayContent = CalendarCellDisplayContent(),
)

/**
 * Immutable UI state for [CalendarScreen], including precomputed monthly KPIs, carry-forward
 * weights, selection snapshot, and shareable summary builders.
 */
data class CalendarUiState(
    val displayedMonth: YearMonth = YearMonth.now(),
    val today: LocalDate = LocalDate.now(),
    val babyProfile: BabyProfile? = null,
    val calendarSubtitle: String = BabyTitleFormatter.DEFAULT_TITLE,
    val cells: List<CalendarDayCell> = emptyList(),
    val monthTotalFeedings: Int = 0,
    val monthTotalSupplementMl: Int = 0,
    val monthTotalUrine: Int = 0,
    val monthTotalStool: Int = 0,
    val loggedDaysCount: Int = 0,
    val latestDisplayWeight: WeightDisplay? = null,
    val latestWeightDelta: WeightDeltaSummary? = null,
    val monthNotes: List<SummaryNoteEntry> = emptyList(),
    val isSelectionMode: Boolean = false,
    val selectedDates: Set<LocalDate> = emptySet(),
    val selectedDatesSummary: SelectedDatesSummary? = null,
) {
    val isCurrentMonth: Boolean
        get() = displayedMonth == YearMonth.from(today)

    val showTodayAction: Boolean
        get() = !isCurrentMonth

    val latestWeightDeltaLabel: String?
        get() = latestWeightDelta?.let(WeightDeltaFormatter::formatCompact)

    val selectedDatesCount: Int
        get() = selectedDates.size

    val selectedDatesLabel: String
        get() = SummaryShareFormatter.formatSelectedDatesLabel(selectedDates)

    val selectedDatesShareSummaryText: String?
        get() = selectedDatesSummary?.let { summary ->
            SummaryShareFormatter.formatSelectedDatesSummary(
                SelectedDatesShareSummaryInput(
                    babyName = babyProfile?.name,
                    babyGender = babyProfile?.gender,
                    summary = summary,
                ),
            )
        }

    val periodShareSummaryText: String
        get() = SummaryShareFormatter.formatPeriodSummary(
            PeriodShareSummaryInput(
                babyName = babyProfile?.name,
                babyGender = babyProfile?.gender,
                periodLabel = GreekFormatters.formatMonthYear(displayedMonth),
                loggedDaysCount = loggedDaysCount,
                totalFeedings = monthTotalFeedings,
                totalSupplementMl = monthTotalSupplementMl,
                totalUrineCount = monthTotalUrine,
                totalStoolCount = monthTotalStool,
                latestWeight = latestDisplayWeight,
                latestWeightDelta = latestWeightDelta,
                notes = monthNotes,
            ),
        )
}

private data class SelectionSnapshot(
    val isSelectionMode: Boolean,
    val selectedDates: Set<LocalDate>,
    val summary: SelectedDatesSummary?,
)

/**
 * Drives the monthly calendar and multi-day selection state.
 *
 * Uses [SharingStarted.Lazily] so returning from [DayEntryScreen] serves live-updated monthly
 * state immediately without waiting for Room re-subscription, and offloads heavy state assembly
 * to [computationDispatcher] (`Dispatchers.Default` in production).
 */
@OptIn(ExperimentalCoroutinesApi::class)
class CalendarViewModel(
    private val repository: DayOneRepository,
    private val resolveWeightCarryForward: ResolveWeightCarryForwardUseCase,
    private val computeWeightDelta: ComputeWeightDeltaUseCase = ComputeWeightDeltaUseCase(),
    private val buildSelectedDatesSummary: BuildSelectedDatesSummaryUseCase =
        BuildSelectedDatesSummaryUseCase(computeWeightDelta),
    private val todayProvider: () -> LocalDate = { LocalDate.now() },
    private val computationDispatcher: CoroutineDispatcher = Dispatchers.Main.immediate,
) : ViewModel() {

    private val displayedMonth = MutableStateFlow(YearMonth.from(todayProvider()))
    private val isSelectionMode = MutableStateFlow(false)
    private val selectedDates = MutableStateFlow<Set<LocalDate>>(emptySet())

    private val profileWithBirthWeightFlow = repository.observeBabyProfileWithBirthWeight()
    private val birthActualWeightFlow = profileWithBirthWeightFlow
        .map { it.second }
        .distinctUntilChanged()

    private val monthRecordsFlow = displayedMonth.flatMapLatest { month ->
        val startDate = month.atDay(1)
        val endDate = month.atEndOfMonth()
        combine(
            repository.observeRecordsInRange(startDate, endDate),
            repository.observeLatestActualWeightBefore(startDate),
        ) { records, priorWeight ->
            Triple(month, records, priorWeight)
        }
    }

    private val monthUiStateFlow = combine(
        monthRecordsFlow,
        profileWithBirthWeightFlow,
    ) { (month, records, priorWeight), (babyProfile, birthActualWeight) ->
        buildCalendarUiState(
            month = month,
            today = todayProvider(),
            records = records,
            priorWeight = priorWeight,
            babyProfile = babyProfile,
            resolveWeightCarryForward = resolveWeightCarryForward,
            birthActualWeight = birthActualWeight,
            computeWeightDelta = computeWeightDelta,
        )
    }.flowOn(computationDispatcher)

    private val selectedDatesSummaryFlow = selectedDates
        .flatMapLatest { dates ->
            if (dates.isEmpty()) {
                flowOf(null)
            } else {
                val minDate = dates.min()
                val maxDate = dates.max()
                combine(
                    repository.observeRecordsInRange(minDate, maxDate),
                    repository.observeLatestActualWeightBefore(minDate),
                    birthActualWeightFlow,
                ) { spanRecords, priorBeforeSpan, birthWeight ->
                    buildSelectedDatesSummary(
                        selectedDates = dates,
                        records = spanRecords,
                        priorActualWeightBeforeRange = priorBeforeSpan,
                        birthActualWeight = birthWeight,
                    )
                }
            }
        }
        .flowOn(computationDispatcher)

    private val selectionSnapshotFlow = combine(
        isSelectionMode,
        selectedDates,
        selectedDatesSummaryFlow,
    ) { mode, dates, summary ->
        SelectionSnapshot(
            isSelectionMode = mode,
            selectedDates = dates,
            summary = summary,
        )
    }

    val uiState: StateFlow<CalendarUiState> = combine(
        monthUiStateFlow,
        selectionSnapshotFlow,
    ) { monthState, snapshot ->
        monthState.copy(
            cells = monthState.cells.map { cell ->
                cell.copy(isSelected = cell.date != null && cell.date in snapshot.selectedDates)
            },
            isSelectionMode = snapshot.isSelectionMode,
            selectedDates = snapshot.selectedDates,
            selectedDatesSummary = snapshot.summary,
        )
    }
        .flowOn(computationDispatcher)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.Lazily,
            initialValue = buildCalendarUiState(
                month = YearMonth.from(todayProvider()),
                today = todayProvider(),
                records = emptyList(),
                priorWeight = null,
                babyProfile = null,
                resolveWeightCarryForward = resolveWeightCarryForward,
                computeWeightDelta = computeWeightDelta,
            ),
        )

    fun onPreviousMonth() {
        displayedMonth.update { it.minusMonths(1) }
    }

    fun onNextMonth() {
        displayedMonth.update { it.plusMonths(1) }
    }

    fun onGoToToday() {
        displayedMonth.value = YearMonth.from(todayProvider())
    }

    fun onToggleSelectionMode() {
        if (isSelectionMode.value) {
            onClearSelection()
        } else {
            isSelectionMode.value = true
        }
    }

    fun onStartSelectionWithDate(date: LocalDate) {
        isSelectionMode.value = true
        selectedDates.update { it + date }
    }

    fun onToggleDateSelection(date: LocalDate) {
        val updated = selectedDates.updateAndGet { current ->
            if (date in current) current - date else current + date
        }
        isSelectionMode.value = updated.isNotEmpty()
    }

    fun onSetDateSelected(date: LocalDate, selected: Boolean) {
        if (selected) {
            isSelectionMode.value = true
            selectedDates.update { it + date }
        } else {
            selectedDates.update { it - date }
        }
    }

    fun onClearSelection() {
        selectedDates.value = emptySet()
        isSelectionMode.value = false
    }

    companion object {
        fun factory(
            repository: DayOneRepository,
            resolveWeightCarryForward: ResolveWeightCarryForwardUseCase,
            computeWeightDelta: ComputeWeightDeltaUseCase = ComputeWeightDeltaUseCase(),
            buildSelectedDatesSummary: BuildSelectedDatesSummaryUseCase =
                BuildSelectedDatesSummaryUseCase(computeWeightDelta),
            todayProvider: () -> LocalDate = { LocalDate.now() },
            computationDispatcher: CoroutineDispatcher = Dispatchers.Default,
        ): ViewModelProvider.Factory = singleViewModelFactory {
            CalendarViewModel(
                repository = repository,
                resolveWeightCarryForward = resolveWeightCarryForward,
                computeWeightDelta = computeWeightDelta,
                buildSelectedDatesSummary = buildSelectedDatesSummary,
                todayProvider = todayProvider,
                computationDispatcher = computationDispatcher,
            )
        }
    }
}

/**
 * Pure state-builder mapping raw monthly records, carry-forward weights, and profile metadata
 * into a [CalendarUiState] with precomputed cell display strings.
 */
internal fun buildCalendarUiState(
    month: YearMonth,
    today: LocalDate,
    records: List<DayRecord>,
    priorWeight: WeightDisplay?,
    babyProfile: BabyProfile?,
    resolveWeightCarryForward: ResolveWeightCarryForwardUseCase,
    birthActualWeight: WeightDisplay? = null,
    computeWeightDelta: ComputeWeightDeltaUseCase = ComputeWeightDeltaUseCase(),
    isSelectionMode: Boolean = false,
    selectedDates: Set<LocalDate> = emptySet(),
    selectedDatesSummary: SelectedDatesSummary? = null,
): CalendarUiState {
    val monthDates = (1..month.lengthOfMonth()).map { month.atDay(it) }
    val recordsByDate = records.associateBy { it.date }
    val resolvedWeights = resolveWeightCarryForward.resolveSeries(
        dates = monthDates,
        recordsByDate = recordsByDate,
        priorActualWeight = priorWeight,
    )

    val firstDayOffset = month.atDay(1).dayOfWeek.value - DayOfWeek.MONDAY.value // 0..6
    val totalSlotsRaw = firstDayOffset + month.lengthOfMonth()
    val totalGridCells = ((totalSlotsRaw + 6) / 7) * 7
    val birthDate = babyProfile?.birthDate

    val cells = List(totalGridCells) { index ->
        val dayNumber = index - firstDayOffset + 1
        if (dayNumber !in 1..month.lengthOfMonth()) {
            CalendarDayCell(
                date = null,
                isWeekend = (index % 7) >= 5,
            )
        } else {
            val date = month.atDay(dayNumber)
            val record = recordsByDate[date]
            val weightDisplay = resolvedWeights[date]
            val summary = ResolvedDaySummary(
                date = date,
                feedingCount = record?.feedingSlots?.size ?: 0,
                hasBreastMilk = record?.hasBreastMilk == true,
                supplementMl = record?.supplementMl ?: 0,
                urineCount = record?.urineCount ?: 0,
                stoolCount = record?.stoolCount ?: 0,
                weightDisplay = weightDisplay,
                hasAnyLoggedData = record?.hasAnyLoggedData == true,
            )
            val isDayOne = birthDate != null && date == birthDate
            CalendarDayCell(
                date = date,
                isToday = date == today,
                isDayOne = isDayOne,
                isWeekend = date.dayOfWeek == DayOfWeek.SATURDAY || date.dayOfWeek == DayOfWeek.SUNDAY,
                isSelected = date in selectedDates,
                summary = summary,
                displayContent = buildCalendarCellDisplayContent(
                    isDayOne = isDayOne,
                    summary = summary,
                ),
            )
        }
    }

    val latestActualRecordInMonth = records
        .filter { it.actualWeightDisplay != null }
        .maxByOrNull { it.date }
    val latestWeightInMonth = latestActualRecordInMonth?.actualWeightDisplay
        ?: priorWeight?.copy(isActual = false)

    val effectiveBirthWeight = birthActualWeight ?: birthDate?.let { bDate ->
        recordsByDate[bDate]?.actualWeightDisplay
    }
    val latestWeightDelta = computeWeightDelta.computeForLatestActualInPeriod(
        records = records,
        priorActualBeforePeriod = priorWeight,
        birthActualWeight = effectiveBirthWeight,
    )

    return CalendarUiState(
        displayedMonth = month,
        today = today,
        babyProfile = babyProfile,
        calendarSubtitle = BabyTitleFormatter.formatCalendarTitle(babyProfile),
        cells = cells,
        monthTotalFeedings = records.sumOf { it.feedingSlots.size },
        monthTotalSupplementMl = records.sumOf { it.supplementMl },
        monthTotalUrine = records.sumOf { it.urineCount },
        monthTotalStool = records.sumOf { it.stoolCount },
        loggedDaysCount = records.count { it.hasAnyLoggedData },
        latestDisplayWeight = latestWeightInMonth,
        latestWeightDelta = latestWeightDelta,
        monthNotes = collectSummaryNotesFromRecords(records),
        isSelectionMode = isSelectionMode,
        selectedDates = selectedDates,
        selectedDatesSummary = selectedDatesSummary,
    )
}
