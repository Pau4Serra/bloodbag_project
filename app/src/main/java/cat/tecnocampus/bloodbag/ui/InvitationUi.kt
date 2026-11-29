package cat.tecnocampus.bloodbag.ui

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import cat.tecnocampus.bloodbag.BuildConfig
import cat.tecnocampus.bloodbag.data.LiveCampaign
import cat.tecnocampus.bloodbag.domain.InvitationLinks
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

internal data class SharedInvitation(val campaign: LiveCampaign, val url: String)

@Composable
internal fun ShareInvitationDialog(invitation: SharedInvitation, onClose: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var preparingStory by remember { mutableStateOf(false) }
    fun notify(message: String) { Toast.makeText(context, message, Toast.LENGTH_LONG).show() }
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text("Comparteix") },
        text = {
            Column {
                Text("Guanyes 5 punts per cada estudiant que entri amb el teu enllaç.",
                    color = Muted, fontSize = 13.sp, lineHeight = 19.sp)
                TextButton({
                    val campaign = invitation.campaign
                    val message = "${campaign.title}\n${campusDate(campaign.startAt)} · ${campaign.location}\n\nEntra a BLOODBAG amb la meva invitació:\n${invitation.url}"
                    val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, message)
                    if (!context.launch(send.setPackage("com.whatsapp")) &&
                        !context.launch(send.setPackage("com.whatsapp.w4b")) &&
                        !context.launch(Intent(Intent.ACTION_VIEW, Uri.parse("https://wa.me/?text=${Uri.encode(message)}")))) {
                        notify("No s'ha pogut obrir WhatsApp.")
                    } else {
                        onClose()
                    }
                }, modifier = Modifier.fillMaxWidth(), enabled = !preparingStory) { Text("Envia per WhatsApp") }
                TextButton({
                    copyInvitation(context, invitation.url)
                    if (BuildConfig.META_APP_ID.isEmpty()) {
                        notify("Instagram no està configurat en aquesta versió.")
                    } else {
                        preparingStory = true
                        scope.launch {
                            try {
                                val image = withContext(Dispatchers.IO) { storyUri(context, invitation) }
                                val edit = Intent("com.instagram.share.ADD_TO_STORY")
                                    .setPackage("com.instagram.android")
                                    .setDataAndType(image, "image/png")
                                    .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                    .putExtra("source_application", BuildConfig.META_APP_ID)
                                    .apply { clipData = ClipData.newRawUri("Història BLOODBAG", image) }
                                if (context.launch(edit)) {
                                    notify("Enllaç copiat. Enganxa'l a l'adhesiu «Enllaç» d'Instagram.")
                                    onClose()
                                } else {
                                    notify("Enllaç copiat, però no s'ha pogut obrir Instagram Stories.")
                                }
                            } catch (error: CancellationException) {
                                throw error
                            } catch (_: Exception) {
                                notify("No s'ha pogut preparar la història.")
                            } finally {
                                preparingStory = false
                            }
                        }
                    }
                }, modifier = Modifier.fillMaxWidth(), enabled = !preparingStory) {
                    Text(if (preparingStory) "Preparant la història…" else "Comparteix a Instagram")
                }
            }
        },
        confirmButton = {}
    )
}

@Composable
internal fun InvitationCodeDialog(initialInput: String, onAccept: (String) -> Unit, onClose: () -> Unit) {
    var input by remember(initialInput) { mutableStateOf(initialInput) }
    val code = InvitationLinks.parse(input, BuildConfig.INVITATION_ORIGIN)
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text("Tens una invitació?") },
        text = {
            OutlinedTextField(input, { input = it.take(300) }, Modifier.fillMaxWidth(),
                label = { Text("Codi o enllaç d'invitació") }, singleLine = true)
        },
        confirmButton = { TextButton({ code?.let(onAccept) }, enabled = code != null) { Text("Entra a la campanya") } },
        dismissButton = { TextButton(onClose) { Text("Cancel·la") } }
    )
}

private fun copyInvitation(context: Context, url: String) {
    context.getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText("Invitació BLOODBAG", url))
}

private fun Context.launch(intent: Intent): Boolean = try {
    startActivity(intent)
    true
} catch (_: ActivityNotFoundException) {
    false
}

private fun storyUri(context: Context, invitation: SharedInvitation): Uri {
    val directory = File(context.cacheDir, "invitation-images").apply { mkdirs() }
    val expiry = System.currentTimeMillis() - 24 * 60 * 60 * 1000L
    directory.listFiles()?.filter { it.lastModified() < expiry }?.forEach { it.delete() }
    val file = File.createTempFile("campanya-", ".png", directory)
    file.outputStream().use { writeStoryImage(context, invitation, it) }
    return FileProvider.getUriForFile(context, "${context.packageName}.invitation-files", file)
}

