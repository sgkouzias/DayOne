package com.dayone.app.ui.sheets

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.TableChart
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dayone.app.data.local.ExportedSheetsFile
import com.dayone.app.domain.sheets.ImportStrategy
import com.dayone.app.domain.sheets.SheetsFileFormat
import com.dayone.app.ui.components.AutoSizeSingleLineText
import com.dayone.app.ui.components.DayOneFeedbackBanner
import com.dayone.app.ui.components.DayOneSectionCard
import com.dayone.app.ui.components.RetainedAnimatedVisibility
import com.dayone.app.ui.theme.DayOneMotion
import com.dayone.app.ui.theme.TABULAR_NUMBERS_FEATURE
import com.dayone.app.ui.theme.performConfirm
import com.dayone.app.ui.theme.tabularNumbers

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GoogleSheetsSyncScreen(
    uiState: GoogleSheetsSyncUiState,
    onBack: () -> Unit,
    onExport: (SheetsFileFormat, (ExportedSheetsFile) -> Unit) -> Unit,
    buildShareIntent: (ExportedSheetsFile) -> android.content.Intent,
    onImportFileSelected: (Uri) -> Unit,
    onSelectStrategy: (ImportStrategy) -> Unit,
    onConfirmImport: () -> Unit,
    onCancelPendingImport: () -> Unit,
    onDismissMessages: () -> Unit,
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current

    val openDocumentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            onImportFileSelected(uri)
        }
    }

    val launchShare = { exported: ExportedSheetsFile ->
        runCatching {
            context.startActivity(buildShareIntent(exported))
        }
        Unit
    }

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
                    AutoSizeSingleLineText(
                        text = "Εξαγωγή & Ενημέρωση ιστορικού",
                        style = MaterialTheme.typography.titleLarge,
                        minFontSize = 14.sp,
                        maxFontSize = 20.sp,
                    )
                },
            )
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            if (uiState.isWorking) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            }

            if (uiState.statusMessage != null) {
                DayOneFeedbackBanner(
                    text = uiState.statusMessage,
                    isError = false,
                    onDismiss = onDismissMessages,
                    dismissLabel = "OK",
                )
            }

            if (uiState.errorMessage != null) {
                DayOneFeedbackBanner(
                    text = uiState.errorMessage,
                    isError = true,
                    onDismiss = onDismissMessages,
                    dismissLabel = "OK",
                )
            }

            // Export Section
            DayOneSectionCard {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.TableChart,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            AutoSizeSingleLineText(
                                text = "Εξαγωγή & Κοινοποίηση",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                minFontSize = 13.sp,
                                maxFontSize = 16.sp,
                            )
                            Text(
                                text = buildAnnotatedString {
                                    val normal = SpanStyle(
                                        fontWeight = FontWeight.Normal,
                                        fontFeatureSettings = TABULAR_NUMBERS_FEATURE,
                                    )
                                    val bold = SpanStyle(
                                        fontWeight = FontWeight.SemiBold,
                                        fontFeatureSettings = TABULAR_NUMBERS_FEATURE,
                                    )
                                    withStyle(normal) { append("Αποθηκευμένα: ") }
                                    withStyle(bold) { append(uiState.currentDaysCount.toString()) }
                                    withStyle(normal) { append(" ημέρες • ") }
                                    withStyle(bold) { append(uiState.currentSlotsCount.toString()) }
                                    withStyle(normal) { append(" διαστήματα ταΐσματος") }
                                },
                                style = MaterialTheme.typography.labelMedium.tabularNumbers(),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }

                    Button(
                        onClick = {
                            haptic.performConfirm()
                            onExport(SheetsFileFormat.XLSX, launchShare)
                        },
                        enabled = !uiState.isWorking,
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary,
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Share,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        AutoSizeSingleLineText(
                            text = "Εξαγωγή & Κοινοποίηση",
                            style = MaterialTheme.typography.labelLarge,
                            minFontSize = 11.sp,
                            maxFontSize = 14.sp,
                        )
                    }

                    OutlinedButton(
                        onClick = {
                            haptic.performConfirm()
                            onExport(SheetsFileFormat.CSV, launchShare)
                        },
                        enabled = !uiState.isWorking,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(46.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Description,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        AutoSizeSingleLineText(
                            text = "Εξαγωγή CSV",
                            style = MaterialTheme.typography.labelLarge,
                            minFontSize = 11.sp,
                            maxFontSize = 14.sp,
                        )
                    }
                }
            }

            // Import Section
            DayOneSectionCard {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Download,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.secondary,
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            AutoSizeSingleLineText(
                                text = "Ενημέρωση ιστορικού",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                minFontSize = 13.sp,
                                maxFontSize = 16.sp,
                            )
                            AutoSizeSingleLineText(
                                text = "Υποστηρίζονται αρχεία .xlsx και .csv",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                minFontSize = 10.sp,
                                maxFontSize = 12.sp,
                            )
                        }
                    }

                    Text(
                        text = "Επιλέξτε αρχείο (.xlsx ή .csv) για ενημέρωση του ιστορικού. Θα δείτε προεπισκόπηση πριν γίνει οποιαδήποτε αλλαγή.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )

                    OutlinedButton(
                        onClick = {
                            openDocumentLauncher.launch(
                                arrayOf(
                                    "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                                    "text/csv",
                                    "text/comma-separated-values",
                                    "application/csv",
                                    "application/vnd.ms-excel",
                                    "*/*",
                                ),
                            )
                        },
                        enabled = !uiState.isWorking,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.FileUpload,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        AutoSizeSingleLineText(
                            text = "Ενημέρωση ιστορικού",
                            style = MaterialTheme.typography.labelLarge,
                            minFontSize = 11.sp,
                            maxFontSize = 14.sp,
                        )
                    }
                }
            }

            // Import Preview & Strategy Confirmation
            RetainedAnimatedVisibility(
                value = uiState.pendingImport,
                enter = fadeIn(DayOneMotion.mediumTween()) + expandVertically(DayOneMotion.mediumTween()),
                exit = fadeOut(DayOneMotion.exitTween()) + shrinkVertically(DayOneMotion.exitTween()),
            ) { previewData ->
                ImportPreviewCard(
                    fileName = uiState.pendingFileName ?: "Αρχείο",
                    parsed = previewData,
                    selectedStrategy = uiState.selectedStrategy,
                    isWorking = uiState.isWorking,
                    onSelectStrategy = onSelectStrategy,
                    onConfirm = onConfirmImport,
                    onCancel = onCancelPendingImport,
                )
            }

            Spacer(modifier = Modifier.height(8.dp))
        }
    }
}
