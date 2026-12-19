package com.dayone.app.domain.sheets

import com.dayone.app.domain.formatter.GREEK_LOCALE
import com.dayone.app.domain.formatter.formatTimeMinutes
import com.dayone.app.domain.model.DayRecord
import com.dayone.app.domain.model.FeedingSlot
import com.dayone.app.domain.model.FeedingType
import com.dayone.app.domain.model.computeSupplementPerFeedingMl
import com.dayone.app.domain.usecase.ResolveWeightCarryForwardUseCase
import com.dayone.app.domain.validation.DayOneValidator
import com.dayone.app.domain.validation.ValidationError
import com.dayone.app.domain.validation.ValidationResult
import org.w3c.dom.Element
import org.w3c.dom.Node
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.nio.charset.StandardCharsets
import java.time.LocalDate
import java.time.format.DateTimeParseException
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import javax.xml.parsers.DocumentBuilderFactory
import kotlin.math.abs
import kotlin.math.roundToInt

class GoogleSheetsCodec(
    private val resolveWeightCarryForward: ResolveWeightCarryForwardUseCase = ResolveWeightCarryForwardUseCase(),
    private val validator: DayOneValidator = DayOneValidator(),
) {

    fun exportToXlsx(records: List<DayRecord>): ByteArray {
        val (dailyRows, slotRows) = buildExportTables(records)
        val out = ByteArrayOutputStream()
        ZipOutputStream(out, StandardCharsets.UTF_8).use { zip ->
            writeZipEntry(zip, "[Content_Types].xml", CONTENT_TYPES_XML)
            writeZipEntry(zip, "_rels/.rels", ROOT_RELS_XML)
            writeZipEntry(zip, "xl/workbook.xml", buildWorkbookXml())
            writeZipEntry(zip, "xl/_rels/workbook.xml.rels", WORKBOOK_RELS_XML)
            writeZipEntry(zip, "xl/styles.xml", STYLES_XML)
            writeZipEntry(
                zip,
                "xl/worksheets/sheet1.xml",
                buildWorksheetXml(
                    headers = GoogleSheetsSchema.DAILY_SUMMARY_HEADERS,
                    rows = dailyRows,
                    colWidths = listOf(14, 20, 18, 25, 11, 11, 12, 20, 26),
                ),
            )
            writeZipEntry(
                zip,
                "xl/worksheets/sheet2.xml",
                buildWorksheetXml(
                    headers = GoogleSheetsSchema.FEEDING_SLOTS_HEADERS,
                    rows = slotRows,
                    colWidths = listOf(14, 16, 14, 17, 34),
                ),
            )
        }
        return out.toByteArray()
    }

    fun exportToCsv(records: List<DayRecord>): ByteArray {
        val (dailyRows, slotRows) = buildExportTables(records)
        val sb = StringBuilder()
        sb.append('\uFEFF')

        sb.append(csvRow(listOf("[${GoogleSheetsSchema.SHEET_DAILY_SUMMARY}]"))).append("\r\n")
        sb.append(csvRow(GoogleSheetsSchema.DAILY_SUMMARY_HEADERS)).append("\r\n")
        dailyRows.forEach { row ->
            sb.append(csvExportRow(row)).append("\r\n")
        }

        sb.append("\r\n")
        sb.append(csvRow(listOf("[${GoogleSheetsSchema.SHEET_FEEDING_SLOTS}]"))).append("\r\n")
        sb.append(csvRow(GoogleSheetsSchema.FEEDING_SLOTS_HEADERS)).append("\r\n")
        slotRows.forEach { row ->
            sb.append(csvExportRow(row)).append("\r\n")
        }

        return sb.toString().toByteArray(StandardCharsets.UTF_8)
    }

    fun parse(bytes: ByteArray): SheetsParseResult {
        if (bytes.isEmpty()) {
            return SheetsParseResult.Error("Το αρχείο είναι κενό.")
        }

        return if (isZipArchive(bytes)) {
            parseXlsx(bytes)
        } else {
            parseCsv(bytes)
        }
    }

    private fun buildExportTables(records: List<DayRecord>): Pair<List<List<ExportCell>>, List<List<ExportCell>>> {
        val sortedRecords = records.sortedBy { it.date }
        val dates = sortedRecords.map { it.date }
        val recordsByDate = sortedRecords.associateBy { it.date }
        val resolvedWeights = resolveWeightCarryForward.resolveSeries(
            dates = dates,
            recordsByDate = recordsByDate,
            priorActualWeight = null,
        )

        val dailyRows = ArrayList<List<ExportCell>>(sortedRecords.size)
        val slotRows = ArrayList<List<ExportCell>>()

        for (record in sortedRecords) {
            val sortedSlots = record.feedingSlots
                .sortedWith(compareBy<FeedingSlot> { it.timeMinutesOfDay }.thenBy { it.orderIndex }.thenBy { it.id })

            val resolvedWeight = resolvedWeights[record.date]
            val weightCell = if (resolvedWeight != null) {
                ExportCell.NumberCell(formatNumber(resolvedWeight.grams))
            } else {
                ExportCell.EmptyCell
            }
            val actualWeightFlag = when {
                resolvedWeight == null -> ExportCell.EmptyCell
                resolvedWeight.isActual -> ExportCell.TextCell("Ναι")
                else -> ExportCell.TextCell("Όχι")
            }

            val totalSupplementMl = sortedSlots.sumOf { (it.amountMl ?: 0).coerceAtLeast(0) }
            val kpiPerFeeding = computeSupplementPerFeedingMl(totalSupplementMl, sortedSlots.size)
            val kpiCell = if (kpiPerFeeding != null) {
                ExportCell.NumberCell(formatNumber(kpiPerFeeding))
            } else {
                ExportCell.EmptyCell
            }

            dailyRows.add(
                listOf(
                    ExportCell.TextCell(record.date.toString()),
                    ExportCell.TextCell(if (record.hasBreastMilk) "Ναι" else "Όχι"),
                    ExportCell.NumberCell(sortedSlots.size.toString()),
                    ExportCell.NumberCell(totalSupplementMl.toString()),
                    ExportCell.NumberCell(record.urineCount.coerceAtLeast(0).toString()),
                    ExportCell.NumberCell(record.stoolCount.coerceAtLeast(0).toString()),
                    weightCell,
                    actualWeightFlag,
                    kpiCell,
                ),
            )

            sortedSlots.forEachIndexed { index, slot ->
                slotRows.add(
                    listOf(
                        ExportCell.TextCell(record.date.toString()),
                        ExportCell.NumberCell((index + 1).toString()),
                        ExportCell.TextCell(formatTimeMinutes(slot.timeMinutesOfDay)),
                        ExportCell.NumberCell((slot.amountMl ?: 0).coerceAtLeast(0).toString()),
                        ExportCell.TextCell(formatSlotNoteForExport(slot)),
                    ),
                )
            }
        }

        return dailyRows to slotRows
    }

    private fun parseXlsx(bytes: ByteArray): SheetsParseResult {
        val entries = try {
            readZipEntries(bytes)
        } catch (e: Exception) {
            return SheetsParseResult.Error("Αδυναμία ανάγνωσης του αρχείου .xlsx (${e.message ?: "μη έγκυρο ZIP"}).")
        }

        val workbookBytes = entries["xl/workbook.xml"]
            ?: return SheetsParseResult.Error("Μη έγκυρο αρχείο .xlsx: λείπει το xl/workbook.xml.")
        val relsBytes = entries["xl/_rels/workbook.xml.rels"]
            ?: return SheetsParseResult.Error("Μη έγκυρο αρχείο .xlsx: λείπει το xl/_rels/workbook.xml.rels.")

        val sharedStrings = entries["xl/sharedStrings.xml"]?.let { ssBytes ->
            try {
                parseSharedStrings(ssBytes)
            } catch (e: Exception) {
                return SheetsParseResult.Error("Σφάλμα κατά την ανάγνωση κειμένων .xlsx.")
            }
        } ?: emptyList()

        val relTargets = try {
            parseRelationships(relsBytes)
        } catch (e: Exception) {
            return SheetsParseResult.Error("Σφάλμα κατά την ανάγνωση συσχετίσεων φύλλων .xlsx.")
        }

        val sheetNameToPath = try {
            parseWorkbookSheets(workbookBytes, relTargets)
        } catch (e: Exception) {
            return SheetsParseResult.Error("Σφάλμα κατά την ανάγνωση φύλλων εργασίας .xlsx.")
        }

        val dailyPath = sheetNameToPath[GoogleSheetsSchema.SHEET_DAILY_SUMMARY]
            ?: return SheetsParseResult.Error(
                "Λείπει η καρτέλα «${GoogleSheetsSchema.SHEET_DAILY_SUMMARY}» από το αρχείο .xlsx.",
            )
        val slotsPath = sheetNameToPath[GoogleSheetsSchema.SHEET_FEEDING_SLOTS]
            ?: return SheetsParseResult.Error(
                "Λείπει η καρτέλα «${GoogleSheetsSchema.SHEET_FEEDING_SLOTS}» από το αρχείο .xlsx.",
            )

        val dailySheetBytes = entries[dailyPath]
            ?: return SheetsParseResult.Error("Δεν βρέθηκαν δεδομένα για την καρτέλα «${GoogleSheetsSchema.SHEET_DAILY_SUMMARY}».")
        val slotsSheetBytes = entries[slotsPath]
            ?: return SheetsParseResult.Error("Δεν βρέθηκαν δεδομένα για την καρτέλα «${GoogleSheetsSchema.SHEET_FEEDING_SLOTS}».")

        val dailyRawRows = try {
            parseWorksheetRows(dailySheetBytes, sharedStrings)
        } catch (e: Exception) {
            return SheetsParseResult.Error("Σφάλμα ανάγνωσης της καρτέλας «${GoogleSheetsSchema.SHEET_DAILY_SUMMARY}».")
        }
        val slotsRawRows = try {
            parseWorksheetRows(slotsSheetBytes, sharedStrings)
        } catch (e: Exception) {
            return SheetsParseResult.Error("Σφάλμα ανάγνωσης της καρτέλας «${GoogleSheetsSchema.SHEET_FEEDING_SLOTS}».")
        }

        return buildValidatedImport(
            format = SheetsFileFormat.XLSX,
            dailyTableRows = dailyRawRows,
            slotTableRows = slotsRawRows,
        )
    }

    private fun parseCsv(bytes: ByteArray): SheetsParseResult {
        val rawText = bytes.toString(StandardCharsets.UTF_8).removePrefix("\uFEFF")
        val nonEmptyLines = rawText.lineSequence().filter { it.isNotBlank() }.toList()
        if (nonEmptyLines.isEmpty()) {
            return SheetsParseResult.Error("Το αρχείο CSV είναι κενό.")
        }

        val delimiter = detectCsvDelimiter(nonEmptyLines)
        val allRows = parseCsvRecords(rawText, delimiter)

        val dailyHeaderIdx = allRows.indexOfFirst { resolveDailyHeaderIndices(it) != null }
        if (dailyHeaderIdx < 0) {
            return SheetsParseResult.Error(
                "Δεν βρέθηκαν οι έγκυρες επικεφαλίδες για τον πίνακα «${GoogleSheetsSchema.SHEET_DAILY_SUMMARY}».",
            )
        }

        val slotsHeaderIdx = allRows.indexOfFirst { rowMatchesHeaders(it, GoogleSheetsSchema.FEEDING_SLOTS_HEADERS) }
        if (slotsHeaderIdx < 0) {
            return SheetsParseResult.Error(
                "Δεν βρέθηκαν οι έγκυρες επικεφαλίδες για τον πίνακα «${GoogleSheetsSchema.SHEET_FEEDING_SLOTS}».",
            )
        }

        val dailyEnd = if (slotsHeaderIdx > dailyHeaderIdx) slotsHeaderIdx else allRows.size
        val slotsEnd = if (dailyHeaderIdx > slotsHeaderIdx) dailyHeaderIdx else allRows.size

        val dailyRows = allRows.subList(dailyHeaderIdx, dailyEnd)
            .filterNot { isSectionMarkerOrBlank(it) }
        val slotsRows = allRows.subList(slotsHeaderIdx, slotsEnd)
            .filterNot { isSectionMarkerOrBlank(it) }

        return buildValidatedImport(
            format = SheetsFileFormat.CSV,
            dailyTableRows = dailyRows,
            slotTableRows = slotsRows,
        )
    }

    private fun buildValidatedImport(
        format: SheetsFileFormat,
        dailyTableRows: List<List<String>>,
        slotTableRows: List<List<String>>,
    ): SheetsParseResult {
        val cleanDaily = dailyTableRows.filter { row -> row.any { it.isNotBlank() } }
        val cleanSlots = slotTableRows.filter { row -> row.any { it.isNotBlank() } }

        val dailyIndices = cleanDaily.firstOrNull()?.let(::resolveDailyHeaderIndices)
        if (dailyIndices == null) {
            return SheetsParseResult.Error(
                "Οι επικεφαλίδες του πίνακα «${GoogleSheetsSchema.SHEET_DAILY_SUMMARY}» δεν συμφωνούν με το σχήμα: ${GoogleSheetsSchema.REQUIRED_DAILY_SUMMARY_HEADERS.joinToString(", ")}.",
            )
        }
        if (cleanSlots.isEmpty() || !rowMatchesHeaders(cleanSlots.first(), GoogleSheetsSchema.FEEDING_SLOTS_HEADERS)) {
            return SheetsParseResult.Error(
                "Οι επικεφαλίδες του πίνακα «${GoogleSheetsSchema.SHEET_FEEDING_SLOTS}» δεν συμφωνούν με το σχήμα: ${GoogleSheetsSchema.FEEDING_SLOTS_HEADERS.joinToString(", ")}.",
            )
        }

        val parsedSlotsByDate = linkedMapOf<LocalDate, MutableList<ParsedSlotRow>>()
        for (idx in 1 until cleanSlots.size) {
            val row = cleanSlots[idx]
            val rowNum = idx + 1
            val dateStr = row.getOrElse(0) { "" }.trim()
            val seqStr = row.getOrElse(1) { "" }.trim()
            val timeStr = row.getOrElse(2) { "" }.trim()
            val amountStr = row.getOrElse(3) { "" }.trim()
            val noteRaw = row.getOrElse(4) { "" }.trim()

            val date = parseFlexibleDate(dateStr)
                ?: return SheetsParseResult.Error("Μη έγκυρη ημερομηνία «$dateStr» στον πίνακα «${GoogleSheetsSchema.SHEET_FEEDING_SLOTS}» (γραμμή $rowNum).")

            val seqNum = parseNonNegativeInt(seqStr)
                ?: return SheetsParseResult.Error("Μη έγκυρος αύξων αριθμός «$seqStr» στον πίνακα διαστημάτων (γραμμή $rowNum).")
            if (seqNum < 1) {
                return SheetsParseResult.Error("Ο αύξων αριθμός ταΐσματος πρέπει να είναι >= 1 ($date, γραμμή $rowNum).")
            }

            val timeMinutes = parseFlexibleTimeMinutes(timeStr)
                ?: return SheetsParseResult.Error("Μη έγκυρη ώρα έναρξης «$timeStr» στον πίνακα διαστημάτων (γραμμή $rowNum, αναμένεται HH:mm).")

            val amountMl = if (amountStr.isBlank()) {
                0
            } else {
                parseNonNegativeInt(amountStr)
                    ?: return SheetsParseResult.Error("Μη έγκυρο ποσό ml «$amountStr» στον πίνακα διαστημάτων (γραμμή $rowNum).")
            }
            if (amountMl > DayOneValidator.MAX_SLOT_AMOUNT_ML) {
                return SheetsParseResult.Error(
                    "Το ποσό ml «$amountMl» στον πίνακα διαστημάτων υπερβαίνει το όριο των ${DayOneValidator.MAX_SLOT_AMOUNT_ML} ml ανά γεύμα (γραμμή $rowNum).",
                )
            }

            val (feedingType, noteText) = parseSlotNoteFromImport(noteRaw, amountMl)
            val slot = FeedingSlot(
                id = 0L,
                dayDate = date,
                timeMinutesOfDay = timeMinutes,
                feedingType = feedingType,
                amountMl = amountMl.takeIf { it > 0 },
                note = noteText,
                orderIndex = seqNum - 1,
            )
            val slotValidation = validator.validateSlotFields(slot)
            if (slotValidation is ValidationResult.Invalid) {
                return SheetsParseResult.Error(
                    validationErrorImportMessage(slotValidation.reason, "γραμμή $rowNum, $date"),
                )
            }
            val list = parsedSlotsByDate.getOrPut(date) { mutableListOf() }

            list.add(
                ParsedSlotRow(
                    sequenceNumber = seqNum,
                    slot = slot,
                ),
            )
        }

        val dailyByDate = linkedMapOf<LocalDate, DayRecord>()
        for (idx in 1 until cleanDaily.size) {
            val row = cleanDaily[idx]
            val rowNum = idx + 1

            val dateStr = row.getOrElse(dailyIndices.dateIdx) { "" }.trim()
            val breastMilkStr = row.getOrElse(dailyIndices.breastMilkIdx) { "" }.trim()
            val feedCountStr = row.getOrElse(dailyIndices.feedCountIdx) { "" }.trim()
            val suppSumStr = row.getOrElse(dailyIndices.suppSumIdx) { "" }.trim()
            val urineStr = row.getOrElse(dailyIndices.urineIdx) { "" }.trim()
            val stoolStr = row.getOrElse(dailyIndices.stoolIdx) { "" }.trim()
            val weightStr = row.getOrElse(dailyIndices.weightIdx) { "" }.trim()
            val actualWeightStr = row.getOrElse(dailyIndices.actualWeightIdx) { "" }.trim()
            // Optional KPI column (dailyIndices.kpiIdx) is accepted when present or absent;
            // the KPI is always recalculated automatically from the imported feeding slots.

            val date = parseFlexibleDate(dateStr)
                ?: return SheetsParseResult.Error("Μη έγκυρη ημερομηνία «$dateStr» στον πίνακα «${GoogleSheetsSchema.SHEET_DAILY_SUMMARY}» (γραμμή $rowNum).")

            if (dailyByDate.containsKey(date)) {
                return SheetsParseResult.Error("Διπλότυπη ημερομηνία «$date» στον πίνακα «${GoogleSheetsSchema.SHEET_DAILY_SUMMARY}».")
            }

            // Validated for schema compliance; hasBreastMilk is derived automatically from imported slots.
            parseGreekBoolean(breastMilkStr)
                ?: return SheetsParseResult.Error("Μη έγκυρη τιμή «$breastMilkStr» στη στήλη Μητρικός_Θηλασμός (γραμμή $rowNum, αναμένεται Ναι/Όχι).")

            if (feedCountStr.isNotBlank()) {
                parseNonNegativeInt(feedCountStr)
                    ?: return SheetsParseResult.Error("Μη έγκυρο Πλήθος_Θηλασμών «$feedCountStr» (γραμμή $rowNum).")
            }

            if (suppSumStr.isNotBlank()) {
                parseNonNegativeInt(suppSumStr)
                    ?: return SheetsParseResult.Error("Μη έγκυρο Σύνολο_Συμπληρώματος_ml «$suppSumStr» (γραμμή $rowNum).")
            }

            val urineCount = if (urineStr.isBlank()) {
                0
            } else {
                parseNonNegativeInt(urineStr)
                    ?: return SheetsParseResult.Error("Μη έγκυρη τιμή Ούρηση «$urineStr» (γραμμή $rowNum).")
            }
            if (urineCount > DayOneValidator.MAX_DIAPER_COUNT) {
                return SheetsParseResult.Error(
                    "Η τιμή Ούρηση «$urineCount» υπερβαίνει το όριο των ${DayOneValidator.MAX_DIAPER_COUNT} ανά ημέρα (γραμμή $rowNum).",
                )
            }

            val stoolCount = if (stoolStr.isBlank()) {
                0
            } else {
                parseNonNegativeInt(stoolStr)
                    ?: return SheetsParseResult.Error("Μη έγκυρη τιμή Κένωση «$stoolStr» (γραμμή $rowNum).")
            }
            if (stoolCount > DayOneValidator.MAX_DIAPER_COUNT) {
                return SheetsParseResult.Error(
                    "Η τιμή Κένωση «$stoolCount» υπερβαίνει το όριο των ${DayOneValidator.MAX_DIAPER_COUNT} ανά ημέρα (γραμμή $rowNum).",
                )
            }

            val parsedWeight = if (weightStr.isBlank()) {
                null
            } else {
                parsePositiveFloat(weightStr)
                    ?: return SheetsParseResult.Error("Μη έγκυρο Βάρος_g «$weightStr» (γραμμή $rowNum, πρέπει να είναι θετικός αριθμός).")
            }
            if (parsedWeight != null &&
                (parsedWeight < DayOneValidator.MIN_WEIGHT_GRAMS || parsedWeight > DayOneValidator.MAX_WEIGHT_GRAMS)
            ) {
                return SheetsParseResult.Error(
                    "Το Βάρος_g «$weightStr» είναι εκτός επιτρεπτού εύρους 500 – 25.000 g (γραμμή $rowNum).",
                )
            }

            val isActualWeight = when {
                actualWeightStr.isBlank() -> false
                else -> parseGreekBoolean(actualWeightStr)
                    ?: return SheetsParseResult.Error("Μη έγκυρη τιμή Πραγματική_Ζύγιση «$actualWeightStr» (γραμμή $rowNum, αναμένεται Ναι/Όχι).")
            }

            if (isActualWeight && parsedWeight == null) {
                return SheetsParseResult.Error("Δηλώθηκε Πραγματική_Ζύγιση = Ναι χωρίς τιμή βάρους για την ημέρα $date (γραμμή $rowNum).")
            }

            val slotsForDay = parsedSlotsByDate[date]
                .orEmpty()
                .sortedWith(compareBy<ParsedSlotRow> { it.sequenceNumber }.thenBy { it.slot.timeMinutesOfDay })
                .mapIndexed { slotIdx, item -> item.slot.copy(orderIndex = slotIdx) }

            val dayRecord = DayRecord(
                date = date,
                urineCount = urineCount,
                stoolCount = stoolCount,
                weightGrams = if (isActualWeight) parsedWeight else null,
                isActualWeightMeasurement = isActualWeight && parsedWeight != null,
                feedingSlots = slotsForDay,
            )
            val recordValidation = validator.validateDayRecord(dayRecord)
            if (recordValidation is ValidationResult.Invalid) {
                return SheetsParseResult.Error(
                    validationErrorImportMessage(recordValidation.reason, "γραμμή $rowNum, $date"),
                )
            }
            dailyByDate[date] = dayRecord
        }

        // Handle dates present only in Table 2 by constructing a DayRecord for them safely
        for ((date, rawSlots) in parsedSlotsByDate) {
            if (!dailyByDate.containsKey(date)) {
                val sortedSlots = rawSlots
                    .sortedWith(compareBy<ParsedSlotRow> { it.sequenceNumber }.thenBy { it.slot.timeMinutesOfDay })
                    .mapIndexed { slotIdx, item -> item.slot.copy(orderIndex = slotIdx) }
                val dayRecord = DayRecord(
                    date = date,
                    feedingSlots = sortedSlots,
                )
                val recordValidation = validator.validateDayRecord(dayRecord)
                if (recordValidation is ValidationResult.Invalid) {
                    return SheetsParseResult.Error(
                        validationErrorImportMessage(recordValidation.reason, date.toString()),
                    )
                }
                dailyByDate[date] = dayRecord
            }
        }

        val finalRecords = dailyByDate.values.sortedBy { it.date }
        if (finalRecords.isEmpty()) {
            return SheetsParseResult.Error("Δεν βρέθηκαν καταχωρήσεις ημερών για εισαγωγή στο αρχείο.")
        }

        val totalSlots = finalRecords.sumOf { it.feedingSlots.size }
        val actualWeights = finalRecords.count { it.isActualWeightMeasurement && it.weightGrams != null }

        return SheetsParseResult.Success(
            ParsedSheetsImport(
                format = format,
                records = finalRecords,
                totalSlotsCount = totalSlots,
                actualWeightsCount = actualWeights,
                minDate = finalRecords.firstOrNull()?.date,
                maxDate = finalRecords.lastOrNull()?.date,
            ),
        )
    }

    private fun formatSlotNoteForExport(slot: FeedingSlot): String {
        val typeLabel = when (slot.feedingType) {
            FeedingType.BREAST -> "Μητρικός"
            FeedingType.SUPPLEMENT -> "Συμπλήρωμα"
            FeedingType.MIXED -> "Μικτό"
        }
        val cleanNote = slot.note.trim()
        return if (cleanNote.isBlank()) typeLabel else "$typeLabel | $cleanNote"
    }

    private fun parseSlotNoteFromImport(rawNote: String, amountMl: Int): Pair<FeedingType, String> {
        val trimmed = rawNote.trim()
        if (trimmed.isBlank()) {
            val inferred = if (amountMl > 0) FeedingType.SUPPLEMENT else FeedingType.BREAST
            return inferred to ""
        }

        val parts = trimmed.split('|', limit = 2)
        val firstToken = parts[0].trim()
        val parsedType = matchFeedingType(firstToken)
        if (parsedType != null) {
            val remainder = if (parts.size > 1) parts[1].trim() else ""
            return parsedType to remainder
        }

        val fallbackType = if (amountMl > 0) FeedingType.MIXED else FeedingType.BREAST
        return fallbackType to trimmed
    }

    private fun matchFeedingType(token: String): FeedingType? {
        return when (token.lowercase(GREEK_LOCALE)) {
            "μητρικός", "μητρικος", "breast" -> FeedingType.BREAST
            "συμπλήρωμα", "συμπληρωμα", "supplement" -> FeedingType.SUPPLEMENT
            "μικτό", "μικτο", "mixed" -> FeedingType.MIXED
            else -> null
        }
    }

    private fun resolveDailyHeaderIndices(row: List<String>): DailyHeaderIndices? {
        val headerMap = linkedMapOf<String, Int>()
        row.forEachIndexed { idx, raw ->
            val trimmed = raw.trim()
            if (trimmed.isNotEmpty() && !headerMap.containsKey(trimmed)) {
                headerMap[trimmed] = idx
            }
        }
        val req = GoogleSheetsSchema.REQUIRED_DAILY_SUMMARY_HEADERS
        val dateIdx = headerMap[req[0]] ?: return null
        val breastMilkIdx = headerMap[req[1]] ?: return null
        val feedCountIdx = headerMap[req[2]] ?: return null
        val suppSumIdx = headerMap[req[3]] ?: return null
        val urineIdx = headerMap[req[4]] ?: return null
        val stoolIdx = headerMap[req[5]] ?: return null
        val weightIdx = headerMap[req[6]] ?: return null
        val actualWeightIdx = headerMap[req[7]] ?: return null

        val kpiIdx = row.indexOfFirst { cell ->
            val normalized = cell.trim().lowercase(GREEK_LOCALE)
            normalized in OPTIONAL_KPI_HEADER_ALIASES
        }.takeIf { it >= 0 }

        return DailyHeaderIndices(
            dateIdx = dateIdx,
            breastMilkIdx = breastMilkIdx,
            feedCountIdx = feedCountIdx,
            suppSumIdx = suppSumIdx,
            urineIdx = urineIdx,
            stoolIdx = stoolIdx,
            weightIdx = weightIdx,
            actualWeightIdx = actualWeightIdx,
            kpiIdx = kpiIdx,
        )
    }

    private fun rowMatchesHeaders(row: List<String>, expectedHeaders: List<String>): Boolean {
        if (row.size < expectedHeaders.size) return false
        return expectedHeaders.indices.all { i ->
            row[i].trim() == expectedHeaders[i]
        }
    }

    private fun isSectionMarkerOrBlank(row: List<String>): Boolean {
        val nonBlank = row.filter { it.isNotBlank() }
        if (nonBlank.isEmpty()) return true
        val first = nonBlank.first().trim()
        return nonBlank.size == 1 && first.startsWith("[") && first.endsWith("]")
    }

    private fun parseFlexibleDate(raw: String): LocalDate? {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return null
        try {
            return LocalDate.parse(trimmed)
        } catch (_: DateTimeParseException) {
            // Fall through to serial date check
        }
        val serialDouble = trimmed.replace(',', '.').toDoubleOrNull() ?: return null
        val serialDays = serialDouble.toLong()
        if (serialDays < 20_000L || serialDays > 100_000L) return null
        return LocalDate.of(1899, 12, 30).plusDays(serialDays)
    }

    private fun parseFlexibleTimeMinutes(raw: String): Int? {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return null

        val colonMatch = TIME_REGEX.matchEntire(trimmed)
        if (colonMatch != null) {
            val hours = colonMatch.groupValues[1].toIntOrNull() ?: return null
            val minutes = colonMatch.groupValues[2].toIntOrNull() ?: return null
            if (hours !in 0..23 || minutes !in 0..59) return null
            return hours * 60 + minutes
        }

        // Google Sheets / Excel fractional day serial (0.0 .. < 1.0)
        val fraction = trimmed.replace(',', '.').toDoubleOrNull() ?: return null
        if (fraction < 0.0 || fraction >= 1.0) return null
        return (fraction * 1440.0).roundToInt().coerceIn(0, 1439)
    }

    private fun parseGreekBoolean(raw: String): Boolean? {
        return when (raw.trim().lowercase(GREEK_LOCALE)) {
            "ναι", "yes", "true", "1" -> true
            "όχι", "οχι", "no", "false", "0" -> false
            else -> null
        }
    }

    private fun parseNonNegativeInt(raw: String): Int? {
        val trimmed = raw.trim()
        trimmed.toIntOrNull()?.let { return it.takeIf { v -> v >= 0 } }
        val asDouble = trimmed.replace(',', '.').toDoubleOrNull() ?: return null
        if (!asDouble.isFinite() || asDouble < 0.0) return null
        val rounded = asDouble.roundToInt()
        return if (abs(asDouble - rounded) < 1e-4) rounded else null
    }

    private fun parsePositiveFloat(raw: String): Float? {
        val normalized = raw.trim().replace(',', '.')
        val value = normalized.toFloatOrNull() ?: return null
        return if (value.isFinite() && value > 0f) value else null
    }

    private fun formatNumber(value: Float): String {
        val rounded = value.roundToInt()
        return if (abs(value - rounded) < 0.01f) {
            rounded.toString()
        } else {
            String.format(Locale.US, "%.1f", value)
        }
    }

    // --- ZIP / OOXML Helpers ---

    private fun isZipArchive(bytes: ByteArray): Boolean =
        bytes.size >= 4 &&
            bytes[0] == 0x50.toByte() &&
            bytes[1] == 0x4B.toByte() &&
            bytes[2] == 0x03.toByte() &&
            bytes[3] == 0x04.toByte()

    private fun readZipEntries(bytes: ByteArray): Map<String, ByteArray> {
        val result = linkedMapOf<String, ByteArray>()
        var totalUncompressed = 0L
        ZipInputStream(ByteArrayInputStream(bytes)).use { zis ->
            var entry = zis.nextEntry
            while (entry != null) {
                if (!entry.isDirectory) {
                    val out = ByteArrayOutputStream()
                    val buffer = ByteArray(8192)
                    var read = zis.read(buffer)
                    while (read > 0) {
                        totalUncompressed += read
                        if (totalUncompressed > MAX_XLSX_UNCOMPRESSED_BYTES) {
                            error("Υπερβολικά μεγάλο αρχείο .xlsx.")
                        }
                        out.write(buffer, 0, read)
                        read = zis.read(buffer)
                    }
                    result[entry.name.trimStart('/')] = out.toByteArray()
                }
                zis.closeEntry()
                entry = zis.nextEntry
            }
        }
        return result
    }

    private fun newXmlDocument(bytes: ByteArray) = DocumentBuilderFactory.newInstance().apply {
        isNamespaceAware = true
        runCatching { setFeature("http://apache.org/xml/features/disallow-doctype-decl", true) }
        runCatching { setFeature("http://xml.org/sax/features/external-general-entities", false) }
        runCatching { setFeature("http://xml.org/sax/features/external-parameter-entities", false) }
    }.newDocumentBuilder().parse(ByteArrayInputStream(bytes))

    private fun parseSharedStrings(bytes: ByteArray): List<String> {
        val doc = newXmlDocument(bytes)
        val siNodes = doc.getElementsByTagName("si")
        val list = ArrayList<String>(siNodes.length)
        for (i in 0 until siNodes.length) {
            val si = siNodes.item(i) as? Element ?: continue
            val tNodes = si.getElementsByTagName("t")
            if (tNodes.length == 0) {
                list.add("")
            } else if (tNodes.length == 1) {
                list.add(tNodes.item(0).textContent ?: "")
            } else {
                val sb = StringBuilder()
                for (j in 0 until tNodes.length) {
                    sb.append(tNodes.item(j).textContent ?: "")
                }
                list.add(sb.toString())
            }
        }
        return list
    }

    private fun parseRelationships(bytes: ByteArray): Map<String, String> {
        val doc = newXmlDocument(bytes)
        val rels = doc.getElementsByTagName("Relationship")
        val map = linkedMapOf<String, String>()
        for (i in 0 until rels.length) {
            val el = rels.item(i) as? Element ?: continue
            val id = el.getAttribute("Id")
            val target = el.getAttribute("Target")
            if (id.isNotBlank() && target.isNotBlank()) {
                val normalized = target.trimStart('/').let {
                    if (it.startsWith("xl/")) it else "xl/$it"
                }
                map[id] = normalized
            }
        }
        return map
    }

    private fun parseWorkbookSheets(bytes: ByteArray, relTargets: Map<String, String>): Map<String, String> {
        val doc = newXmlDocument(bytes)
        val sheets = doc.getElementsByTagName("sheet")
        val map = linkedMapOf<String, String>()
        for (i in 0 until sheets.length) {
            val el = sheets.item(i) as? Element ?: continue
            val name = el.getAttribute("name")
            val rId = el.getAttributeNS(REL_NS, "id")
                .ifBlank { el.getAttribute("r:id") }
                .ifBlank { el.getAttribute("id") }
            val target = relTargets[rId]
            if (name.isNotBlank() && target != null) {
                map[name] = target
            }
        }
        return map
    }

    private fun parseWorksheetRows(bytes: ByteArray, sharedStrings: List<String>): List<List<String>> {
        val doc = newXmlDocument(bytes)
        val rowNodes = doc.getElementsByTagName("row")
        val parsedRows = ArrayList<List<String>>(rowNodes.length)

        for (i in 0 until rowNodes.length) {
            val rowEl = rowNodes.item(i) as? Element ?: continue
            val rowMap = sortedMapOf<Int, String>()
            val children = rowEl.childNodes
            var fallbackCol = 0

            for (j in 0 until children.length) {
                val node = children.item(j)
                if (node.nodeType != Node.ELEMENT_NODE) continue
                val cellEl = node as Element
                val localName = cellEl.localName ?: cellEl.tagName
                if (localName != "c") continue

                val ref = cellEl.getAttribute("r")
                val colIndex = if (ref.isNotBlank()) columnIndexFromRef(ref) else fallbackCol
                fallbackCol = colIndex + 1

                val value = extractCellValue(cellEl, sharedStrings)
                rowMap[colIndex] = value
            }

            if (rowMap.isEmpty()) {
                parsedRows.add(emptyList())
            } else {
                val maxCol = rowMap.lastKey()
                val rowList = MutableList(maxCol + 1) { "" }
                rowMap.forEach { (col, text) -> rowList[col] = text }
                parsedRows.add(rowList)
            }
        }
        return parsedRows
    }

    private fun extractCellValue(cellEl: Element, sharedStrings: List<String>): String {
        val type = cellEl.getAttribute("t")
        return when (type) {
            "inlineStr" -> {
                val isNode = findFirstChildElement(cellEl, "is") ?: return ""
                val tNodes = isNode.getElementsByTagName("t")
                buildString {
                    for (i in 0 until tNodes.length) {
                        append(tNodes.item(i).textContent ?: "")
                    }
                }
            }
            "s" -> {
                val vText = findFirstChildElement(cellEl, "v")?.textContent?.trim() ?: return ""
                val idx = vText.toIntOrNull() ?: return ""
                sharedStrings.getOrElse(idx) { "" }
            }
            "b" -> {
                val vText = findFirstChildElement(cellEl, "v")?.textContent?.trim() ?: return ""
                if (vText == "1" || vText.equals("true", ignoreCase = true)) "TRUE" else "FALSE"
            }
            else -> {
                findFirstChildElement(cellEl, "v")?.textContent ?: ""
            }
        }
    }

    private fun findFirstChildElement(parent: Element, name: String): Element? {
        val children = parent.childNodes
        for (i in 0 until children.length) {
            val node = children.item(i)
            if (node.nodeType == Node.ELEMENT_NODE) {
                val el = node as Element
                if ((el.localName ?: el.tagName) == name) return el
            }
        }
        return null
    }

    private fun columnIndexFromRef(ref: String): Int {
        var col = 0
        for (ch in ref) {
            if (ch in 'A'..'Z') {
                col = col * 26 + (ch - 'A' + 1)
            } else if (ch in 'a'..'z') {
                col = col * 26 + (ch - 'a' + 1)
            } else {
                break
            }
        }
        return (col - 1).coerceAtLeast(0)
    }

    private fun columnRef(colIndex: Int): String {
        var index = colIndex
        val sb = StringBuilder()
        while (index >= 0) {
            sb.append(('A'.code + (index % 26)).toChar())
            index = index / 26 - 1
        }
        return sb.reverse().toString()
    }

    private fun writeZipEntry(zip: ZipOutputStream, name: String, content: String) {
        zip.putNextEntry(ZipEntry(name))
        zip.write(content.toByteArray(StandardCharsets.UTF_8))
        zip.closeEntry()
    }

    private fun buildWorkbookXml(): String = """
        <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
        <workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships">
          <sheets>
            <sheet name="${escapeXml(GoogleSheetsSchema.SHEET_DAILY_SUMMARY)}" sheetId="1" r:id="rId1"/>
            <sheet name="${escapeXml(GoogleSheetsSchema.SHEET_FEEDING_SLOTS)}" sheetId="2" r:id="rId2"/>
          </sheets>
        </workbook>
    """.trimIndent()

    private fun buildWorksheetXml(
        headers: List<String>,
        rows: List<List<ExportCell>>,
        colWidths: List<Int>,
    ): String {
        val sb = StringBuilder()
        sb.append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
        sb.append('\n')
        sb.append("""<worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">""")
        sb.append("<cols>")
        colWidths.forEachIndexed { idx, width ->
            val colIdx = idx + 1
            sb.append("""<col min="$colIdx" max="$colIdx" width="$width" customWidth="1"/>""")
        }
        sb.append("</cols>")
        sb.append("<sheetData>")

        // Header row (row 1, style s="1")
        sb.append("""<row r="1">""")
        headers.forEachIndexed { colIdx, header ->
            val cellRef = "${columnRef(colIdx)}1"
            sb.append("""<c r="$cellRef" t="inlineStr" s="1"><is><t>${escapeXml(header)}</t></is></c>""")
        }
        sb.append("</row>")

        // Data rows
        rows.forEachIndexed { rowOffset, rowCells ->
            val excelRow = rowOffset + 2
            sb.append("""<row r="$excelRow">""")
            rowCells.forEachIndexed { colIdx, cell ->
                val cellRef = "${columnRef(colIdx)}$excelRow"
                when (cell) {
                    is ExportCell.TextCell -> {
                        val preserveSpace = if (cell.text.startsWith(" ") || cell.text.endsWith(" ")) {
                            """ xml:space="preserve""""
                        } else {
                            ""
                        }
                        sb.append("""<c r="$cellRef" t="inlineStr"><is><t$preserveSpace>${escapeXml(cell.text)}</t></is></c>""")
                    }
                    is ExportCell.NumberCell -> {
                        sb.append("""<c r="$cellRef"><v>${cell.numericText}</v></c>""")
                    }
                    ExportCell.EmptyCell -> Unit
                }
            }
            sb.append("</row>")
        }

        sb.append("</sheetData></worksheet>")
        return sb.toString()
    }

    private fun escapeXml(raw: String): String = buildString(raw.length) {
        for (ch in raw) {
            when (ch) {
                '&' -> append("&amp;")
                '<' -> append("&lt;")
                '>' -> append("&gt;")
                '"' -> append("&quot;")
                '\'' -> append("&apos;")
                else -> append(ch)
            }
        }
    }

    // --- CSV Helpers ---

    private fun validationErrorImportMessage(error: ValidationError, context: String): String = when (error) {
        ValidationError.NEGATIVE_URINE_COUNT ->
            "Μη έγκυρη τιμή Ούρηση: δεν μπορεί να είναι αρνητική ($context)."
        ValidationError.URINE_COUNT_TOO_HIGH ->
            "Η τιμή Ούρηση υπερβαίνει το όριο των ${DayOneValidator.MAX_DIAPER_COUNT} ανά ημέρα ($context)."
        ValidationError.NEGATIVE_STOOL_COUNT ->
            "Μη έγκυρη τιμή Κένωση: δεν μπορεί να είναι αρνητική ($context)."
        ValidationError.STOOL_COUNT_TOO_HIGH ->
            "Η τιμή Κένωση υπερβαίνει το όριο των ${DayOneValidator.MAX_DIAPER_COUNT} ανά ημέρα ($context)."
        ValidationError.INVALID_WEIGHT_GRAMS ->
            "Το Βάρος_g είναι εκτός επιτρεπτού εύρους 500 – 25.000 g ($context)."
        ValidationError.NEGATIVE_SLOT_AMOUNT_ML ->
            "Τα ml συμπληρώματος δεν μπορούν να είναι αρνητικά ($context)."
        ValidationError.SLOT_AMOUNT_ML_TOO_HIGH ->
            "Τα ml ανά γεύμα υπερβαίνουν το όριο των ${DayOneValidator.MAX_SLOT_AMOUNT_ML} ml ($context)."
        ValidationError.DAILY_SUPPLEMENT_ML_TOO_HIGH ->
            "Το ημερήσιο σύνολο συμπληρώματος υπερβαίνει το όριο των ${DayOneValidator.MAX_DAILY_SUPPLEMENT_ML} ml ($context)."
        ValidationError.INVALID_TIME_MINUTES ->
            "Μη έγκυρη ώρα έναρξης στον πίνακα διαστημάτων ($context)."
    }

    private fun csvRow(fields: List<String>): String =
        fields.joinToString(",") { formatCsvCell(it, neutralizeFormulas = true) }

    private fun csvExportRow(cells: List<ExportCell>): String =
        cells.joinToString(",") { cell ->
            when (cell) {
                is ExportCell.TextCell -> formatCsvCell(cell.text, neutralizeFormulas = true)
                is ExportCell.NumberCell -> formatCsvCell(cell.numericText, neutralizeFormulas = false)
                ExportCell.EmptyCell -> ""
            }
        }

    private fun detectCsvDelimiter(lines: List<String>): Char {
        val sample = lines.take(10)
        var commaOutsideQuotes = 0
        var semiOutsideQuotes = 0
        for (line in sample) {
            var inQuotes = false
            for (ch in line) {
                when (ch) {
                    '"' -> inQuotes = !inQuotes
                    ',' -> if (!inQuotes) commaOutsideQuotes++
                    ';' -> if (!inQuotes) semiOutsideQuotes++
                }
            }
        }
        return if (semiOutsideQuotes > commaOutsideQuotes) ';' else ','
    }

    private fun parseCsvRecords(text: String, delimiter: Char): List<List<String>> {
        val rows = ArrayList<List<String>>()
        var currentRow = ArrayList<String>()
        val field = StringBuilder()
        var inQuotes = false
        var i = 0

        while (i < text.length) {
            val ch = text[i]
            if (inQuotes) {
                if (ch == '"') {
                    if (i + 1 < text.length && text[i + 1] == '"') {
                        field.append('"')
                        i += 2
                        continue
                    } else {
                        inQuotes = false
                    }
                } else {
                    field.append(ch)
                }
            } else {
                when (ch) {
                    '"' -> inQuotes = true
                    delimiter -> {
                        currentRow.add(field.toString())
                        field.setLength(0)
                    }
                    '\r' -> {
                        if (i + 1 < text.length && text[i + 1] == '\n') i++
                        currentRow.add(field.toString())
                        field.setLength(0)
                        rows.add(currentRow)
                        currentRow = ArrayList()
                    }
                    '\n' -> {
                        currentRow.add(field.toString())
                        field.setLength(0)
                        rows.add(currentRow)
                        currentRow = ArrayList()
                    }
                    else -> field.append(ch)
                }
            }
            i++
        }

        if (field.isNotEmpty() || currentRow.isNotEmpty()) {
            currentRow.add(field.toString())
            rows.add(currentRow)
        }
        return rows
    }

    private sealed interface ExportCell {
        data class TextCell(val text: String) : ExportCell
        data class NumberCell(val numericText: String) : ExportCell
        data object EmptyCell : ExportCell
    }

    private data class DailyHeaderIndices(
        val dateIdx: Int,
        val breastMilkIdx: Int,
        val feedCountIdx: Int,
        val suppSumIdx: Int,
        val urineIdx: Int,
        val stoolIdx: Int,
        val weightIdx: Int,
        val actualWeightIdx: Int,
        val kpiIdx: Int?,
    )

    private data class ParsedSlotRow(
        val sequenceNumber: Int,
        val slot: FeedingSlot,
    )

    companion object {
        private val OPTIONAL_KPI_HEADER_ALIASES = setOf(
            GoogleSheetsSchema.KPI_SUPPLEMENT_PER_FEEDING_HEADER.lowercase(GREEK_LOCALE),
            "συμπλήρωμα_ανά_θηλασμό",
            "συμπληρωμα_ανα_θηλασμο_ml",
            "συμπληρωμα_ανα_θηλασμο",
            "συμπλήρωμα ανά θηλασμό",
            "kpi",
            "supplement_per_feeding",
            "supplement_per_feeding_ml",
        )
        private val FORMULA_TRIGGER_CHARS = charArrayOf('=', '+', '-', '@', '\t', '\r')
        private val TIME_REGEX = Regex("^(\\d{1,2}):(\\d{2})(?::\\d{2})?$")
        private const val REL_NS = "http://schemas.openxmlformats.org/officeDocument/2006/relationships"
        private const val MAX_XLSX_UNCOMPRESSED_BYTES = 20L * 1024L * 1024L

        internal fun neutralizeCsvFormula(value: String): String {
            if (value.isEmpty()) return value
            val first = value[0]
            if (first in FORMULA_TRIGGER_CHARS) {
                return "'$value"
            }
            val trimmedLeadingSpaces = value.trimStart(' ')
            if (trimmedLeadingSpaces.isNotEmpty() && trimmedLeadingSpaces[0] in FORMULA_TRIGGER_CHARS) {
                return "'$value"
            }
            return value
        }

        internal fun formatCsvCell(value: String, neutralizeFormulas: Boolean = true): String {
            val safe = if (neutralizeFormulas) neutralizeCsvFormula(value) else value
            return if (
                safe.contains(',') ||
                safe.contains('"') ||
                safe.contains('\n') ||
                safe.contains('\r') ||
                safe.contains(';') ||
                safe.contains('\t')
            ) {
                "\"${safe.replace("\"", "\"\"")}\""
            } else {
                safe
            }
        }

        private val CONTENT_TYPES_XML = """
            <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
            <Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
              <Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
              <Default Extension="xml" ContentType="application/xml"/>
              <Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/>
              <Override PartName="/xl/worksheets/sheet1.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>
              <Override PartName="/xl/worksheets/sheet2.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>
              <Override PartName="/xl/styles.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.styles+xml"/>
            </Types>
        """.trimIndent()

        private val ROOT_RELS_XML = """
            <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
            <Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
              <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="xl/workbook.xml"/>
            </Relationships>
        """.trimIndent()

        private val WORKBOOK_RELS_XML = """
            <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
            <Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
              <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet1.xml"/>
              <Relationship Id="rId2" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet2.xml"/>
              <Relationship Id="rId3" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles" Target="styles.xml"/>
            </Relationships>
        """.trimIndent()

        private val STYLES_XML = """
            <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
            <styleSheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">
              <fonts count="2">
                <font><sz val="11"/><name val="Calibri"/></font>
                <font><b/><sz val="11"/><color rgb="FF13273E"/><name val="Calibri"/></font>
              </fonts>
              <fills count="3">
                <fill><patternFill patternType="none"/></fill>
                <fill><patternFill patternType="gray125"/></fill>
                <fill><patternFill patternType="solid"><fgColor rgb="FFFFEBA8"/><bgColor indexed="64"/></patternFill></fill>
              </fills>
              <borders count="1">
                <border><left/><right/><top/><bottom/><diagonal/></border>
              </borders>
              <cellStyleXfs count="1">
                <xf numFmtId="0" fontId="0" fillId="0" borderId="0"/>
              </cellStyleXfs>
              <cellXfs count="2">
                <xf numFmtId="0" fontId="0" fillId="0" borderId="0" xfId="0"/>
                <xf numFmtId="0" fontId="1" fillId="2" borderId="0" xfId="0" applyFont="1" applyFill="1"/>
              </cellXfs>
            </styleSheet>
        """.trimIndent()
    }
}
