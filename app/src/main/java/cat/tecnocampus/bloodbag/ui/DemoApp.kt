package cat.tecnocampus.bloodbag.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cat.tecnocampus.bloodbag.WelcomeScreen
import cat.tecnocampus.bloodbag.data.*
import cat.tecnocampus.bloodbag.domain.DemoEngine
import cat.tecnocampus.bloodbag.domain.QrTokens

@Composable fun DemoApp(onCloud: () -> Unit) {
    val context = LocalContext.current
    val repository = remember { DemoRepository(context) }
    val world by repository.world.collectAsState()
    var welcome by rememberSaveable { mutableStateOf(true) }
    var admin by rememberSaveable { mutableStateOf(false) }
    var uid by rememberSaveable { mutableStateOf(DemoEngine.MAIN_STUDENT) }
    var page by rememberSaveable { mutableIntStateOf(0) }
    var message by rememberSaveable { mutableStateOf<String?>(null) }
    var settings by rememberSaveable { mutableStateOf(false) }
    var codeDialog by rememberSaveable { mutableStateOf(false) }
    var code by rememberSaveable { mutableStateOf("") }
    var campaign by remember { mutableStateOf<LiveCampaign?>(null) }
    var slot by rememberSaveable { mutableStateOf<String?>(null) }
    var personalQr by rememberSaveable { mutableStateOf(false) }
    // Recompute both roles from the same persistent world after every local mutation.
    val data = remember(world,uid,admin) { repository.snapshot(uid,admin) }
    fun perform(action: () -> Unit) { try { action() } catch (e: Exception) { message = e.message ?: "Revisa les dades." } }
    fun reset() { repository.reset(); uid = DemoEngine.MAIN_STUDENT; page = 0; admin = false; settings = false; message = "Demo restaurada. Ja pots començar una presentació nova." }
    val scan = rememberQrScanner(onResult = { raw ->
        runCatching { QrTokens.code(raw,true) }.onSuccess { code = it; codeDialog = true; message = null }.onFailure { message = it.message }
    },onCancelled = { message = "Lectura cancel·lada. Pots simular-la amb el QR pendent de la demo." })
    BackHandler(!welcome) { if (codeDialog) codeDialog = false else if (campaign != null) campaign = null else if (settings) settings = false else if (admin) admin = false else if (page != 0) page = 0 else welcome = true }
    if (welcome) {
        WelcomeScreen(onDemo = { welcome = false },onRegister = { p,_ -> uid = repository.addProfile(p); welcome = false },onCloud = onCloud)
        return
    }
    Scaffold(containerColor = Paper,topBar = {
        Column(Modifier.background(Color.White).windowInsetsPadding(WindowInsets.statusBars)) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 22.dp,vertical = 12.dp),verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.weight(1f)) { Brand(compact = true) }
                TextButton({ settings = true }) { Text("Demo",fontSize = 12.sp) }
            }
            Row(Modifier.fillMaxWidth().background(CampusTint).padding(horizontal = 22.dp,vertical = 8.dp)) {
                Text(if (admin) "DEMO LOCAL · ADMINISTRADOR" else "DEMO LOCAL · ESTUDIANT",Modifier.weight(1f),color = CampusAccent,fontSize = 10.sp)
                TextButton({ admin = !admin; page = 0; message = null },contentPadding = PaddingValues(0.dp),modifier = Modifier.height(24.dp)) { Text(if (admin) "Estudiant" else "Admin",fontSize = 10.sp) }
            }
        }
    },bottomBar = {
        if (!admin) NavigationBar(containerColor = Color.White,tonalElevation = 0.dp) {
            listOf("Inici","Lliga","Dona","Perfil").forEachIndexed { index,title ->
                NavigationBarItem(selected = page == index,onClick = { page = index },label = { Text(title,fontSize = 10.sp) },
                    icon = { Mark(listOf(Symbol.Home,Symbol.Trophy,Symbol.Drop,Symbol.User)[index],if (page == index) CampusAccent else Muted) },
                    colors = NavigationBarItemDefaults.colors(indicatorColor = CampusTint,selectedTextColor = CampusAccent))
            }
        }
    }) { padding -> Column(Modifier.fillMaxSize().padding(padding)) {
        message?.let { text -> Row(Modifier.fillMaxWidth().background(CampusTint).padding(12.dp),verticalAlignment = Alignment.CenterVertically) {
            Text(text,Modifier.weight(1f),color = CampusAccent,fontSize = 12.sp)
            TextButton({ message = null }) { Text("Tanca",fontSize = 10.sp) }
        } }
        if (admin) AdminPanel(data,true,{ repository.saveCampaign(it) },{ id,count -> repository.setCensus(id,count) },{ id,camp -> repository.issueQr(id,camp) },
            onSignOut = { admin = false },onDemoReset = ::reset,onDemoStudent = { issued ->
                uid = issued.uid; admin = false; page = 2; code = QrTokens.donation(issued.raw,true); codeDialog = true; message = null
            })
        else when(page) {
            0 -> CloudHome(data,uid,{ page = 2 },{ code = ""; message = null; codeDialog = true })
            1 -> CloudLeague(data,uid)
            2 -> CloudDonate(data,{ campaign = it; slot = null; message = null },{ repository.cancel(uid); message = "Reserva fictícia cancel·lada." },{ code = ""; message = null; codeDialog = true })
            3 -> CloudProfile(data,uid,{ welcome = true },{ settings = true },demo = true,onQr = { personalQr = true })
        }
    } }
    if (settings) AlertDialog(onDismissRequest = { settings = false },title = { Text("Prepara la demostració") },text = {
        Column(Modifier.verticalScroll(rememberScrollState()),verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Text("Dades fictícies desades només en aquest dispositiu. Pots fer el recorregut complet sense connexió.",fontSize = 12.sp)
            LiveChoice("Estudiant de mostra",world.students.first { it.uid == uid }.profile.name,world.students.map { it.uid to it.profile.name }) { uid = it; page = 0; settings = false }
            ActionButton("Obre l’administració de demostració",{ admin = true; settings = false; message = null },icon = Symbol.User)
            Text("Administrador simulat: ${DemoEngine.ADMIN_EMAIL}. El compte real necessita iniciar sessió amb els seus permisos Firebase.",fontSize = 11.sp,color = Muted)
            Text("Guió: reserva una franja → Admin → Validació → emet QR → simula la lectura → valida → consulta punts i classificació.",fontSize = 12.sp)
            OutlinedButton({ settings = false; onCloud() },Modifier.fillMaxWidth()) { Text("Entra amb el teu compte real") }
            TextButton(::reset,Modifier.fillMaxWidth()) { Text("Reinicia les dades de la demo") }
        }
    },confirmButton = { TextButton({ settings = false }) { Text("Tanca") } })
    if (personalQr) QrDialog("QR de l’estudiant de mostra",QrTokens.student(uid,true),"QR fictici per provar la identificació al panell d’administració de la demo.",{ personalQr = false })
    if (codeDialog) AlertDialog(onDismissRequest = { codeDialog = false },title = { Text("Valida el teu gest.") },text = {
        Column(Modifier.verticalScroll(rememberScrollState()),verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Pill("VALIDACIÓ DE DEMOSTRACIÓ")
            ActionButton("Escaneja el QR de donació",scan,icon = Symbol.Code)
            OutlinedTextField(code,{ code = it.take(140) },Modifier.fillMaxWidth().testTag("demo-code"),label = { Text("Codi personal o contingut del QR") })
            repository.pendingCode(uid)?.let { pending ->
                OutlinedButton({ code = QrTokens.donation(pending.raw,true); message = null },Modifier.fillMaxWidth()) { Text("Simula la lectura del QR pendent") }
            }
            Text("Emet primer un QR des del panell Admin. Els codis són personals i només puntuen una vegada per campanya.",fontSize = 12.sp,color = Muted)
            message?.let { Text(it,color = DonationRed,fontSize = 12.sp) }
        }
    },confirmButton = { TextButton({ perform { val points = repository.redeem(uid,code); codeDialog = false; message = "+$points punts! La demo ja ha actualitzat el grau i la classe." } },enabled = code.isNotBlank()) { Text("Valida") } },dismissButton = { TextButton({ codeDialog = false }) { Text("Torna") } })
    campaign?.let { c -> AlertDialog(onDismissRequest = { campaign = null },title = { Text("Tria el teu moment.") },text = {
        Column(Modifier.verticalScroll(rememberScrollState()),verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(c.title); Text(campusDate(c.startAt),fontSize = 12.sp,color = Muted)
            c.slots.chunked(3).forEach { row -> Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) { row.forEach { value -> FilterChip(slot == value,{ slot = value },label = { Text(value,fontSize = 11.sp) }) } } }
            Text("Reserva fictícia per a la presentació.",fontSize = 11.sp,color = Muted)
            message?.let { Text(it,color = DonationRed,fontSize = 12.sp) }
        }
    },confirmButton = { TextButton({ slot?.let { value -> perform { repository.reserve(uid,c.id,value); campaign = null; message = "Reserva fictícia desada." } } },enabled = slot != null) { Text("Desa la reserva") } },dismissButton = { TextButton({ campaign = null }) { Text("Torna") } }) }
}
