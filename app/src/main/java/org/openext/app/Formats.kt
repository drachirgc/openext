package org.openext.app

import java.util.Locale

data class Entry(val name: String, val extension: String, val number: String)
data class RowIssue(val line: Int, val code: String)
data class ImportReport(val entries: List<Entry>, val issues: List<RowIssue>, val duplicates: Int = 0) {
    val valid get() = issues.isEmpty()
}

object AgendaFormats {
    fun normalize(value: String) = value.trim().replace(Regex("[\\s()\\-]"), "")
    fun validExtension(value: String) = value.matches(Regex("[0-9]{1,8}"))
    fun validNumber(value: String) = value.matches(Regex("\\+?[0-9]{5,15}"))

    fun parse(text: String): ImportReport = if (text.trimStart('\uFEFF', ' ', '\r', '\n').startsWith("BEGIN:VCARD", true)) vcard(text) else csv(text)

    fun csv(text: String): ImportReport {
        val clean = text.removePrefix("\uFEFF")
        val rows = mutableListOf<Pair<Int, List<String>>>()
        val issues = mutableListOf<RowIssue>()
        val fields = mutableListOf<String>()
        val field = StringBuilder()
        var quoted = false
        var closed = false
        var line = 1
        var rowLine = 1
        var i = 0
        // The delimiter is chosen from the header, never from a quoted data field.
        val first = clean.lineSequence().firstOrNull().orEmpty()
        val delimiter = if (!first.contains(',') && first.contains(';')) ';' else ','
        fun finish() {
            fields += field.toString(); field.clear()
            if (fields.any { it.isNotBlank() }) rows += rowLine to fields.toList()
            fields.clear(); closed = false
        }
        while (i < clean.length) {
            val c = clean[i]
            when {
                quoted && c == '"' && i + 1 < clean.length && clean[i + 1] == '"' -> { field.append('"'); i++ }
                quoted && c == '"' -> { quoted = false; closed = true }
                quoted -> { field.append(c); if (c == '\n') line++ }
                c == '"' && field.isEmpty() && !closed -> quoted = true
                c == delimiter -> { fields += field.toString(); field.clear(); closed = false }
                c == '\n' || c == '\r' -> {
                    if (c == '\r' && i + 1 < clean.length && clean[i + 1] == '\n') i++
                    finish(); line++; rowLine = line
                }
                c == '"' || (closed && !c.isWhitespace()) -> { issues += RowIssue(line, "quote"); field.append(c) }
                !closed -> field.append(c)
            }
            i++
        }
        if (quoted) issues += RowIssue(rowLine, "quote")
        if (field.isNotEmpty() || fields.isNotEmpty()) finish()
        if (rows.isEmpty()) return ImportReport(emptyList(), listOf(RowIssue(1, "header")))
        fun key(s: String) = s.trim().lowercase(Locale.ROOT).replace("ó", "o").replace("é", "e")
        val header = rows.first().second.map(::key)
        val name = header.indexOfFirst { it in setOf("name", "nombre") }
        val ext = header.indexOfFirst { it in setOf("extension", "short_extension", "ext") }
        val num = header.indexOfFirst { it in setOf("phone", "telefono", "number", "long_number", "numero") }
        if (header.size != 3 || minOf(name, ext, num) < 0 || setOf(name, ext, num).size != 3)
            return ImportReport(emptyList(), listOf(RowIssue(rows.first().first, "header")))
        val entries = mutableListOf<Pair<Int, Entry>>()
        rows.drop(1).forEach { (at, row) ->
            if (row.size != 3) issues += RowIssue(at, "columns")
            else entries += at to Entry(row[name].trim(), normalize(row[ext]), normalize(row[num]))
        }
        return validate(entries, issues)
    }

    private fun validate(rows: List<Pair<Int, Entry>>, errors: MutableList<RowIssue>): ImportReport {
        val result = linkedMapOf<String, Entry>()
        var duplicates = 0
        rows.forEach { (at, row) ->
            val code = when {
                row.name.isBlank() -> "name"
                !validExtension(row.extension) -> "extension"
                !validNumber(row.number) -> "number"
                result[row.extension]?.number?.let { it != row.number } == true -> "conflict"
                else -> null
            }
            if (code != null) errors += RowIssue(at, code)
            else if (result.containsKey(row.extension)) duplicates++ else result[row.extension] = row
        }
        return ImportReport(result.values.sortedWith(compareBy({ it.extension.length }, { it.extension })), errors.distinct(), duplicates)
    }

    fun export(entries: List<Entry>): String {
        fun quote(s: String) = "\"" + s.replace("\"", "\"\"") + "\""
        return "name,extension,phone\r\n" + entries.joinToString("") {
            listOf(it.name, it.extension, it.number).joinToString(",", transform = ::quote) + "\r\n"
        }
    }

    fun vcard(text: String): ImportReport {
        val unfolded = text.removePrefix("\uFEFF").replace("\r\n", "\n").replace(Regex("\n[ \t]"), "")
        val errors = mutableListOf<RowIssue>()
        val rows = mutableListOf<Pair<Int, Entry>>()
        var inside = false
        var at = 1
        var name = ""
        var extension = ""
        val phones = mutableListOf<String>()
        fun unescape(s: String) = s.replace("\\n", " ", true).replace("\\,", ",").replace("\\;", ";").replace("\\\\", "\\")
        unfolded.lines().forEachIndexed { index, raw ->
            val line = raw.trimEnd('\r')
            when {
                line.equals("BEGIN:VCARD", true) -> {
                    if (inside) errors += RowIssue(index + 1, "vcard")
                    inside = true; at = index + 1; name = ""; extension = ""; phones.clear()
                }
                line.equals("END:VCARD", true) -> {
                    if (!inside) errors += RowIssue(index + 1, "vcard")
                    else {
                        if (extension.isBlank()) {
                            val match = Regex("^([0-9]{1,8})\\s*[·:-]\\s*(.+)$").find(name)
                            if (match != null) { extension = match.groupValues[1]; name = match.groupValues[2] }
                        }
                        if (phones.distinct().size != 1) errors += RowIssue(at, "vcard_phone")
                        rows += at to Entry(name, normalize(extension), phones.firstOrNull().orEmpty())
                    }
                    inside = false
                }
                inside -> {
                    val split = line.indexOf(':')
                    if (split > 0) {
                        val params = line.substring(0, split).uppercase(Locale.ROOT)
                        val key = params.substringBefore(';').substringAfterLast('.')
                        val value = line.substring(split + 1)
                        if (params.contains("ENCODING=")) errors += RowIssue(index + 1, "vcard_encoding")
                        when (key) {
                            "FN" -> name = unescape(value)
                            "N" -> if (name.isBlank()) name = unescape(value.split(';').filter { it.isNotBlank() }.joinToString(" "))
                            "X-OPENEXT-EXTENSION", "X-EXTENSION" -> extension = value
                            "TEL" -> phones += normalize(value.removePrefix("tel:"))
                        }
                    }
                }
            }
        }
        if (inside || rows.isEmpty()) errors += RowIssue(at, "vcard")
        return validate(rows, errors)
    }
}
