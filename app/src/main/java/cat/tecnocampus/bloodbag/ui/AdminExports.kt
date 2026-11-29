package cat.tecnocampus.bloodbag.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import cat.tecnocampus.bloodbag.data.firebaseMessage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.ZoneId

@Composable
internal fun AdminExports(onExport: suspend (Boolean, String, String) -> ByteArray, onBusy: (Boolean) -> Unit) {
    val resolver = LocalContext.current.contentResolver
    val scope = rememberCoroutineScope()
    var file by remember { mutableStateOf<ByteArray?>(null) }
    var completeDialog by remember { mutableStateOf(false) }
    var working by remember { mutableStateOf(false) }
    var notice by remember { mutableStateOf<String?>(null) }

    fun working(value: Boolean) {
        working = value
        onBusy(value)
    }
    val writeFile: (android.net.Uri?) -> Unit = { uri ->
        val contents = file
        file = null
        if (uri == null || contents == null) {
            contents?.fill(0)
            working(false)
        } else scope.launch {
            try {
                withContext(Dispatchers.IO) { requireNotNull(resolver.openOutputStream(uri, "wt")).use { it.write(contents) } }
                notice = "Exportació desada."
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
                notice = "No s'ha pogut desar el fitxer. Tria una ubicació a la qual tinguis accés."
            } finally {
                contents.fill(0)
                working(false)
            }
        }
    }
    val saveSummary = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv"), writeFile)
    val saveComplete = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip"), writeFile)
    fun prepare(complete: Boolean, password: String = "", passphrase: String = "") {
        if (working) return
        working(true)
        notice = null
        scope.launch {
            try {
                file = onExport(complete, password, passphrase)
                val date = LocalDate.now(ZoneId.of("Europe/Madrid"))
                if (complete) saveComplete.launch("bloodbag-$date.zip")
                else saveSummary.launch("bloodbag-campanyes-$date.csv")
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                file?.fill(0)
                file = null
                notice = firebaseMessage(error)
                working(false)
            }
        }
    }

    Panel {
        SectionTitle("Resum per campanya")
        Text("CSV amb totals de reserves actuals, donacions validades i punts.")
        ActionButton("Descarrega el resum CSV", { prepare(false) }, enabled = !working)
    }
    Panel {
        SectionTitle("Exportació completa")
        Text("ZIP protegit amb contrasenya amb tots els CSV de l'app.")
        ActionButton("Descarrega el ZIP xifrat", { completeDialog = true }, enabled = !working)
    }
    notice?.let { Text(it, color = CampusAccent) }
    if (completeDialog) {
        ExportCredentialsDialog(onClose = { completeDialog = false }) { password, passphrase ->
            completeDialog = false
            prepare(true, password, passphrase)
        }
    }
}

@Composable
private fun ExportCredentialsDialog(onClose: () -> Unit, onExport: (String, String) -> Unit) {
    var password by remember { mutableStateOf("") }
    var passphrase by remember { mutableStateOf("") }
    var confirmation by remember { mutableStateOf("") }
    val passwordOptions = KeyboardOptions(keyboardType = KeyboardType.Password)
    val mask = PasswordVisualTransformation()
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text("Descarrega el ZIP xifrat") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Confirma la contrasenya del compte i tria una contrasenya per al ZIP d'almenys 16 caràcters. Podràs obrir-lo amb 7-Zip o WinRAR.")
                OutlinedTextField(password, { password = it }, Modifier.fillMaxWidth(), label = { Text("Contrasenya del compte") },
                    singleLine = true, keyboardOptions = passwordOptions, visualTransformation = mask)
                OutlinedTextField(passphrase, { passphrase = it.take(128) }, Modifier.fillMaxWidth(), label = { Text("Contrasenya del ZIP") },
                    singleLine = true, keyboardOptions = passwordOptions, visualTransformation = mask)
                OutlinedTextField(confirmation, { confirmation = it.take(128) }, Modifier.fillMaxWidth(), label = { Text("Repeteix la contrasenya del ZIP") },
                    singleLine = true, keyboardOptions = passwordOptions, visualTransformation = mask,
                    isError = confirmation.isNotEmpty() && passphrase != confirmation)
            }
        },
        confirmButton = { TextButton({ onExport(password, passphrase) },
            enabled = password.isNotEmpty() && passphrase.trim().length >= 16 && passphrase == confirmation && passphrase != password) {
            Text("Genera el fitxer")
        } },
        dismissButton = { TextButton(onClose) { Text("Cancel·la") } }
    )
}
