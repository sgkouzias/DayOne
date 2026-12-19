package com.dayone.app.domain.backup

import com.dayone.app.domain.model.BabyGender
import java.time.LocalDate

/** Result of decoding `profile_settings.json` from a `.zip` backup archive. */
sealed interface BackupMetadataDecodeResult {
    data class Success(val payload: BackupMetadataPayload) : BackupMetadataDecodeResult
    data class Error(val message: String) : BackupMetadataDecodeResult
}

/**
 * Pure Kotlin RFC 8259 JSON encoder and recursive-descent parser for [BackupMetadataPayload]
 * so JVM unit tests run without Android `org.json` stubs.
 */
object BackupJsonCodec {

    fun encode(payload: BackupMetadataPayload): String {
        val sb = StringBuilder(256)
        sb.append('{')
        sb.append("\"backupSchemaVersion\":").append(payload.backupSchemaVersion).append(',')
        sb.append("\"exportedAtEpochMs\":").append(payload.exportedAtEpochMs).append(',')
        sb.append("\"profile\":")
        val profile = payload.profile
        if (profile == null) {
            sb.append("null")
        } else {
            sb.append('{')
            sb.append("\"name\":").append(quoteString(profile.name)).append(',')
            sb.append("\"gender\":")
            if (profile.gender == null) {
                sb.append("null")
            } else {
                sb.append(quoteString(profile.gender.name))
            }
            sb.append(',')
            sb.append("\"birthDate\":")
            if (profile.birthDate == null) {
                sb.append("null")
            } else {
                sb.append(quoteString(profile.birthDate.toString()))
            }
            sb.append(',')
            sb.append("\"isOnboardingCompleted\":").append(profile.isOnboardingCompleted).append(',')
            sb.append("\"recordAlertsEnabled\":").append(profile.recordAlertsEnabled).append(',')
            sb.append("\"hasPhoto\":").append(profile.hasPhoto)
            sb.append('}')
        }
        sb.append(',')
        sb.append("\"settings\":{")
        sb.append("\"reminderEnabled\":").append(payload.settings.reminderEnabled).append(',')
        sb.append("\"reminderIntervalDays\":")
            .append(BackupReminderPolicy.normalizeIntervalDays(payload.settings.reminderIntervalDays))
            .append(',')
        sb.append("\"autoBackupEnabled\":").append(payload.settings.autoBackupEnabled).append(',')
        sb.append("\"autoBackupIntervalDays\":")
            .append(BackupReminderPolicy.normalizeIntervalDays(payload.settings.autoBackupIntervalDays))
        sb.append('}')
        sb.append('}')
        return sb.toString()
    }

    fun decode(json: String): BackupMetadataDecodeResult {
        if (json.isBlank()) {
            return BackupMetadataDecodeResult.Error("Το αρχείο profile_settings.json είναι κενό.")
        }
        val root = try {
            MiniJsonParser(json).parseRootObject()
        } catch (e: IllegalArgumentException) {
            return BackupMetadataDecodeResult.Error(
                "Μη έγκυρο αρχείο profile_settings.json (${e.message ?: "σφάλμα σύνταξης"}).",
            )
        }

        val versionRaw = root["backupSchemaVersion"]
        val schemaVersion = (versionRaw as? Number)?.toLong()?.toInt()
            ?: return BackupMetadataDecodeResult.Error(
                "Λείπει ή δεν είναι έγκυρο το backupSchemaVersion στο profile_settings.json.",
            )
        if (schemaVersion != BACKUP_SCHEMA_VERSION) {
            return BackupMetadataDecodeResult.Error(
                "Μη υποστηριζόμενη έκδοση backup ($schemaVersion). Υποστηρίζεται η έκδοση $BACKUP_SCHEMA_VERSION.",
            )
        }

        val exportedAtEpochMs = (root["exportedAtEpochMs"] as? Number)?.toLong() ?: 0L

        val profileObj = when (val raw = root["profile"]) {
            null -> null
            is Map<*, *> -> raw
            else -> return BackupMetadataDecodeResult.Error(
                "Μη έγκυρο πεδίο profile στο profile_settings.json.",
            )
        }

        val profile = profileObj?.let { map ->
            val name = (map["name"] as? String).orEmpty()
            val gender = (map["gender"] as? String)?.let { rawGender ->
                runCatching { BabyGender.valueOf(rawGender) }.getOrNull()
            }
            val birthDate = (map["birthDate"] as? String)?.takeIf { it.isNotBlank() }?.let { rawDate ->
                runCatching { LocalDate.parse(rawDate) }.getOrNull()
            }
            val isOnboardingCompleted = (map["isOnboardingCompleted"] as? Boolean) ?: true
            val recordAlertsEnabled = (map["recordAlertsEnabled"] as? Boolean) ?: true
            val hasPhoto = (map["hasPhoto"] as? Boolean) ?: false
            BackupProfileSnapshot(
                name = name,
                gender = gender,
                birthDate = birthDate,
                isOnboardingCompleted = isOnboardingCompleted,
                recordAlertsEnabled = recordAlertsEnabled,
                hasPhoto = hasPhoto,
            )
        }

        val settingsObj = root["settings"] as? Map<*, *>
        val settings = if (settingsObj == null) {
            BackupAppSettingsSnapshot()
        } else {
            val reminderEnabled = (settingsObj["reminderEnabled"] as? Boolean) ?: false
            val reminderIntervalDays = BackupReminderPolicy.normalizeIntervalDays(
                (settingsObj["reminderIntervalDays"] as? Number)?.toInt() ?: 7,
            )
            val autoBackupEnabled = (settingsObj["autoBackupEnabled"] as? Boolean) ?: false
            val autoBackupIntervalDays = BackupReminderPolicy.normalizeIntervalDays(
                (settingsObj["autoBackupIntervalDays"] as? Number)?.toInt() ?: 7,
            )
            BackupAppSettingsSnapshot(
                reminderEnabled = reminderEnabled,
                reminderIntervalDays = reminderIntervalDays,
                autoBackupEnabled = autoBackupEnabled,
                autoBackupIntervalDays = autoBackupIntervalDays,
            )
        }

        return BackupMetadataDecodeResult.Success(
            BackupMetadataPayload(
                backupSchemaVersion = schemaVersion,
                exportedAtEpochMs = exportedAtEpochMs,
                profile = profile,
                settings = settings,
            ),
        )
    }

    private fun quoteString(value: String): String {
        val sb = StringBuilder(value.length + 2)
        sb.append('"')
        for (ch in value) {
            when (ch) {
                '"' -> sb.append("\\\"")
                '\\' -> sb.append("\\\\")
                '\b' -> sb.append("\\b")
                '\u000C' -> sb.append("\\f")
                '\n' -> sb.append("\\n")
                '\r' -> sb.append("\\r")
                '\t' -> sb.append("\\t")
                else -> if (ch.code < 0x20) {
                    sb.append("\\u")
                    sb.append(ch.code.toString(16).padStart(4, '0'))
                } else {
                    sb.append(ch)
                }
            }
        }
        sb.append('"')
        return sb.toString()
    }

    private class MiniJsonParser(private val input: String) {
        private var pos = 0

        fun parseRootObject(): Map<String, Any?> {
            skipWhitespace()
            val value = parseObject()
            skipWhitespace()
            if (pos != input.length) {
                throw IllegalArgumentException("μη αναμενόμενοι χαρακτήρες στο τέλος")
            }
            return value
        }

        private fun parseValue(): Any? {
            skipWhitespace()
            if (pos >= input.length) throw IllegalArgumentException("απρόσμενο τέλος JSON")
            return when (input[pos]) {
                '{' -> parseObject()
                '[' -> parseArray()
                '"' -> parseString()
                't' -> parseLiteral("true", true)
                'f' -> parseLiteral("false", false)
                'n' -> parseLiteral("null", null)
                '-', in '0'..'9' -> parseNumber()
                else -> throw IllegalArgumentException("μη αναμενόμενος χαρακτήρας '${input[pos]}'")
            }
        }

        private fun parseObject(): Map<String, Any?> {
            expect('{')
            val map = linkedMapOf<String, Any?>()
            skipWhitespace()
            if (peek() == '}') {
                pos++
                return map
            }
            while (true) {
                skipWhitespace()
                val key = parseString()
                skipWhitespace()
                expect(':')
                val value = parseValue()
                map[key] = value
                skipWhitespace()
                when (peek()) {
                    ',' -> pos++
                    '}' -> {
                        pos++
                        return map
                    }
                    else -> throw IllegalArgumentException("αναμενόταν ',' ή '}'")
                }
            }
        }

        private fun parseArray(): List<Any?> {
            expect('[')
            val list = mutableListOf<Any?>()
            skipWhitespace()
            if (peek() == ']') {
                pos++
                return list
            }
            while (true) {
                list.add(parseValue())
                skipWhitespace()
                when (peek()) {
                    ',' -> pos++
                    ']' -> {
                        pos++
                        return list
                    }
                    else -> throw IllegalArgumentException("αναμενόταν ',' ή ']'")
                }
            }
        }

        private fun parseString(): String {
            expect('"')
            val sb = StringBuilder()
            while (pos < input.length) {
                val ch = input[pos++]
                when (ch) {
                    '"' -> return sb.toString()
                    '\\' -> {
                        if (pos >= input.length) throw IllegalArgumentException("ημιτελές escape sequence")
                        when (val esc = input[pos++]) {
                            '"' -> sb.append('"')
                            '\\' -> sb.append('\\')
                            '/' -> sb.append('/')
                            'b' -> sb.append('\b')
                            'f' -> sb.append('\u000C')
                            'n' -> sb.append('\n')
                            'r' -> sb.append('\r')
                            't' -> sb.append('\t')
                            'u' -> {
                                if (pos + 4 > input.length) {
                                    throw IllegalArgumentException("μη έγκυρο \\u escape")
                                }
                                val hex = input.substring(pos, pos + 4)
                                val code = hex.toIntOrNull(16)
                                    ?: throw IllegalArgumentException("μη έγκυρο \\u$hex")
                                sb.append(code.toChar())
                                pos += 4
                            }
                            else -> throw IllegalArgumentException("άγνωστο escape '\\$esc'")
                        }
                    }
                    else -> sb.append(ch)
                }
            }
            throw IllegalArgumentException("μη κλειστό string")
        }

        private fun parseNumber(): Number {
            val start = pos
            if (peek() == '-') pos++
            if (pos >= input.length || !input[pos].isDigit()) {
                throw IllegalArgumentException("μη έγκυρος αριθμός")
            }
            if (input[pos] == '0') {
                pos++
            } else {
                while (pos < input.length && input[pos].isDigit()) pos++
            }
            var isFloating = false
            if (peek() == '.') {
                isFloating = true
                pos++
                if (pos >= input.length || !input[pos].isDigit()) {
                    throw IllegalArgumentException("μη έγκυρος δεκαδικός αριθμός")
                }
                while (pos < input.length && input[pos].isDigit()) pos++
            }
            if (peek() == 'e' || peek() == 'E') {
                isFloating = true
                pos++
                if (peek() == '+' || peek() == '-') pos++
                if (pos >= input.length || !input[pos].isDigit()) {
                    throw IllegalArgumentException("μη έγκυρος εκθέτης")
                }
                while (pos < input.length && input[pos].isDigit()) pos++
            }
            val token = input.substring(start, pos)
            return if (isFloating) {
                token.toDoubleOrNull() ?: throw IllegalArgumentException("μη έγκυρος αριθμός $token")
            } else {
                token.toLongOrNull() ?: token.toDoubleOrNull()
                    ?: throw IllegalArgumentException("μη έγκυρος αριθμός $token")
            }
        }

        private fun parseLiteral(literal: String, value: Any?): Any? {
            if (!input.startsWith(literal, pos)) {
                throw IllegalArgumentException("αναμενόταν $literal")
            }
            pos += literal.length
            return value
        }

        private fun skipWhitespace() {
            while (pos < input.length && input[pos].isJsonWhitespace()) {
                pos++
            }
        }

        private fun Char.isJsonWhitespace(): Boolean =
            this == ' ' || this == '\t' || this == '\n' || this == '\r'

        private fun peek(): Char? = if (pos < input.length) input[pos] else null

        private fun expect(expected: Char) {
            if (pos >= input.length || input[pos] != expected) {
                throw IllegalArgumentException("αναμενόταν '$expected'")
            }
            pos++
        }
    }
}
