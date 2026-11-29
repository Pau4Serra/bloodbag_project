package cat.tecnocampus.bloodbag.domain

import java.io.ByteArrayOutputStream
import net.lingala.zip4j.io.outputstream.ZipOutputStream
import net.lingala.zip4j.model.ZipParameters
import net.lingala.zip4j.model.enums.AesKeyStrength
import net.lingala.zip4j.model.enums.EncryptionMethod

internal data class ExportRow(val path: String, val values: Map<String, Any?>) {
    val id get() = path.substringAfterLast('/')
    val parentId get() = path.split('/').let { it[it.size - 3] }
}

internal object ExportFiles {
    const val MAX_ROWS = 25_000
    const val MAX_BYTES = 8 * 1024 * 1024
    val columns = linkedMapOf(
        "perfils" to listOf("name", "email", "degreeId", "year", "yearKey", "createdAt"),
        "graus" to listOf("name", "enrolled"),
        "campanyes" to listOf("title", "location", "startAt", "endAt", "slots", "published"),
        "reserves_actuals" to listOf("campaignId", "slot", "status", "updatedAt"),
        "punts" to listOf("degreeId", "year", "yearKey", "points", "donationCount", "referralPoints", "updatedAt"),
        "donacions" to listOf("campaignId", "points", "createdAt"),
        "referits" to listOf("inviterUid", "points", "createdAt")
    )

    fun csv(rows: List<List<Any?>>): ByteArray {
        val text = StringBuilder("\uFEFF")
        for (row in rows) {
            text.append(row.joinToString(",") { value ->
                var cell = when (value) {
                    null -> ""
                    is List<*> -> value.joinToString(", ")
                    else -> value.toString()
                }
                if ((value is String || value is List<*>) && Regex("^(?:\\s*[=+\\-@]|[\\t\\r\\n])").containsMatchIn(cell)) cell = "'$cell"
                "\"${cell.replace("\"", "\"\"")}\""
            }).append("\r\n")
            require(text.length <= MAX_BYTES) { "L'exportació supera els 8 MiB del panell." }
        }
        return text.toString().toByteArray(Charsets.UTF_8).also { checkSize(it.size) }
    }

    fun summary(data: Map<String, List<ExportRow>>): ByteArray {
        val counts = data.getValue("campanyes").associate { it.id to LongArray(6) }
        data.getValue("reserves_actuals").forEach { row ->
            val col = when (row.values["status"]) { "reserved" -> 0; "attended" -> 1; "cancelled" -> 2; else -> -1 }
            if (col >= 0) counts[(row.values["campaignId"] as? String).orEmpty()]?.let { it[col]++ }
        }
        data.getValue("donacions").forEach { row ->
            counts[(row.values["campaignId"] as? String) ?: row.id]?.let { count ->
                count[3]++; count[4] += (row.values["points"] as? Number)?.toLong() ?: 0
            }
        }
        data.getValue("referits").forEach { row ->
            counts[row.parentId]?.let { it[5] += (row.values["points"] as? Number)?.toLong() ?: 0 }
        }
        return csv(listOf(listOf("campanya", "titol", "reserves_actives", "reserves_ateses", "reserves_cancel_lades",
            "donacions_validades", "punts_donacio", "punts_referits")) + data.getValue("campanyes").map {
            listOf(it.id, it.values["title"]) + counts.getValue(it.id).toList()
        })
    }

    fun archive(data: Map<String, List<ExportRow>>, passphrase: String): ByteArray {
        require(passphrase.trim().length >= 16 && passphrase.length <= 128) { "Tria una contrasenya del ZIP d'entre 16 i 128 caràcters." }
        val output = ByteArrayOutputStream()
        var totalBytes = 0
        val password = passphrase.toCharArray()
        try { ZipOutputStream(output, password).use { zip ->
            for ((table, fields) in columns) {
                val ids = when (table) { "donacions" -> listOf("uid"); "referits" -> listOf("convidatUid", "campaignId"); else -> listOf("id") }
                val rows = data.getValue(table).map { row ->
                    val leading = when (table) {
                        "donacions" -> listOf(row.parentId)
                        "referits" -> listOf(row.id, row.parentId)
                        else -> listOf(row.id)
                    }
                    leading + fields.map { row.values[it] }
                }
                val content = csv(listOf(ids + fields) + rows)
                try {
                    totalBytes += content.size
                    checkSize(totalBytes)
                    zip.putNextEntry(ZipParameters().apply {
                        fileNameInZip = "$table.csv"
                        isEncryptFiles = true
                        encryptionMethod = EncryptionMethod.AES
                        aesKeyStrength = AesKeyStrength.KEY_STRENGTH_256
                    })
                    zip.write(content)
                    zip.closeEntry()
                } finally { content.fill(0) }
            }
        } } finally { password.fill('\u0000') }
        return output.toByteArray().also { checkSize(it.size) }
    }

    fun checkSize(bytes: Int) { require(bytes <= MAX_BYTES) { "L'exportació supera els 8 MiB del panell." } }
}
