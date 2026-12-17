package com.dayone.app.ui.dayentry

import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Summarize
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.dayone.app.domain.model.FeedingSlot
import com.dayone.app.domain.model.FeedingType
import com.dayone.app.ui.components.AutoSizeSingleLineText
import com.dayone.app.ui.components.CompactIconButton
import com.dayone.app.ui.components.DayOneFeedbackBanner
import com.dayone.app.ui.components.RetainedAnimatedVisibility
import com.dayone.app.ui.components.SummaryShareDialog
import com.dayone.app.ui.theme.DayOneMotion
import com.dayone.app.ui.theme.performConfirm
import com.dayone.app.ui.theme.performSegmentSwitch
import com.dayone.app.ui.theme.performSelectionTick
import com.dayone.app.ui.theme.tabularNumbers
import com.dayone.app.ui.util.GreekFormatters
import java.time.LocalDate

@Composable
fun DayEntryScreen(
    uiState: DayEntryUiState,
    onBack: () -> Unit,
    onSelectDate: (LocalDate) -> Unit,
    onOpenAddSlot: () -> Unit,
    onOpenEditSlot: (FeedingSlot) -> Unit,
    onDismissSlotDialog: () -> Unit,
    onSaveSlot: (timeMinutes: Int, type: FeedingType, amountMlRaw: String, note: String) -> Unit,
    onDeleteSlot: (Long) -> Unit,
    onToggleBreastMilk: (Boolean) -> Unit,
    onToggleUrineChecked: (Boolean) -> Unit,
    onUrineCountChange: (Int) -> Unit,
    onToggleStoolChecked: (Boolean) -> Unit,
    onStoolCountChange: (Int) -> Unit,
    onWeightGramsChange: (String) -> Unit,
    onClearTodayWeight: () -> Unit,
    onSaveRecord: () -> Unit,
    onDismissFeedback: () -> Unit,
    onDismissRecordAlerts: () -> Unit = onDismissFeedback,
) {
    var showShareDialog by remember { mutableStateOf(false) }
    val layoutDirection = LocalLayoutDirection.current

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = {
            DayEntryRecordAlertsHost(
                recordAlertLines = uiState.recordAlertLines,
                onDismiss = onDismissRecordAlerts,
            )
        },
        topBar = {
            DayEntryTopBar(
                date = uiState.date,
                onBack = onBack,
                onSelectDate = onSelectDate,
                onOpenSummary = { showShareDialog = true },
                onSaveRecord = onSaveRecord,
            )
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(
                    start = innerPadding.calculateStartPadding(layoutDirection),
                    top = innerPadding.calculateTopPadding(),
                    end = innerPadding.calculateEndPadding(layoutDirection),
                )
                .verticalScroll(rememberScrollState())
                .padding(
                    start = 16.dp,
                    top = 12.dp,
                    end = 16.dp,
                    bottom = innerPadding.calculateBottomPadding() + 24.dp,
                ),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            val currentFeedback = when {
                uiState.validationMessage != null -> uiState.validationMessage to true
                uiState.saveFeedbackMessage != null -> uiState.saveFeedbackMessage to false
                else -> null
            }
            RetainedAnimatedVisibility(
                value = currentFeedback,
                enter = fadeIn(DayOneMotion.mediumTween()) + expandVertically(DayOneMotion.mediumTween()),
                exit = fadeOut(DayOneMotion.exitTween()) + shrinkVertically(DayOneMotion.exitTween()),
            ) { feedback ->
                DayOneFeedbackBanner(
                    text = feedback.first,
                    isError = feedback.second,
                    onDismiss = onDismissFeedback,
                )
            }

            FeedingSlotsSection(
                slots = uiState.feedingSlots,
                onOpenAddSlot = onOpenAddSlot,
                onOpenEditSlot = onOpenEditSlot,
                onDeleteSlot = onDeleteSlot,
            )

            MilkAndSupplementSection(
                hasBreastMilk = uiState.hasBreastMilk,
                dailySupplementTotalMl = uiState.totalSupplementMl,
                supplementPerFeedingSummary = uiState.supplementPerFeedingInlineSummary,
                onToggleBreastMilk = onToggleBreastMilk,
            )

            DiapersSection(
                urineCount = uiState.urineCount,
                stoolCount = uiState.stoolCount,
                onToggleUrineChecked = onToggleUrineChecked,
                onUrineCountChange = onUrineCountChange,
                onToggleStoolChecked = onToggleStoolChecked,
                onStoolCountChange = onStoolCountChange,
            )

            WeightSection(
                uiState = uiState,
                onWeightGramsChange = onWeightGramsChange,
                onClearTodayWeight = onClearTodayWeight,
            )
        }
    }

    if (uiState.isSlotDialogOpen && uiState.editingSlot != null) {
        FeedingSlotDialog(
            initialSlot = uiState.editingSlot,
            onDismiss = onDismissSlotDialog,
            onConfirm = onSaveSlot,
        )
    }

    if (showShareDialog) {
        SummaryShareDialog(
            title = "Σύνοψη ημέρας",
            shareSubject = "DayOne • Σύνοψη ${GreekFormatters.formatShortDate(uiState.date)}",
            summaryText = uiState.shareSummaryText,
            onDismiss = { showShareDialog = false },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DayEntryTopBar(
    date: LocalDate,
    onBack: () -> Unit,
    onSelectDate: (LocalDate) -> Unit,
    onOpenSummary: () -> Unit,
    onSaveRecord: () -> Unit,
) {
    val haptic = LocalHapticFeedback.current
    TopAppBar(
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = MaterialTheme.colorScheme.background,
        ),
        navigationIcon = {
            CompactIconButton(
                onClick = onBack,
                width = 36.dp,
                height = 44.dp,
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "Πίσω στο ημερολόγιο",
                    modifier = Modifier.size(22.dp),
                )
            }
        },
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(0.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                CompactIconButton(
                    onClick = {
                        haptic.performSelectionTick()
                        onSelectDate(date.minusDays(1))
                    },
                    width = 26.dp,
                    height = 44.dp,
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                        contentDescription = "Προηγούμενη ημέρα",
                        modifier = Modifier.size(21.dp),
                    )
                }
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 2.dp),
                ) {
                    AutoSizeSingleLineText(
                        text = GreekFormatters.formatFullDate(date),
                        style = MaterialTheme.typography.titleMedium.tabularNumbers().copy(
                            fontSize = 15.sp,
                            lineHeight = 1.35.em,
                            letterSpacing = (-0.25).sp,
                        ),
                        textAlign = TextAlign.Center,
                        minFontSize = 8.5.sp,
                        maxFontSize = 15.sp,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    AutoSizeSingleLineText(
                        text = if (date == LocalDate.now()) "Σημερινή καταγραφή" else "Ημερήσια φόρμα",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.Normal,
                            fontSize = 11.sp,
                            lineHeight = 1.35.em,
                            letterSpacing = (-0.15).sp,
                        ),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        minFontSize = 8.sp,
                        maxFontSize = 11.sp,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                CompactIconButton(
                    onClick = {
                        haptic.performSelectionTick()
                        onSelectDate(date.plusDays(1))
                    },
                    width = 26.dp,
                    height = 44.dp,
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                        contentDescription = "Επόμενη ημέρα",
                        modifier = Modifier.size(21.dp),
                    )
                }
            }
        },
        actions = {
            CompactIconButton(
                onClick = {
                    haptic.performSegmentSwitch()
                    onOpenSummary()
                },
                width = 34.dp,
                height = 44.dp,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Summarize,
                    contentDescription = "Σύνοψη ημέρας",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(21.dp),
                )
            }
            TextButton(
                onClick = {
                    haptic.performConfirm()
                    onSaveRecord()
                },
                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 6.dp),
            ) {
                Text(
                    text = "Αποθήκευση",
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontSize = 12.5.sp,
                        lineHeight = 1.35.em,
                        letterSpacing = (-0.2).sp,
                    ),
                    maxLines = 1,
                    softWrap = false,
                )
            }
        },
    )
}

@Composable
private fun DayEntryRecordAlertsHost(
    recordAlertLines: List<String>,
    onDismiss: () -> Unit,
) {
    RetainedAnimatedVisibility(
        value = recordAlertLines.takeIf { it.isNotEmpty() },
        enter = fadeIn(DayOneMotion.mediumTween()) + slideInVertically(DayOneMotion.mediumTween()) { it / 2 },
        exit = fadeOut(DayOneMotion.exitTween()) + slideOutVertically(DayOneMotion.exitTween()) { it / 2 },
    ) { lines ->
        HistoricalRecordAlertBanner(
            lines = lines,
            onDismiss = onDismiss,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
        )
    }
}

@Composable
private fun HistoricalRecordAlertBanner(
    lines: List<String>,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.primaryContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.65f)),
        shadowElevation = 6.dp,
        modifier = modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.EmojiEvents,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier
                    .padding(top = 2.dp)
                    .size(22.dp),
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Text(
                    text = "Νέο ιστορικό ρεκόρ",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                )
                lines.forEach { line ->
                    Text(
                        text = line,
                        style = MaterialTheme.typography.bodySmall.tabularNumbers().copy(
                            fontWeight = FontWeight.Medium,
                        ),
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                }
            }
            TextButton(onClick = onDismiss) {
                Text(
                    text = "OK",
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    softWrap = false,
                )
            }
        }
    }
}
