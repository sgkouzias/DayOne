package com.dayone.app.ui.timeseries

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.dayone.app.domain.model.TimeSeriesMetric
import com.dayone.app.domain.model.TimeSeriesRange
import com.dayone.app.ui.components.AutoSizeSingleLineText
import com.dayone.app.ui.components.DayOneSectionCard
import com.dayone.app.ui.theme.DayOneMotion
import com.dayone.app.ui.theme.dayOneAnimateContentSize
import com.dayone.app.ui.theme.dayOneColors
import com.dayone.app.ui.theme.performSegmentSwitch
import com.dayone.app.ui.theme.tabularNumbers
import com.dayone.app.ui.util.GreekFormatters
import java.time.LocalDate

/**
 * Interactive analytics screen for exploring feedings, supplement, KPI, weight, and diaper trends
 * across selectable date ranges (`7 ημ.`, `14 ημ.`, `30 ημ.`, `Μήνας`).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TimeSeriesScreen(
    uiState: TimeSeriesUiState,
    onBack: () -> Unit,
    onSelectMetric: (TimeSeriesMetric) -> Unit,
    onSelectRange: (TimeSeriesRange) -> Unit,
    onShiftMonth: (Long) -> Unit,
    onSelectPointIndex: (Int) -> Unit,
    onOpenDayEntry: (LocalDate) -> Unit,
) {
    val haptic = LocalHapticFeedback.current
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                ),
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Πίσω",
                        )
                    }
                },
                title = {
                    Column {
                        Text(
                            text = "Γράφημα",
                            style = MaterialTheme.typography.titleLarge,
                            maxLines = 1,
                            softWrap = false,
                        )
                        Text(
                            text = "${GreekFormatters.formatDayMonth(uiState.startDate)} – ${GreekFormatters.formatShortDate(uiState.endDate)}",
                            style = MaterialTheme.typography.labelSmall.tabularNumbers().copy(
                                fontWeight = FontWeight.Normal,
                            ),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                },
            )
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // Metrics Selector
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TimeSeriesMetric.entries.forEach { metric ->
                    FilterChip(
                        selected = uiState.selectedMetric == metric,
                        onClick = {
                            if (uiState.selectedMetric != metric) {
                                haptic.performSegmentSwitch()
                            }
                            onSelectMetric(metric)
                        },
                        label = {
                            Text(
                                text = GreekFormatters.metricLabel(metric),
                                maxLines = 1,
                                softWrap = false,
                            )
                        },
                    )
                }
            }

            // Range Selector + Optional Month Shift
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TimeSeriesRange.entries.forEach { range ->
                    FilterChip(
                        selected = uiState.selectedRange == range,
                        onClick = {
                            if (uiState.selectedRange != range) {
                                haptic.performSegmentSwitch()
                            }
                            onSelectRange(range)
                        },
                        label = {
                            Text(
                                text = GreekFormatters.rangeLabel(range),
                                style = MaterialTheme.typography.labelLarge.tabularNumbers(),
                                maxLines = 1,
                                softWrap = false,
                            )
                        },
                    )
                }
            }

            AnimatedVisibility(
                visible = uiState.selectedRange == TimeSeriesRange.SELECTED_MONTH,
                enter = fadeIn(DayOneMotion.mediumTween()) + expandVertically(DayOneMotion.mediumTween()),
                exit = fadeOut(DayOneMotion.exitTween()) + shrinkVertically(DayOneMotion.exitTween()),
            ) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(
                        0.75.dp,
                        MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f),
                    ),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        IconButton(onClick = { onShiftMonth(-1) }) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                                contentDescription = "Προηγούμενος μήνας",
                            )
                        }
                        AutoSizeSingleLineText(
                            text = GreekFormatters.formatMonthYear(uiState.referenceMonth),
                            style = MaterialTheme.typography.titleMedium.tabularNumbers(),
                            minFontSize = 13.sp,
                            maxFontSize = 16.sp,
                        )
                        IconButton(onClick = { onShiftMonth(1) }) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                contentDescription = "Επόμενος μήνας",
                            )
                        }
                    }
                }
            }

            // Main Chart Card
            DayOneSectionCard {
                Column(
                    modifier = Modifier
                        .padding(16.dp)
                        .dayOneAnimateContentSize(),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(
                        text = GreekFormatters.metricFullTitle(uiState.selectedMetric),
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 2.dp),
                    )

                    AnimatedVisibility(
                        visible = uiState.selectedMetric == TimeSeriesMetric.WEIGHT,
                        enter = fadeIn(DayOneMotion.fastTween()) + expandVertically(DayOneMotion.fastTween()),
                        exit = fadeOut(DayOneMotion.exitTween()) + shrinkVertically(DayOneMotion.exitTween()),
                    ) {
                        WeightChartLegend()
                    }

                    val hasAnyWeightData = uiState.selectedMetric != TimeSeriesMetric.WEIGHT ||
                        uiState.points.any { it.value != null }

                    if (!hasAnyWeightData) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(180.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = "Δεν υπάρχουν ακόμη καταχωρήσεις βάρους για αυτό το διάστημα.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                            )
                        }
                    } else {
                        TimeSeriesChartCanvas(
                            points = uiState.points,
                            metric = uiState.selectedMetric,
                            selectedIndex = uiState.selectedPointIndex,
                            onSelectIndex = onSelectPointIndex,
                        )
                        if (uiState.selectedMetric == TimeSeriesMetric.SUPPLEMENT_PER_FEEDING &&
                            uiState.points.none { it.value != null }
                        ) {
                            Text(
                                text = "Δεν υπάρχουν ημέρες με μη μηδενικό συμπλήρωμα ανά θηλασμό σε αυτό το διάστημα.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        AutoSizeSingleLineText(
                            text = "Πατήστε ή σύρετε για λεπτομέρειες ημέρας",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.Normal,
                                fontSize = 11.sp,
                                lineHeight = 1.35.em,
                                letterSpacing = (-0.1).sp,
                            ),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            minFontSize = 8.5.sp,
                            maxFontSize = 11.sp,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }

            val selectedPoint = uiState.selectedPoint
            if (selectedPoint != null) {
                SelectedDayDetailCard(
                    metric = uiState.selectedMetric,
                    point = selectedPoint,
                    onOpenDayEntry = onOpenDayEntry,
                )
            }

            PeriodSummaryRow(
                metric = uiState.selectedMetric,
                stats = uiState.summaryStats,
            )

            Spacer(modifier = Modifier.height(10.dp))
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun WeightChartLegend() {
    val color = MaterialTheme.dayOneColors.weight
    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(10.dp)
                    .clip(CircleShape)
                    .background(color),
            )
            Text(
                text = "Πραγματική ζύγιση",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Normal,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(10.dp)
                    .clip(CircleShape)
                    .background(Color.Transparent)
                    .border(2.dp, color, CircleShape),
            )
            Text(
                text = "Από προηγούμενη ζύγιση",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Normal,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
