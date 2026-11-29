package cat.tecnocampus.bloodbag

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import cat.tecnocampus.bloodbag.data.FirebaseRepository
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.tasks.await
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import net.lingala.zip4j.io.inputstream.ZipInputStream
import net.lingala.zip4j.ZipFile
import java.io.IOException

/** Runs only against seeded local Auth/Firestore emulators, with the same repository as the admin panel. */
@RunWith(AndroidJUnit4::class)
class AdminExportIntegrationTest {
    @Test fun bothExportsWorkOnSparkWithPagingEncryptionReauthenticationAndStudentDenial() = runBlocking {
        check(BuildConfig.APPLICATION_ID.endsWith(".integration"))
        val repository = FirebaseRepository()
        val password = "Export-Local-2026!"
        val phrase = "Frase de prova àèíòú 2026!"
        repository.auth.signInWithEmailAndPassword("export-admin@edu.tecnocampus.cat", password).await()
        try {
            val summary = repository.exportData(false, "", "")
            val csv = summary.toString(Charsets.UTF_8)
            assertTrue(csv.contains("\"campus\",\"Campanya exportació de prova\",\"1\",\"1\",\"1\",\"1\",\"165\",\"5\""))
            assertFalse(csv.contains("alice@example.test"))
            val encrypted = repository.exportData(true, password, phrase)
            assertArrayEquals(byteArrayOf(0x50, 0x4b, 3, 4), encrypted.copyOfRange(0, 4))
            val files = linkedMapOf<String, String>()
            ZipInputStream(encrypted.inputStream(), phrase.toCharArray()).use { zip ->
                while (true) { val entry = zip.nextEntry ?: break; files[entry.fileName] = zip.readBytes().toString(Charsets.UTF_8) }
            }
            assertEquals(7, files.size)
            assertEquals(502, files.getValue("graus.csv").trim().lines().size)
            assertTrue(files.getValue("perfils.csv").contains("alice@example.test"))
            assertTrue(files.getValue("donacions.csv").contains("\"alice\",\"campus\",\"165\""))
            assertFalse(files.values.any { it.contains("PRIVATE-") })
            val directory = requireNotNull(InstrumentationRegistry.getInstrumentation().targetContext.getExternalFilesDir(null))
            val archiveFile = File(directory, "export-integration.zip").apply { writeBytes(encrypted) }
            ZipFile(archiveFile).use { zip ->
                assertTrue(zip.isEncrypted)
                assertTrue(zip.fileHeaders.all { it.isEncrypted })
            }
            try {
                ZipInputStream(encrypted.inputStream(), "wrong password".toCharArray()).use { zip -> zip.nextEntry; zip.readBytes() }
                fail("Incorrect ZIP passwords must fail")
            } catch (_: IOException) { }
            File(directory, "export-integration-summary.csv").writeBytes(summary)
            try { repository.exportData(true, "wrong-password", phrase); fail("Incorrect account password must fail") }
            catch (_: com.google.firebase.auth.FirebaseAuthException) { }
            repository.auth.signInWithEmailAndPassword("export-student@edu.tecnocampus.cat", password).await()
            try { repository.exportData(false, "", ""); fail("Student export must be rejected") }
            catch (error: IllegalStateException) { assertTrue(error.message.orEmpty().contains("administració")) }
        } finally { repository.auth.signOut() }
    }
}
