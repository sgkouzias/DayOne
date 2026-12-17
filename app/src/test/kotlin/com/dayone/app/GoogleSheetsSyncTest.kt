package com.dayone.app

import com.dayone.app.domain.model.DayRecord
import com.dayone.app.domain.model.FeedingSlot
import com.dayone.app.domain.model.FeedingType
import com.dayone.app.domain.sheets.GoogleSheetsCodec
import com.dayone.app.domain.sheets.GoogleSheetsSchema
import com.dayone.app.domain.sheets.ImportStrategy
import com.dayone.app.domain.sheets.SheetsFileFormat
import com.dayone.app.domain.sheets.SheetsParseResult
import com.dayone.app.domain.usecase.ResolveWeightCarryForwardUseCase
import com.dayone.app.domain.usecase.SyncGoogleSheetsUseCase
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.nio.charset.StandardCharsets
import java.time.LocalDate
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

class GoogleSheetsSyncTest {

    private val codec = GoogleSheetsCodec(ResolveWeightCarryForwardUseCase())

    @Test
    fun `xlsx round-trip preserves 2 tables slots ml diapers actual vs carried-forward weight`() = runTest {
        val d1 = LocalDate.of(2026, 12, 10)
        val d2 = LocalDate.of(2026, 12, 11)
        val d3 = LocalDate.of(2026, 12, 12)

        val original = listOf(
            DayRecord(
                date = d1,
                hasBreastMilk = true,
                urineCount = 5,
                stoolCount = 2,
                weightGrams = 3250f,
                isActualWeightMeasurement = true,
                feedingSlots = listOf(
                    FeedingSlot(1L, d1, timeMinutesOfDay = 137, feedingType = FeedingType.BREAST, note = "αριστερό"),
                    FeedingSlot(2L, d1, timeMinutesOfDay = 345, feedingType = FeedingType.MIXED, amountMl = 35, note = "ήρεμο τάισμα"),
                    FeedingSlot(3L, d1, timeMinutesOfDay = 600, feedingType = FeedingType.SUPPLEMENT, amountMl = 45, note = ""),
                ),
            ),
            // d2 has no actual weighing -> exported with carried-forward 3250 and Πραγματική_Ζύγιση = Όχι
            DayRecord(
                date = d2,
                hasBreastMilk = false,
                urineCount = 6,
                stoolCount = 1,
                weightGrams = null,
                isActualWeightMeasurement = false,
                feedingSlots = listOf(
                    FeedingSlot(4L, d2, timeMinutesOfDay = 480, feedingType = FeedingType.SUPPLEMENT, amountMl = 60),
                ),
            ),
            DayRecord(
                date = d3,
                hasBreastMilk = true,
                urineCount = 7,
                stoolCount = 3,
                weightGrams = 3340f,
                isActualWeightMeasurement = true,
                feedingSlots = emptyList(),
            ),
        )

        val sourceRepo = FakeDayOneRepository()
        sourceRepo.importDayRecords(original, ImportStrategy.REPLACE_ALL)
        val sourceSync = SyncGoogleSheetsUseCase(sourceRepo, codec)

        val xlsxBytes = sourceSync.exportXlsx()
        val zipEntries = readZipTextEntries(xlsxBytes)
        val workbookXml = zipEntries["xl/workbook.xml"] ?: ""
        assertTrue(workbookXml.contains(GoogleSheetsSchema.SHEET_DAILY_SUMMARY))
        assertTrue(workbookXml.contains(GoogleSheetsSchema.SHEET_FEEDING_SLOTS))

        val sheet1Xml = zipEntries["xl/worksheets/sheet1.xml"] ?: ""
        assertTrue(sheet1Xml.contains("2026-12-11"))
        // d2 exported with carried-forward weight 3250 and Όχι
        assertTrue(sheet1Xml.contains("3250"))
        assertTrue(sheet1Xml.contains("Όχι"))

        val targetRepo = FakeDayOneRepository()
        val targetSync = SyncGoogleSheetsUseCase(targetRepo, codec)
        val parsedResult = targetSync.parseImport(xlsxBytes)
        assertTrue(parsedResult is SheetsParseResult.Success)
        val parsed = (parsedResult as SheetsParseResult.Success).data
        assertEquals(SheetsFileFormat.XLSX, parsed.format)
        assertEquals(3, parsed.records.size)
        assertEquals(4, parsed.totalSlotsCount)
        assertEquals(2, parsed.actualWeightsCount)

        targetSync.applyImport(parsed.records, ImportStrategy.REPLACE_ALL)
        val restored = targetRepo.getAllDayRecords()
        assertEquals(3, restored.size)

        val r1 = restored[0]
        assertEquals(d1, r1.date)
        assertTrue(r1.hasBreastMilk)
        assertEquals(80, r1.supplementMl)
        assertEquals(5, r1.urineCount)
        assertEquals(2, r1.stoolCount)
        assertEquals(3250f, r1.weightGrams)
        assertTrue(r1.isActualWeightMeasurement)
        assertEquals(3, r1.feedingSlots.size)
        assertEquals(137, r1.feedingSlots[0].timeMinutesOfDay)
        assertEquals(FeedingType.BREAST, r1.feedingSlots[0].feedingType)
        assertEquals("αριστερό", r1.feedingSlots[0].note)
        assertEquals(FeedingType.MIXED, r1.feedingSlots[1].feedingType)
        assertEquals(35, r1.feedingSlots[1].amountMl)
        assertEquals("ήρεμο τάισμα", r1.feedingSlots[1].note)

        // d2 carried-forward weight was NOT falsely saved as actual measurement
        val r2 = restored[1]
        assertEquals(d2, r2.date)
        assertFalse(r2.hasBreastMilk)
        assertEquals(60, r2.supplementMl)
        assertNull(r2.weightGrams)
        assertFalse(r2.isActualWeightMeasurement)

        val r3 = restored[2]
        assertEquals(3340f, r3.weightGrams)
        assertTrue(r3.isActualWeightMeasurement)
        assertEquals(0, r3.feedingSlots.size)
    }

    @Test
    fun `csv round-trip handles commas and quotes in notes accurately`() {
        val d1 = LocalDate.of(2026, 12, 14)
        val records = listOf(
            DayRecord(
                date = d1,
                hasBreastMilk = true,
                urineCount = 4,
                stoolCount = 2,
                weightGrams = 3410f,
                isActualWeightMeasurement = true,
                feedingSlots = listOf(
                    FeedingSlot(
                        id = 1L,
                        dayDate = d1,
                        timeMinutesOfDay = 75,
                        feedingType = FeedingType.MIXED,
                        amountMl = 30,
                        note = "μετά το μπάνιο, \"ήρεμο\" τάισμα",
                    ),
                ),
            ),
        )

        val csvBytes = codec.exportToCsv(records)
        val parsed = codec.parse(csvBytes)
        assertTrue(parsed is SheetsParseResult.Success)
        val data = (parsed as SheetsParseResult.Success).data
        assertEquals(SheetsFileFormat.CSV, data.format)
        assertEquals(1, data.records.size)
        val slot = data.records.single().feedingSlots.single()
        assertEquals(75, slot.timeMinutesOfDay)
        assertEquals(FeedingType.MIXED, slot.feedingType)
        assertEquals(30, slot.amountMl)
        assertEquals("μετά το μπάνιο, \"ήρεμο\" τάισμα", slot.note)
    }

    @Test
    fun `parses Google Sheets style xlsx with sharedStrings serial date serial time and stale ml sum`() {
        // 2026-12-14 is Excel/Sheets serial 46370; 02:17 is 137/1440 = 0.09513888888888888
        val sharedStringsXml = """
            <?xml version="1.0" encoding="UTF-8"?>
            <sst xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" count="15" uniqueCount="15">
              <si><t>Ημερομηνία</t></si>
              <si><t>Μητρικός_Θηλασμός</t></si>
              <si><t>Πλήθος_Θηλασμών</t></si>
              <si><t>Σύνολο_Συμπληρώματος_ml</t></si>
              <si><t>Ούρηση</t></si>
              <si><t>Κένωση</t></si>
              <si><t>Βάρος_g</t></si>
              <si><t>Πραγματική_Ζύγιση</t></si>
              <si><t>Αύξων_Αριθμός</t></si>
              <si><t>Ώρα_Έναρξης</t></si>
              <si><t>Συμπλήρωμα_ml</t></si>
              <si><t>Σημείωση</t></si>
              <si><t>Ναι</t></si>
              <si><t>Μικτό | δοκιμή</t></si>
              <si><t>Όχι</t></si>
            </sst>
        """.trimIndent()

        val sheet1Xml = """
            <?xml version="1.0" encoding="UTF-8"?>
            <worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">
              <sheetData>
                <row r="1">
                  <c r="A1" t="s"><v>0</v></c>
                  <c r="B1" t="s"><v>1</v></c>
                  <c r="C1" t="s"><v>2</v></c>
                  <c r="D1" t="s"><v>3</v></c>
                  <c r="E1" t="s"><v>4</v></c>
                  <c r="F1" t="s"><v>5</v></c>
                  <c r="G1" t="s"><v>6</v></c>
                  <c r="H1" t="s"><v>7</v></c>
                </row>
                <row r="2">
                  <c r="A2"><v>46370</v></c>
                  <c r="B2" t="s"><v>12</v></c>
                  <c r="C2"><v>1</v></c>
                  <c r="D2"><v>999</v></c>
                  <c r="E2"><v>5</v></c>
                  <c r="F2"><v>2</v></c>
                  <c r="G2"><v>3500</v></c>
                  <c r="H2" t="s"><v>12</v></c>
                </row>
              </sheetData>
            </worksheet>
        """.trimIndent()

        val sheet2Xml = """
            <?xml version="1.0" encoding="UTF-8"?>
            <worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">
              <sheetData>
                <row r="1">
                  <c r="A1" t="s"><v>0</v></c>
                  <c r="B1" t="s"><v>8</v></c>
                  <c r="C1" t="s"><v>9</v></c>
                  <c r="D1" t="s"><v>10</v></c>
                  <c r="E1" t="s"><v>11</v></c>
                </row>
                <row r="2">
                  <c r="A2"><v>46370</v></c>
                  <c r="B2"><v>1</v></c>
                  <c r="C2"><v>0.09513888888888888</v></c>
                  <c r="D2"><v>45</v></c>
                  <c r="E2" t="s"><v>13</v></c>
                </row>
              </sheetData>
            </worksheet>
        """.trimIndent()

        val xlsx = buildCustomXlsx(sharedStringsXml, sheet1Xml, sheet2Xml)
        val result = codec.parse(xlsx)
        assertTrue(result is SheetsParseResult.Success)
        val record = (result as SheetsParseResult.Success).data.records.single()
        assertEquals(LocalDate.of(2026, 12, 14), record.date)
        // Recalculated from Table 2 slots (45 ml), NOT stale 999
        assertEquals(45, record.supplementMl)
        assertEquals(137, record.feedingSlots.single().timeMinutesOfDay)
        assertEquals(FeedingType.MIXED, record.feedingSlots.single().feedingType)
        assertEquals("δοκιμή", record.feedingSlots.single().note)
        assertEquals(3500f, record.weightGrams)
        assertTrue(record.isActualWeightMeasurement)
    }

    @Test
    fun `merge upsert vs replace all strategies update repository correctly`() = runTest {
        val d1 = LocalDate.of(2026, 12, 1)
        val d2 = LocalDate.of(2026, 12, 2)
        val d3 = LocalDate.of(2026, 12, 3)

        val repo = FakeDayOneRepository()
        repo.importDayRecords(
            listOf(
                DayRecord(d1, urineCount = 3),
                DayRecord(d2, urineCount = 4, feedingSlots = listOf(FeedingSlot(1L, d2, 60, FeedingType.BREAST))),
            ),
            ImportStrategy.REPLACE_ALL,
        )

        val incoming = listOf(
            DayRecord(d2, urineCount = 8, feedingSlots = listOf(FeedingSlot(0L, d2, 120, FeedingType.SUPPLEMENT, amountMl = 50))),
            DayRecord(d3, urineCount = 6),
        )

        repo.importDayRecords(incoming, ImportStrategy.MERGE_UPSERT)
        val merged = repo.getAllDayRecords()
        assertEquals(listOf(d1, d2, d3), merged.map { it.date })
        assertEquals(3, merged[0].urineCount)
        assertEquals(8, merged[1].urineCount)
        assertEquals(50, merged[1].supplementMl)
        assertEquals(6, merged[2].urineCount)

        repo.importDayRecords(incoming, ImportStrategy.REPLACE_ALL)
        val replaced = repo.getAllDayRecords()
        assertEquals(listOf(d2, d3), replaced.map { it.date })
    }

    @Test
    fun `supports exporting and importing more than 10 feeding slots on the same day`() = runTest {
        val day = LocalDate.of(2026, 12, 15)
        val slots = (0 until 12).map { idx ->
            FeedingSlot(
                id = idx + 1L,
                dayDate = day,
                timeMinutesOfDay = 30 + idx * 90,
                feedingType = if (idx % 3 == 0) FeedingType.BREAST else FeedingType.MIXED,
                amountMl = if (idx % 3 == 0) null else (idx * 10),
                note = "τάισμα #${idx + 1}",
                orderIndex = idx,
            )
        }
        val expectedMl = slots.sumOf { (it.amountMl ?: 0).coerceAtLeast(0) }
        val records = listOf(
            DayRecord(
                date = day,
                hasBreastMilk = true,
                urineCount = 6,
                stoolCount = 3,
                weightGrams = 3420f,
                isActualWeightMeasurement = true,
                feedingSlots = slots,
            ),
        )

        // XLSX round-trip
        val xlsxBytes = codec.exportToXlsx(records)
        val xlsxParsed = codec.parse(xlsxBytes)
        assertTrue(xlsxParsed is SheetsParseResult.Success)
        val xlsxData = (xlsxParsed as SheetsParseResult.Success).data
        assertEquals(12, xlsxData.totalSlotsCount)
        val xlsxRecord = xlsxData.records.single()
        assertEquals(12, xlsxRecord.feedingSlots.size)
        assertEquals(slots.map { it.timeMinutesOfDay }, xlsxRecord.feedingSlots.map { it.timeMinutesOfDay })
        assertEquals(expectedMl, xlsxRecord.supplementMl)

        // CSV round-trip
        val csvBytes = codec.exportToCsv(records)
        val csvParsed = codec.parse(csvBytes)
        assertTrue(csvParsed is SheetsParseResult.Success)
        val csvData = (csvParsed as SheetsParseResult.Success).data
        assertEquals(12, csvData.totalSlotsCount)
        val csvRecord = csvData.records.single()
        assertEquals(12, csvRecord.feedingSlots.size)
        assertEquals(slots.map { it.timeMinutesOfDay }, csvRecord.feedingSlots.map { it.timeMinutesOfDay })
        assertEquals(expectedMl, csvRecord.supplementMl)
    }

    @Test
    fun `rejects invalid headers invalid sequence number invalid times and missing actual weight`() {
        // 1. Wrong headers
        val badHeaderCsv = "Λάθος,Στήλη\n2026-12-14,Ναι\n".toByteArray(StandardCharsets.UTF_8)
        assertTrue(codec.parse(badHeaderCsv) is SheetsParseResult.Error)

        // 2. Invalid sequence number (< 1)
        val invalidSeqCsv = """
            [${GoogleSheetsSchema.SHEET_DAILY_SUMMARY}]
            ${GoogleSheetsSchema.DAILY_SUMMARY_HEADERS.joinToString(",")}
            2026-12-14,Ναι,1,0,5,2,3400,Ναι

            [${GoogleSheetsSchema.SHEET_FEEDING_SLOTS}]
            ${GoogleSheetsSchema.FEEDING_SLOTS_HEADERS.joinToString(",")}
            2026-12-14,0,08:00,0,Μητρικός
        """.trimIndent().toByteArray(StandardCharsets.UTF_8)
        assertTrue(codec.parse(invalidSeqCsv) is SheetsParseResult.Error)

        // 3. Invalid time
        val badTimeCsv = """
            [${GoogleSheetsSchema.SHEET_DAILY_SUMMARY}]
            ${GoogleSheetsSchema.DAILY_SUMMARY_HEADERS.joinToString(",")}
            2026-12-14,Ναι,1,0,5,2,,

            [${GoogleSheetsSchema.SHEET_FEEDING_SLOTS}]
            ${GoogleSheetsSchema.FEEDING_SLOTS_HEADERS.joinToString(",")}
            2026-12-14,1,25:99,0,Μητρικός
        """.trimIndent().toByteArray(StandardCharsets.UTF_8)
        assertTrue(codec.parse(badTimeCsv) is SheetsParseResult.Error)

        // 4. Actual weight = Ναι without weight value
        val missingWeightCsv = """
            [${GoogleSheetsSchema.SHEET_DAILY_SUMMARY}]
            ${GoogleSheetsSchema.DAILY_SUMMARY_HEADERS.joinToString(",")}
            2026-12-14,Ναι,0,0,5,2,,Ναι

            [${GoogleSheetsSchema.SHEET_FEEDING_SLOTS}]
            ${GoogleSheetsSchema.FEEDING_SLOTS_HEADERS.joinToString(",")}
        """.trimIndent().toByteArray(StandardCharsets.UTF_8)
        assertTrue(codec.parse(missingWeightCsv) is SheetsParseResult.Error)

        // 5. Empty bytes
        assertTrue(codec.parse(ByteArray(0)) is SheetsParseResult.Error)
    }

    private fun readZipTextEntries(bytes: ByteArray): Map<String, String> {
        val map = linkedMapOf<String, String>()
        ZipInputStream(ByteArrayInputStream(bytes)).use { zis ->
            var entry = zis.nextEntry
            while (entry != null) {
                if (!entry.isDirectory) {
                    map[entry.name] = zis.readBytes().toString(StandardCharsets.UTF_8)
                }
                zis.closeEntry()
                entry = zis.nextEntry
            }
        }
        return map
    }

    private fun buildCustomXlsx(
        sharedStringsXml: String,
        sheet1Xml: String,
        sheet2Xml: String,
    ): ByteArray {
        val out = ByteArrayOutputStream()
        ZipOutputStream(out, StandardCharsets.UTF_8).use { zip ->
            fun add(name: String, content: String) {
                zip.putNextEntry(ZipEntry(name))
                zip.write(content.toByteArray(StandardCharsets.UTF_8))
                zip.closeEntry()
            }
            add(
                "xl/workbook.xml",
                """
                <?xml version="1.0" encoding="UTF-8"?>
                <workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships">
                  <sheets>
                    <sheet name="${GoogleSheetsSchema.SHEET_DAILY_SUMMARY}" sheetId="1" r:id="rId1"/>
                    <sheet name="${GoogleSheetsSchema.SHEET_FEEDING_SLOTS}" sheetId="2" r:id="rId2"/>
                  </sheets>
                </workbook>
                """.trimIndent(),
            )
            add(
                "xl/_rels/workbook.xml.rels",
                """
                <?xml version="1.0" encoding="UTF-8"?>
                <Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
                  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet1.xml"/>
                  <Relationship Id="rId2" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet2.xml"/>
                </Relationships>
                """.trimIndent(),
            )
            add("xl/sharedStrings.xml", sharedStringsXml)
            add("xl/worksheets/sheet1.xml", sheet1Xml)
            add("xl/worksheets/sheet2.xml", sheet2Xml)
        }
        return out.toByteArray()
    }
}
