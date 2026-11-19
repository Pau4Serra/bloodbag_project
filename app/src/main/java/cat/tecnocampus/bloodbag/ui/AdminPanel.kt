package cat.tecnocampus.bloodbag.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cat.tecnocampus.bloodbag.data.*
import cat.tecnocampus.bloodbag.domain.QrTokens
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.ZoneId

@Composable fun AdminPanel(data: FirebaseSnapshot, demo: Boolean, onSave: suspend (CampaignDraft) -> Unit,
    onCensus: suspend (String,Int) -> Unit, onIssue: suspend (String,String) -> IssuedQr,
    onSignOut: () -> Unit, onDemoReset: (() -> Unit)? = null, onDemoStudent: ((IssuedQr) -> Unit)? = null) {
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    var editing by remember { mutableStateOf(false) }
    var campaign by remember { mutableStateOf<LiveCampaign?>(null) }
    var selectedUid by rememberSaveable { mutableStateOf("") }
    var selectedCampaign by rememberSaveable { mutableStateOf("") }
    var confirmed by rememberSaveable { mutableStateOf(false) }
    var issued by remember { mutableStateOf<IssuedQr?>(null) }
    var censusDegree by remember { mutableStateOf<LiveDegree?>(null) }
    var censusValue by remember { mutableStateOf("") }
    var reset by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    fun perform(action: suspend () -> Unit) {
        if (busy) return
        scope.launch { busy = true; message = null
            try { action() } catch (e: CancellationException) { throw e }
            catch (e: Exception) { message = firebaseMessage(e) } finally { busy = false }
        }
    }
    val scan = rememberQrScanner(onResult = { raw ->
        runCatching { QrTokens.studentId(raw,demo) }.onSuccess { uid ->
            if (data.students.any { it.uid == uid }) { selectedUid = uid; tab = 2; confirmed = false; message = "Estudiant identificat. Confirma la donació abans d’emetre el QR." }
            else message = "No s’ha trobat cap estudiant amb aquest QR."
        }.onFailure { message = it.message }
    }, onCancelled = { message = "Lectura cancel·lada. També pots seleccionar l’estudiant de la llista." })
    CloudPage {
        Pill(if (demo) "ADMINISTRACIÓ · SIMULACIÓ LOCAL" else "ADMINISTRACIÓ · ACCÉS AUTORITZAT")
        CloudHeading("Organitzem el nostre impacte.","Campanyes, reserves i validació de donacions del campus.")
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf("Resum","Campanyes","Validació").forEachIndexed { i,title -> FilterChip(tab == i,{ tab = i; message = null },label = { Text(title,fontSize = 11.sp) }) }
        }
        (message ?: data.error)?.let { Text(it,color = CampusAccent,fontSize = 13.sp) }
        if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
        when(tab) {
            0 -> {
                Panel(color = CampusBlack) {
                    Text("EL CAMPUS SUMA",color = CampusGold,fontSize = 10.sp)
                    val donations = data.members.sumOf { it.donationCount }
                    val reservations = data.reservations.count { it.status == "reserved" }
                    Text(if (donations == 1) "1 donació" else "$donations donacions",color = Color.White,fontSize = 29.sp,fontWeight = FontWeight.Light)
                    Text("${data.students.size} ${if (data.students.size == 1) "estudiant" else "estudiants"} · $reservations ${if (reservations == 1) "reserva activa" else "reserves actives"}",color = HeroMuted,fontSize = 12.sp)
                }
                SectionTitle("Reserves del campus")
                if (data.reservations.isEmpty()) Text("Encara no hi ha reserves.",color = Muted)
                data.reservations.sortedBy { it.slot }.forEach { r -> Panel {
                    Text(data.students.firstOrNull { it.uid == r.uid }?.profile?.name ?: "Estudiant",fontWeight = FontWeight.Medium)
                    Text("${data.campaigns.firstOrNull { it.id == r.campaignId }?.title ?: r.campaignId} · ${r.slot}",fontSize = 12.sp,color = Muted)
                    Pill(when(r.status) { "reserved" -> "RESERVADA"; "attended" -> "DONACIÓ VALIDADA"; else -> "CANCEL·LADA" })
                    if (r.status == "reserved") TextButton({ selectedUid = r.uid; selectedCampaign = r.campaignId; confirmed = false; tab = 2 }) { Text("Prepara la validació") }
                } }
                SectionTitle("Cens per a la lliga")
                if (demo) Text("Cens fictici per a la presentació.",color = Muted,fontSize = 12.sp)
                data.degrees.forEach { d -> Panel {
                    Text(d.name,fontSize = 14.sp,fontWeight = FontWeight.Medium)
                    Text("${d.enrolled} estudiants",color = Muted,fontSize = 12.sp)
                    TextButton({ censusDegree = d; censusValue = d.enrolled.toString() }) { Text("Modifica el cens") }
                } }
            }
            1 -> {
                ActionButton("Crea una campanya",{ campaign = null; editing = true; message = null },enabled = !busy,icon = Symbol.Calendar)
                if (data.campaigns.isEmpty()) Text("Crea la primera campanya del campus.",color = Muted)
                data.campaigns.forEach { c -> Panel {
                    Pill(if (c.published) "PUBLICADA" else "ESBORRANY",if (c.published) Mint else CampusTint,if (c.published) Green else CampusAccent)
                    Text(c.title,fontSize = 19.sp,fontWeight = FontWeight.Medium)
                    InfoLine(Symbol.Calendar,campusDate(c.startAt)); InfoLine(Symbol.Pin,c.location)
                    Text("${c.slots.size} franges · ${data.reservations.count { it.campaignId == c.id && it.status == "reserved" }} reserves actives",color = Muted,fontSize = 12.sp)
                    TextButton({ campaign = c; editing = true; message = null }) { Text("Edita la campanya") }
                } }
            }
            2 -> {
                ActionButton("Escaneja el QR de l’estudiant",scan,enabled = !busy,icon = Symbol.Code)
                LiveChoice("Estudiant",data.students.firstOrNull { it.uid == selectedUid }?.profile?.name ?: "Selecciona un estudiant",
                    data.students.map { s -> s.uid to "${s.profile.name} · ${s.profile.yearLabel} · ${data.degrees.firstOrNull { it.id == s.profile.degreeId }?.name.orEmpty()}" }) { selectedUid = it; confirmed = false }
                LiveChoice("Campanya",data.campaigns.firstOrNull { it.id == selectedCampaign }?.title ?: "Selecciona una campanya publicada",
                    data.campaigns.filter { it.published && it.endAt > com.google.firebase.Timestamp.now() }.map { it.id to it.title }) { selectedCampaign = it; confirmed = false }
                data.students.firstOrNull { it.uid == selectedUid }?.let { student ->
                    val member = data.members.firstOrNull { it.uid == selectedUid }
                    val reserved = data.reservations.any { it.uid == selectedUid && it.campaignId == selectedCampaign && it.status == "reserved" }
                    val first = (member?.donationCount ?: 0) == 0
                    Panel {
                        Text(student.profile.name,fontSize = 20.sp,fontWeight = FontWeight.Medium)
                        Text(student.profile.email,fontSize = 12.sp,color = Muted)
                        Text("${student.profile.yearLabel} · ${data.degrees.firstOrNull { it.id == student.profile.degreeId }?.name.orEmpty()}",fontSize = 12.sp,color = Muted)
                        Text("100 punts per donació${if (first) " + 50 per primera donació a la lliga" else ""}${if (reserved) " + 15 per reserva" else ""}.",fontSize = 13.sp)
                    }
                }
                Row { Checkbox(confirmed,{ confirmed = it },enabled = !busy); Text("Confirmo que el personal autoritzat ha validat la donació d’aquest estudiant.",Modifier.weight(1f).padding(top = 8.dp),fontSize = 12.sp) }
                ActionButton("Emet QR personal de donació",{ perform { issued = onIssue(selectedUid,selectedCampaign); confirmed = false } },
                    enabled = !busy && confirmed && selectedUid.isNotBlank() && selectedCampaign.isNotBlank(),icon = Symbol.Check)
                Text("L’estudiant escaneja aquest QR des del seu compte. El codi és personal, caduca i només compta una vegada per campanya.",fontSize = 12.sp,color = Muted)
            }
        }
        OutlinedButton(onSignOut,Modifier.fillMaxWidth(),enabled = !busy) { Text(if (demo) "Torna al mode estudiant" else "Tanca la sessió d’administració") }
        if (onDemoReset != null) TextButton({ reset = true },Modifier.fillMaxWidth()) { Text("Reinicia tota la demostració",color = Muted) }
    }
    if (editing) CampaignEditor(campaign,busy,message,{ editing = false }) { draft -> perform { onSave(draft); editing = false; message = "Campanya desada." } }
    issued?.let { qr -> QrDialog("Donació autoritzada · ${qr.points} punts",QrTokens.donation(qr.raw,demo),
        "QR personal per a ${data.students.firstOrNull { it.uid == qr.uid }?.profile?.name.orEmpty()}. Els punts s’actualitzen quan l’estudiant el valida.",{ issued = null }) {
        SelectionContainer { Text(qr.raw,Modifier.testTag("issued-qr-code"),fontSize = 11.sp) }
        if (onDemoStudent != null) ActionButton("Simula la lectura com a estudiant",{ issued = null; onDemoStudent(qr) },icon = Symbol.Code)
    } }
    censusDegree?.let { d -> AlertDialog(onDismissRequest = { if (!busy) censusDegree = null },title = { Text("Cens del grau") },text = {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(d.name); OutlinedTextField(censusValue,{ censusValue = it.filter(Char::isDigit).take(6) },label = { Text("Estudiants matriculats") },singleLine = true)
            Text("Un cens zero deixa pendent la classificació ponderada.",fontSize = 12.sp,color = Muted)
            message?.let { Text(it,color = CampusAccent) }
        }
    },confirmButton = { TextButton({ perform { onCensus(d.id,censusValue.toIntOrNull() ?: error("Cens incorrecte.")); censusDegree = null } },enabled = !busy) { Text("Desa") } },dismissButton = { TextButton({ censusDegree = null }) { Text("Torna") } }) }
    if (reset) AlertDialog(onDismissRequest = { reset = false },title = { Text("Reinicia la demo?") },text = { Text("Es restauraran els estudiants, les campanyes, els punts i les reserves fictícies. Els comptes reals no canvien.") },confirmButton = {
        TextButton({ reset = false; onDemoReset?.invoke() }) { Text("Reinicia la demo") }
    },dismissButton = { TextButton({ reset = false }) { Text("Torna") } })
}

@Composable private fun CampaignEditor(existing: LiveCampaign?, busy: Boolean, error: String?, onDismiss: () -> Unit, onSave: (CampaignDraft) -> Unit) {
    var title by rememberSaveable { mutableStateOf(existing?.title.orEmpty()) }
    var location by rememberSaveable { mutableStateOf(existing?.location ?: "Plaça del TecnoCampus · TCM1") }
    var date by rememberSaveable { mutableStateOf(existing?.startAt?.toDate()?.toInstant()?.atZone(ZoneId.of("Europe/Madrid"))?.toLocalDate()?.toString() ?: LocalDate.now(ZoneId.of("Europe/Madrid")).plusDays(1).toString()) }
    var slots by rememberSaveable { mutableStateOf(existing?.slots?.joinToString(", ") ?: "09:00, 09:30, 10:00, 10:30, 11:00, 11:30") }
    var published by rememberSaveable { mutableStateOf(existing?.published ?: false) }
    AlertDialog(onDismissRequest = { if (!busy) onDismiss() },title = { Text(if (existing == null) "Nova campanya" else "Edita la campanya") },text = {
        Column(Modifier.verticalScroll(rememberScrollState()),verticalArrangement = Arrangement.spacedBy(12.dp)) {
            OutlinedTextField(title,{ title = it.take(100) },Modifier.testTag("admin-campaign-title"),label = { Text("Títol") },enabled = !busy)
            OutlinedTextField(location,{ location = it.take(160) },Modifier.testTag("admin-campaign-location"),label = { Text("Lloc") },enabled = !busy)
            OutlinedTextField(date,{ date = it.take(10) },Modifier.testTag("admin-campaign-date"),label = { Text("Data · AAAA-MM-DD") },singleLine = true,enabled = !busy)
            OutlinedTextField(slots,{ slots = it.take(300) },label = { Text("Franges HH:mm, separades per comes") },enabled = !busy)
            Row { Checkbox(published,{ published = it },enabled = !busy); Text("Publicada per als estudiants",Modifier.padding(top = 12.dp),fontSize = 12.sp) }
            Text("Horari del campus (Europe/Madrid). La campanya acaba 30 minuts després de l’última franja.",fontSize = 11.sp,color = Muted)
            error?.let { Text(it,color = DonationRed,fontSize = 12.sp) }
        }
    },confirmButton = { TextButton({ onSave(CampaignDraft(existing?.id,title,location,date,slots,published)) },enabled = !busy) { Text("Desa la campanya") } },dismissButton = { TextButton(onDismiss,enabled = !busy) { Text("Torna") } })
}
