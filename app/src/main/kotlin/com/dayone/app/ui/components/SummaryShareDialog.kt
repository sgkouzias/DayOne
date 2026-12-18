package com.dayone.app.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dayone.app.ui.theme.DayOneMotion
import com.dayone.app.ui.theme.dayOneAnimateContentSize
import com.dayone.app.ui.theme.performConfirm
import com.dayone.app.ui.theme.tabularNumbers

@Composable
fun SummaryShareDialog(
    title: String,
    shareSubject: String,
    summaryText: String,
    boldLineCount: Int = 0,
    singleLineIndices: Set<Int> = emptySet(),
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    var copiedFeedback by remember(summaryText) { mutableStateOf(false) }
    val displayText = remember(summaryText, boldLineCount) {
        buildStyledSummaryText(summaryText, boldLineCount)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(24.dp),
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                AutoSizeSingleLineText(
                    text = title,
                    style = MaterialTheme.typography.titleLarge,
                    minFontSize = 15.sp,
                    maxFontSize = 20.sp,
                    modifier = Modifier.weight(1f),
                )
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.size(32.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Κλείσιμο",
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        },
        text = {
            Column(
                modifier = Modifier.dayOneAnimateContentSize(),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 280.dp),
                ) {
                    val baseStyle = MaterialTheme.typography.bodyMedium.tabularNumbers()
                    if (singleLineIndices.isEmpty()) {
                        Text(
                            text = displayText,
                            style = baseStyle,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier
                                .verticalScroll(rememberScrollState())
                                .padding(14.dp),
                        )
                    } else {
                        val lines = remember(summaryText) { summaryText.split("\n") }
                        val lastSingleLineIndex = remember(lines, singleLineIndices) {
                            singleLineIndices.filter { it in lines.indices }.maxOrNull() ?: -1
                        }
                        if (lastSingleLineIndex < 0) {
                            Text(
                                text = displayText,
                                style = baseStyle,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier
                                    .verticalScroll(rememberScrollState())
                                    .padding(14.dp),
                            )
                        } else {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .verticalScroll(rememberScrollState())
                                    .padding(14.dp),
                            ) {
                                for (index in 0..lastSingleLineIndex) {
                                    val isSingleLine = index in singleLineIndices
                                    Text(
                                        text = lines[index],
                                        style = if (index < boldLineCount) {
                                            baseStyle.copy(fontWeight = FontWeight.Bold)
                                        } else {
                                            baseStyle
                                        },
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = if (isSingleLine) 1 else Int.MAX_VALUE,
                                        softWrap = !isSingleLine,
                                        overflow = if (isSingleLine) TextOverflow.Ellipsis else TextOverflow.Clip,
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                }
                                if (lastSingleLineIndex < lines.lastIndex) {
                                    val remainingText = remember(lines, lastSingleLineIndex) {
                                        lines.drop(lastSingleLineIndex + 1).joinToString("\n")
                                    }
                                    val remainingBoldCount = (boldLineCount - (lastSingleLineIndex + 1))
                                        .coerceAtLeast(0)
                                    val remainingStyled = remember(remainingText, remainingBoldCount) {
                                        buildStyledSummaryText(remainingText, remainingBoldCount)
                                    }
                                    Text(
                                        text = remainingStyled,
                                        style = baseStyle,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                }
                            }
                        }
                    }
                }

                AnimatedVisibility(
                    visible = copiedFeedback,
                    enter = fadeIn(DayOneMotion.fastTween()) + expandVertically(DayOneMotion.fastTween()),
                    exit = fadeOut(DayOneMotion.exitTween()) + shrinkVertically(DayOneMotion.exitTween()),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.tertiary,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = "Αντιγράφηκε στο πρόχειρο",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.tertiary,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        },
        confirmButton = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedButton(
                    onClick = {
                        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                        clipboard?.setPrimaryClip(ClipData.newPlainText(shareSubject, summaryText))
                        haptic.performConfirm()
                        copiedFeedback = true
                    },
                    shape = RoundedCornerShape(14.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ContentCopy,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    AutoSizeSingleLineText(
                        text = "Αντιγραφή",
                        style = MaterialTheme.typography.labelLarge,
                        minFontSize = 11.sp,
                        maxFontSize = 14.sp,
                    )
                }
                Button(
                    onClick = {
                        haptic.performConfirm()
                        val sendIntent = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_SUBJECT, shareSubject)
                            putExtra(Intent.EXTRA_TEXT, summaryText)
                        }
                        runCatching {
                            context.startActivity(Intent.createChooser(sendIntent, "Κοινοποίηση σύνοψης"))
                        }
                    },
                    shape = RoundedCornerShape(14.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Share,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    AutoSizeSingleLineText(
                        text = "Κοινοποίηση",
                        style = MaterialTheme.typography.labelLarge,
                        minFontSize = 11.sp,
                        maxFontSize = 14.sp,
                    )
                }
            }
        },
    )
}

internal fun buildStyledSummaryText(
    summaryText: String,
    boldLineCount: Int,
): AnnotatedString = buildAnnotatedString {
    if (boldLineCount <= 0 || summaryText.isEmpty()) {
        append(summaryText)
        return@buildAnnotatedString
    }
    val lines = summaryText.split("\n")
    lines.forEachIndexed { index, line ->
        if (index < boldLineCount) {
            withStyle(SpanStyle(fontWeight = FontWeight.Bold)) {
                append(line)
            }
        } else {
            append(line)
        }
        if (index < lines.lastIndex) {
            append("\n")
        }
    }
}
