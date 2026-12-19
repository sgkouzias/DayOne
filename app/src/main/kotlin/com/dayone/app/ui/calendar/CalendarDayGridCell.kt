package com.dayone.app.ui.calendar

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.dayone.app.domain.model.ResolvedDaySummary
import com.dayone.app.ui.theme.CreamSurface
import com.dayone.app.ui.theme.DayOneMotion
import com.dayone.app.ui.theme.GreekLineHeightStyle
import com.dayone.app.ui.theme.NavyDeep
import com.dayone.app.ui.theme.NightSunContainer
import com.dayone.app.ui.theme.SunAmber
import com.dayone.app.ui.theme.SunBright
import com.dayone.app.ui.theme.SunContainer
import com.dayone.app.ui.theme.SunGold
import com.dayone.app.ui.theme.SunOnContainer
import com.dayone.app.ui.theme.TABULAR_NUMBERS_FEATURE
import com.dayone.app.ui.theme.dayOneColors
import com.dayone.app.ui.theme.styleLeadingMetric
import com.dayone.app.ui.util.GreekFormatters
import java.time.LocalDate

private val CompactLineHeightStyle = LineHeightStyle(
    alignment = LineHeightStyle.Alignment.Center,
    trim = LineHeightStyle.Trim.Both,
)

private val DayNumberBaseStyle = TextStyle(
    fontFamily = FontFamily.SansSerif,
    fontSize = 12.sp,
    lineHeight = 14.sp,
    fontFeatureSettings = TABULAR_NUMBERS_FEATURE,
    lineHeightStyle = CompactLineHeightStyle,
)

private val DayNumberBoldStyle = DayNumberBaseStyle.copy(fontWeight = FontWeight.Bold)
private val DayNumberMediumStyle = DayNumberBaseStyle.copy(fontWeight = FontWeight.Medium)

private val MetricLineBaseStyle = TextStyle(
    fontFamily = FontFamily.SansSerif,
    lineHeight = 1.25.em,
    fontFeatureSettings = TABULAR_NUMBERS_FEATURE,
    lineHeightStyle = GreekLineHeightStyle,
)

private val MetricLineCompactStyle = MetricLineBaseStyle.copy(letterSpacing = (-0.2).sp)

private val MetricLineAutoSize = TextAutoSize.StepBased(
    minFontSize = 7.sp,
    maxFontSize = 10.sp,
    stepSize = 0.5.sp,
)

private val MetricLineKpiAutoSize = TextAutoSize.StepBased(
    minFontSize = 5.5.sp,
    maxFontSize = 9.sp,
    stepSize = 0.5.sp,
)

private val DayOneBadgeTextStyle = TextStyle(
    fontFamily = FontFamily.SansSerif,
    fontWeight = FontWeight.ExtraBold,
    lineHeight = 1.12.em,
    lineHeightStyle = CompactLineHeightStyle,
)

private val DayOneBadgeAutoSize = TextAutoSize.StepBased(
    minFontSize = 6.sp,
    maxFontSize = 9.sp,
    stepSize = 0.5.sp,
)

/**
 * Pre-formatted and pre-styled display content for a single [CalendarDayGridCell].
 */
@Immutable
data class CalendarCellDisplayContent(
    val showDayOneBadge: Boolean = false,
    val feedingsLabel: String? = null,
    val supplementLabel: String? = null,
    val supplementPerFeedingLabel: String? = null,
    val weightLabel: String? = null,
    val styledFeedings: AnnotatedString? = feedingsLabel?.let {
        styleLeadingMetric(text = it, valueWeight = FontWeight.Bold, unitWeight = FontWeight.Normal)
    },
    val styledSupplement: AnnotatedString? = supplementLabel?.let {
        styleLeadingMetric(text = it, valueWeight = FontWeight.Bold, unitWeight = FontWeight.Normal)
    },
    val styledSupplementPerFeeding: AnnotatedString? = supplementPerFeedingLabel?.let {
        styleLeadingMetric(text = it, valueWeight = FontWeight.SemiBold, unitWeight = FontWeight.Normal)
    },
    val styledWeight: AnnotatedString? = weightLabel?.let {
        styleLeadingMetric(text = it, valueWeight = FontWeight.Bold, unitWeight = FontWeight.Normal)
    },
    val visibleIndicatorCount: Int = (if (showDayOneBadge) 1 else 0) +
        (if (feedingsLabel != null) 1 else 0) +
        (if (supplementLabel != null) 1 else 0) +
        (if (supplementPerFeedingLabel != null) 1 else 0) +
        (if (weightLabel != null) 1 else 0),
)

internal fun buildCalendarCellDisplayContent(cell: CalendarDayCell): CalendarCellDisplayContent =
    buildCalendarCellDisplayContent(isDayOne = cell.isDayOne, summary = cell.summary)

internal fun buildCalendarCellDisplayContent(
    isDayOne: Boolean,
    summary: ResolvedDaySummary?,
): CalendarCellDisplayContent {
    if (summary == null) return CalendarCellDisplayContent()
    return CalendarCellDisplayContent(
        showDayOneBadge = isDayOne,
        feedingsLabel = summary.feedingCount.takeIf { it > 0 }?.let { "$it θηλ." },
        supplementLabel = summary.supplementMl.takeIf { it > 0 }?.let { "${it}ml" },
        supplementPerFeedingLabel = summary.supplementPerFeedingMl
            ?.takeIf { it > 0f }
            ?.let(GreekFormatters::formatSupplementPerFeedingCalendarCell),
        weightLabel = summary.weightDisplay?.takeIf { it.isActual }?.let {
            GreekFormatters.formatWeightKgCompact(it.grams)
        },
    )
}

/**
 * Renders a single day (or lightweight padding) cell inside [ClassicMonthlyCalendarCard].
 *
 * Uses a fast-path for empty padding slots, allocates selection animations only when selection mode
 * is active or the cell is selected, and reads [pressedDateProvider] in `graphicsLayer` to avoid
 * recomposition during tap/navigation transitions.
 */
@Composable
internal fun CalendarDayGridCell(
    cell: CalendarDayCell,
    isDarkTheme: Boolean,
    isSelectionMode: Boolean,
    pressedDateProvider: () -> LocalDate?,
    showRightBorder: Boolean,
    showBottomBorder: Boolean,
    modifier: Modifier = Modifier,
    highlightTodayPulse: Boolean = false,
    onTodayHighlightConsumed: () -> Unit = {},
) {
    val date = cell.date
    val summary = cell.summary
    val borderColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)

    // Fast-path for empty padding cells: no animations, no effects, no text layout
    if (date == null || summary == null) {
        val paddingBackground = MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.55f)
        Box(
            modifier = modifier
                .clipToBounds()
                .background(paddingBackground)
                .drawWithContent {
                    drawContent()
                    val strokeWidth = 0.65.dp.toPx()
                    if (showRightBorder) {
                        val x = size.width - strokeWidth / 2f
                        drawLine(
                            color = borderColor,
                            start = Offset(x, 0f),
                            end = Offset(x, size.height),
                            strokeWidth = strokeWidth,
                        )
                    }
                    if (showBottomBorder) {
                        val y = size.height - strokeWidth / 2f
                        drawLine(
                            color = borderColor,
                            start = Offset(0f, y),
                            end = Offset(size.width, y),
                            strokeWidth = strokeWidth,
                        )
                    }
                },
        )
        return
    }

    val hasData = summary.hasAnyLoggedData
    val displayContent = cell.displayContent
    val selectedBorderColor = MaterialTheme.colorScheme.primary
    val dayOneBorderColor = if (isDarkTheme) SunGold else SunAmber
    val selectedFillColor = MaterialTheme.colorScheme.primary.copy(
        alpha = if (isDarkTheme) 0.22f else 0.14f,
    )

    val unselectedBackground = when {
        cell.isDayOne -> if (isDarkTheme) {
            NightSunContainer.copy(alpha = 0.78f)
        } else {
            SunContainer.copy(alpha = 0.62f)
        }
        cell.isToday -> MaterialTheme.colorScheme.primaryContainer.copy(
            alpha = if (isDarkTheme) 0.36f else 0.48f,
        )
        hasData -> MaterialTheme.colorScheme.surfaceContainerHigh.copy(
            alpha = if (isDarkTheme) 0.48f else 0.38f,
        )
        cell.isWeekend -> MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.72f)
        else -> MaterialTheme.colorScheme.surface
    }

    // Only instantiate selection animation when selection mode is active or this cell is selected
    val selectionProgress = if (isSelectionMode || cell.isSelected) {
        animateFloatAsState(
            targetValue = if (cell.isSelected) 1f else 0f,
            animationSpec = DayOneMotion.mediumTween(),
            label = "cell_selection_progress",
        ).value
    } else {
        0f
    }

    val effectiveCellBackground = if (selectionProgress > 0f) {
        lerp(unselectedBackground, selectedFillColor, selectionProgress)
    } else {
        unselectedBackground
    }
    val dayCircleScale = 1f + 0.05f * selectionProgress

    // Only allocate the pulse Animatable and LaunchedEffect for the single "today" cell
    val todayPulseScaleValue = if (cell.isToday) {
        val todayPulseScale = remember { Animatable(1f) }
        LaunchedEffect(highlightTodayPulse) {
            if (highlightTodayPulse) {
                todayPulseScale.snapTo(1f)
                todayPulseScale.animateTo(1.14f, animationSpec = DayOneMotion.fastTween())
                todayPulseScale.animateTo(1f, animationSpec = DayOneMotion.fastTween())
                onTodayHighlightConsumed()
            }
        }
        todayPulseScale.value
    } else {
        1f
    }
    val effectiveDayCircleScale = dayCircleScale * todayPulseScaleValue

    val unselectedDayCircleBg = when {
        cell.isToday -> SunBright
        cell.isDayOne -> if (isDarkTheme) {
            SunGold.copy(alpha = 0.25f)
        } else {
            SunGold.copy(alpha = 0.45f)
        }
        else -> Color.Transparent
    }
    val effectiveDayCircleBg = if (selectionProgress > 0f) {
        lerp(unselectedDayCircleBg, MaterialTheme.colorScheme.primary, selectionProgress)
    } else {
        unselectedDayCircleBg
    }

    val unselectedDayNumberColor = when {
        cell.isToday -> NavyDeep
        cell.isDayOne -> if (isDarkTheme) SunBright else SunOnContainer
        cell.isWeekend -> MaterialTheme.dayOneColors.feedings
        else -> MaterialTheme.colorScheme.onSurface
    }
    val effectiveDayNumberColor = if (selectionProgress > 0f) {
        lerp(unselectedDayNumberColor, MaterialTheme.colorScheme.onPrimary, selectionProgress)
    } else {
        unselectedDayNumberColor
    }

    val visibleIndicatorCount = displayContent.visibleIndicatorCount
    val isDenseCell = visibleIndicatorCount >= 5

    Box(
        modifier = modifier
            .clipToBounds()
            .background(effectiveCellBackground)
            .drawWithContent {
                drawContent()
                val strokeWidth = 0.65.dp.toPx()
                if (showRightBorder) {
                    val x = size.width - strokeWidth / 2f
                    drawLine(
                        color = borderColor,
                        start = Offset(x, 0f),
                        end = Offset(x, size.height),
                        strokeWidth = strokeWidth,
                    )
                }
                if (showBottomBorder) {
                    val y = size.height - strokeWidth / 2f
                    drawLine(
                        color = borderColor,
                        start = Offset(0f, y),
                        end = Offset(size.width, y),
                        strokeWidth = strokeWidth,
                    )
                }
                if (cell.isDayOne && selectionProgress < 0.99f) {
                    val dayOneStroke = 1.6.dp.toPx()
                    val inset = dayOneStroke / 2f + 0.8.dp.toPx()
                    val corner = 6.dp.toPx()
                    drawRoundRect(
                        color = dayOneBorderColor.copy(alpha = 1f - selectionProgress),
                        topLeft = Offset(inset, inset),
                        size = Size(
                            width = (size.width - inset * 2f).coerceAtLeast(0f),
                            height = (size.height - inset * 2f).coerceAtLeast(0f),
                        ),
                        cornerRadius = CornerRadius(corner, corner),
                        style = Stroke(width = dayOneStroke),
                    )
                }
                if (selectionProgress > 0.01f) {
                    val selectionStroke = 2.2.dp.toPx() * (0.7f + 0.3f * selectionProgress)
                    val inset = selectionStroke / 2f + 1.dp.toPx()
                    val corner = 8.dp.toPx()
                    drawRoundRect(
                        color = selectedBorderColor.copy(alpha = selectionProgress),
                        topLeft = Offset(inset, inset),
                        size = Size(
                            width = (size.width - inset * 2f).coerceAtLeast(0f),
                            height = (size.height - inset * 2f).coerceAtLeast(0f),
                        ),
                        cornerRadius = CornerRadius(corner, corner),
                        style = Stroke(width = selectionStroke),
                    )
                }
            }
            .semantics {
                selected = cell.isSelected
            },
        contentAlignment = Alignment.TopCenter,
    ) {
        if (!cell.isSelected && (summary.hasBreastMilk || summary.urineCount > 0 || summary.stoolCount > 0)) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 4.dp, end = 4.dp)
                    .size(5.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.dayOneColors.weight),
            )
        }

        if (selectionProgress > 0.01f) {
            Icon(
                imageVector = Icons.Rounded.CheckCircle,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 2.5.dp, end = 2.5.dp)
                    .graphicsLayer {
                        alpha = selectionProgress
                        val s = 0.72f + 0.28f * selectionProgress
                        scaleX = s
                        scaleY = s
                    }
                    .size(11.dp),
            )
        }

        val dayNumberStyle = if (cell.isSelected || cell.isToday || cell.isDayOne || hasData) {
            DayNumberBoldStyle
        } else {
            DayNumberMediumStyle
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    val isPressed = pressedDateProvider() == date
                    val scale = when {
                        isPressed -> 0.94f
                        selectionProgress > 0f -> 1f - 0.02f * selectionProgress
                        else -> 1f
                    }
                    scaleX = scale
                    scaleY = scale
                }
                .padding(horizontal = 1.dp, vertical = if (isDenseCell) 3.5.dp else 5.dp),
            verticalArrangement = Arrangement.Top,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(
                modifier = Modifier
                    .size(22.dp)
                    .then(
                        if (cell.isToday || isSelectionMode || cell.isSelected) {
                            Modifier.graphicsLayer {
                                scaleX = effectiveDayCircleScale
                                scaleY = effectiveDayCircleScale
                            }
                        } else {
                            Modifier
                        },
                    )
                    .clip(CircleShape)
                    .background(effectiveDayCircleBg)
                    .then(
                        when {
                            cell.isSelected && cell.isToday -> Modifier.border(
                                width = 1.5.dp,
                                color = if (isDarkTheme) MaterialTheme.colorScheme.onPrimary else SunBright,
                                shape = CircleShape,
                            )
                            cell.isSelected && cell.isDayOne -> Modifier.border(
                                width = 1.5.dp,
                                color = SunGold,
                                shape = CircleShape,
                            )
                            cell.isToday -> Modifier.border(
                                width = 1.2.dp,
                                color = if (isDarkTheme) MaterialTheme.colorScheme.secondary else SunAmber,
                                shape = CircleShape,
                            )
                            cell.isDayOne -> Modifier.border(
                                width = 1.dp,
                                color = if (isDarkTheme) SunGold else SunAmber,
                                shape = CircleShape,
                            )
                            else -> Modifier
                        },
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = date.dayOfMonth.toString(),
                    style = dayNumberStyle,
                    color = effectiveDayNumberColor,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    softWrap = false,
                )
            }

            if (visibleIndicatorCount > 0) {
                Spacer(modifier = Modifier.height(if (isDenseCell) 2.dp else 3.5.dp))
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(if (isDenseCell) 1.dp else 2.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    if (displayContent.showDayOneBadge) {
                        Surface(
                            shape = RoundedCornerShape(4.dp),
                            color = if (isDarkTheme) SunGold else SunAmber,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 0.5.dp),
                        ) {
                            Text(
                                text = "Μέρα 1η",
                                style = DayOneBadgeTextStyle,
                                color = if (isDarkTheme) NavyDeep else CreamSurface,
                                textAlign = TextAlign.Center,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Clip,
                                autoSize = DayOneBadgeAutoSize,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 1.dp, vertical = 1.dp),
                            )
                        }
                    }

                    displayContent.styledFeedings?.let { styledFeedings ->
                        CalendarMetricLine(
                            styledText = styledFeedings,
                            color = MaterialTheme.colorScheme.onSurface,
                            style = MetricLineBaseStyle,
                            autoSize = MetricLineAutoSize,
                        )
                    }

                    displayContent.styledSupplement?.let { styledSupplement ->
                        CalendarMetricLine(
                            styledText = styledSupplement,
                            color = MaterialTheme.dayOneColors.supplement,
                            style = MetricLineBaseStyle,
                            autoSize = MetricLineAutoSize,
                        )
                    }

                    displayContent.styledSupplementPerFeeding?.let { styledKpi ->
                        CalendarMetricLine(
                            styledText = styledKpi,
                            color = MaterialTheme.dayOneColors.supplementPerFeeding,
                            style = MetricLineCompactStyle,
                            autoSize = MetricLineKpiAutoSize,
                        )
                    }

                    displayContent.styledWeight?.let { styledWeight ->
                        CalendarMetricLine(
                            styledText = styledWeight,
                            color = MaterialTheme.dayOneColors.weight,
                            style = MetricLineBaseStyle,
                            autoSize = MetricLineAutoSize,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CalendarMetricLine(
    styledText: AnnotatedString,
    color: Color,
    style: TextStyle,
    autoSize: TextAutoSize,
    modifier: Modifier = Modifier,
) {
    Text(
        text = styledText,
        style = style,
        color = color,
        textAlign = TextAlign.Center,
        maxLines = 1,
        softWrap = false,
        overflow = TextOverflow.Clip,
        autoSize = autoSize,
        modifier = modifier.fillMaxWidth(),
    )
}
