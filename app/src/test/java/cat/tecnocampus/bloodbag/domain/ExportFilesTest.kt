package cat.tecnocampus.bloodbag.domain

import org.junit.Assert.*
import org.junit.Test
import java.io.File
import java.io.IOException
import net.lingala.zip4j.io.inputstream.ZipInputStream
import net.lingala.zip4j.ZipFile
import net.lingala.zip4j.model.enums.AesKeyStrength
import net.lingala.zip4j.model.enums.EncryptionMethod

class ExportFilesTest {
    private val passphrase = "Frase de prova àèíòú 2026!"
    private fun row(path: String, vararg fields: Pair<String, Any?>) = ExportRow(path, mapOf(*fields))
    private fun sample() = ExportFiles.columns.keys.associateWith { emptyList<ExportRow>() }.toMutableMap().apply {
        this["perfils"] = listOf(row("profiles/alice", "name" to "Alícia", "email" to "alice@example.test", "password" to "NEVER-EXPORT"))
        this["campanyes"] = listOf(row("campaigns/campus", "title" to "Donació, campus"), row("campaigns/empty", "title" to "Buida"))
        this["reserves_actuals"] = listOf(row("reservations/alice", "campaignId" to "campus", "status" to "attended"),
            row("reservations/bob", "campaignId" to "campus", "status" to "reserved"),
            row("reservations/carol", "campaignId" to "campus", "status" to "cancelled"))
        this["donacions"] = listOf(row("profiles/alice/donations/campus", "campaignId" to "campus", "points" to 165, "claimId" to "SECRET-CODE"))
        this["referits"] = listOf(row("campaigns/campus/referrals/bob", "inviterUid" to "alice", "points" to 5, "code" to "SECRET-INVITE"))
    }

    @Test fun summaryCountsReservationsDonationsAndReferralsByCampaign() {
        val csv = ExportFiles.summary(sample()).toString(Charsets.UTF_8)
        assertTrue(csv.contains("\"campus\",\"Donació, campus\",\"1\",\"1\",\"1\",\"1\",\"165\",\"5\""))
        assertTrue(csv.contains("\"empty\",\"Buida\",\"0\",\"0\",\"0\",\"0\",\"0\",\"0\""))
        assertFalse(csv.contains("alice@example.test"))
    }

    @Test fun csvQuotesMultilineValuesAndNeutralizesSpreadsheetFormulas() {
        val csv = ExportFiles.csv(listOf(listOf("a\"b\nc", " =1+1", "@SUM(1)", listOf("=1+1"), -2))).toString(Charsets.UTF_8)
        assertTrue(csv.startsWith("\uFEFF\"a\"\"b\nc\""))
        assertTrue(csv.contains("\"' =1+1\""))
        assertTrue(csv.contains("\"'@SUM(1)\""))
        assertTrue(csv.contains("\"'=1+1\""))
        assertTrue(csv.contains("\"-2\""))
    }

    @Test fun zipKeepsAccountAndCampaignIdsButExcludesCredentialsAndCodes() {
        val files = read(ExportFiles.archive(sample(), passphrase), passphrase)
        assertEquals(ExportFiles.columns.keys.map { "$it.csv" }.toSet(), files.keys)
        assertTrue(files.getValue("donacions.csv").contains("\"alice\",\"campus\",\"165\""))
        assertTrue(files.getValue("referits.csv").contains("\"bob\",\"campus\",\"alice\",\"5\""))
        assertFalse(files.values.any { it.contains("SECRET-") || it.contains("NEVER-EXPORT") })
    }

    @Test fun standardZipEncryptsEveryCsvRejectsWrongPasswordsAndDetectsTampering() {
        val encrypted = ExportFiles.archive(sample(), passphrase)
        assertArrayEquals(byteArrayOf(0x50, 0x4b, 3, 4), encrypted.copyOfRange(0, 4))
        assertFalse(encrypted.contentEquals(ExportFiles.archive(sample(), passphrase)))
        val directory = File("build/exports-fixture").apply { mkdirs() }
        val fixture = File(directory, "encrypted.zip").apply { writeBytes(encrypted) }
        ZipFile(fixture).use { zip ->
            assertTrue(zip.isValidZipFile)
            assertTrue(zip.isEncrypted)
            assertEquals(7, zip.fileHeaders.size)
            zip.fileHeaders.forEach { header ->
                assertTrue(header.isEncrypted)
                assertEquals(EncryptionMethod.AES, header.encryptionMethod)
                assertEquals(AesKeyStrength.KEY_STRENGTH_256, requireNotNull(header.aesExtraDataRecord).aesKeyStrength)
            }
        }
        for (password in listOf<String?>(null, "incorrect password")) {
            try { read(encrypted, password); fail("Missing or wrong passwords must fail") } catch (_: IOException) { }
        }
        fun shortAt(offset: Int) = (encrypted[offset].toInt() and 255) + ((encrypted[offset + 1].toInt() and 255) shl 8)
        val ciphertextOffset = 30 + shortAt(26) + shortAt(28) + 18
        val modified = encrypted.copyOf().also { it[ciphertextOffset] = (it[ciphertextOffset].toInt() xor 1).toByte() }
        try { read(modified, passphrase); fail("Modified CSV contents must fail authentication") } catch (_: IOException) { }
    }

    @Test(expected = IllegalArgumentException::class) fun oversizedExportsFailBeforeDelivery() {
        ExportFiles.csv(listOf(listOf("a".repeat(ExportFiles.MAX_BYTES + 1))))
    }

    private fun read(file: ByteArray, password: String?): Map<String, String> {
        val files = linkedMapOf<String, String>()
        ZipInputStream(file.inputStream(), password?.toCharArray()).use { stream ->
            while (true) {
                val entry = stream.nextEntry ?: break
                files[entry.fileName] = stream.readBytes().toString(Charsets.UTF_8)
            }
        }
        return files
    }
}
