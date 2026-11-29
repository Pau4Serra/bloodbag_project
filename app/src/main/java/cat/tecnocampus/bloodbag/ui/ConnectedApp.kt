package cat.tecnocampus.bloodbag.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cat.tecnocampus.bloodbag.BuildConfig
import cat.tecnocampus.bloodbag.data.*
import cat.tecnocampus.bloodbag.domain.AccountValidation
import cat.tecnocampus.bloodbag.domain.InvitationLinks
import cat.tecnocampus.bloodbag.domain.ProfileStatus
import cat.tecnocampus.bloodbag.domain.ProfileState
import cat.tecnocampus.bloodbag.domain.QrTokens
import cat.tecnocampus.bloodbag.domain.yearLabel
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable fun ConnectedApp(repository: FirebaseRepository, invitation: String? = null, onInvitationUsed: (String) -> Unit = {}) {
    var user by remember { mutableStateOf(repository.auth.currentUser) }
    var authReady by remember { mutableStateOf(false) }
    DisposableEffect(repository) {
        val listener = FirebaseAuth.AuthStateListener { user = it.currentUser; authReady = true }
        repository.auth.addAuthStateListener(listener)
        onDispose { repository.auth.removeAuthStateListener(listener); repository.stopListening() }
    }
    // Navigation, dialogs, role and transient account data must never leak into another session.
    if (!authReady) Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = CampusAccent) }
    else key(user?.uid) { ConnectedSession(repository, user, invitation, onInvitationUsed) }
}

@Composable private fun ConnectedSession(repository: FirebaseRepository, user: FirebaseUser?, invitation: String?, onInvitationUsed: (String) -> Unit) {
    var verified by remember { mutableStateOf(user?.isEmailVerified == true) }
    val data by repository.snapshot.collectAsState()
    var busy by remember { mutableStateOf(false) }
    var message by rememberSaveable { mutableStateOf<String?>(null) }
    var page by rememberSaveable { mutableIntStateOf(0) }
    var codeDialog by rememberSaveable { mutableStateOf(false) }
    var code by rememberSaveable { mutableStateOf("") }
    var selectedCampaign by remember { mutableStateOf<LiveCampaign?>(null) }
    var selectedSlot by rememberSaveable { mutableStateOf<String?>(null) }
    var cancelDialog by rememberSaveable { mutableStateOf(false) }
    var admin by remember { mutableStateOf(false) }
    var roleReady by remember { mutableStateOf(false) }
    var roleError by remember { mutableStateOf<String?>(null) }
    var roleRetry by remember { mutableIntStateOf(0) }
    var personalQr by remember { mutableStateOf(false) }
    var inviteCodeDialog by rememberSaveable { mutableStateOf(false) }
    var manualInvitation by rememberSaveable { mutableStateOf<String?>(null) }
    var inviteRetry by remember { mutableIntStateOf(0) }
    var inviteFailed by remember { mutableStateOf(false) }
    var invitedCampaign by rememberSaveable { mutableStateOf<String?>(null) }
    var sharedInvitation by remember { mutableStateOf<SharedInvitation?>(null) }
    val scope = rememberCoroutineScope()
    fun perform(action: suspend () -> Unit) {
        if (busy) return
        scope.launch {
            busy = true; message = null
            try { action() }
            catch (e: CancellationException) { throw e }
            catch (e: Exception) { message = firebaseMessage(e) }
            finally { busy = false }
        }
    }
    LaunchedEffect(user?.uid, verified, roleRetry) {
        roleReady = false; admin = false; roleError = null
        repository.stopListening()
        if (verified) {
            try { admin = repository.isAdministrator(forceRefresh = roleRetry > 0); repository.listen(admin) }
            catch (e: CancellationException) { throw e }
            catch (e: Exception) { roleError = firebaseMessage(e) }
        }
        roleReady = true
    }
    val pendingInvitation = invitation ?: manualInvitation
    val canAcceptInvitation = verified && roleReady && !admin && data.ownerUid == user?.uid &&
        data.profileState.status == ProfileStatus.READY
    LaunchedEffect(pendingInvitation, canAcceptInvitation, inviteRetry) {
        if (!canAcceptInvitation || pendingInvitation == null) return@LaunchedEffect
        inviteFailed = false
        try {
            val result = repository.acceptInvitation(pendingInvitation)
            invitedCampaign = result.campaignId
            if (invitedCampaign != null) page = 2
            message = when (result.status) {
                "accepted" -> "Invitació utilitzada. La persona que t'ha convidat ha sumat 5 punts."
                "already" -> "El teu compte ja ha utilitzat una invitació per a aquesta campanya."
                "self" -> "Has obert la teva invitació. Ja ets a la campanya."
                else -> "Aquesta invitació ja no està disponible."
            }
            manualInvitation = null
            onInvitationUsed(pendingInvitation)
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            inviteFailed = true
            message = firebaseMessage(error)
        }
    }
    BackHandler(codeDialog || selectedCampaign != null || page != 0) {
        if (codeDialog) codeDialog = false else if (selectedCampaign != null) selectedCampaign = null else page = 0
    }
    val current = user
    Scaffold(containerColor = Paper, topBar = {
        Column(Modifier.background(Color.White).windowInsetsPadding(WindowInsets.statusBars)) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 22.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.weight(1f)) { Brand(compact = true) }
                Spacer(Modifier.width(16.dp))
                BloodBankLogo(Modifier.width(116.dp).height(34.dp))
            }
            Row(Modifier.fillMaxWidth().background(CampusTint).padding(horizontal = 22.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Mark(Symbol.Check, CampusAccent, Modifier.size(13.dp)); Spacer(Modifier.width(8.dp))
                Text("LA LLIGA SOLIDÀRIA DEL TECNOCAMPUS", color = CampusAccent, fontSize = 9.sp, fontWeight = FontWeight.Medium, letterSpacing = .6.sp)
            }
            if (busy) LinearProgressIndicator(Modifier.fillMaxWidth(), color = CampusAccent)
        }
    }, bottomBar = {
        if (current != null && verified && !admin && roleReady && data.profile != null) NavigationBar(containerColor = Color.White, tonalElevation = 0.dp) {
            listOf("Inici", "Lliga", "Dona", "Perfil").forEachIndexed { index, title ->
                NavigationBarItem(selected = page == index, onClick = { page = index }, label = { Text(title, fontSize = 10.sp) },
                    icon = { Mark(listOf(Symbol.Home,Symbol.Trophy,Symbol.Drop,Symbol.User)[index], if (page == index) CampusAccent else Muted, Modifier.size(21.dp)) },
                    colors = NavigationBarItemDefaults.colors(indicatorColor = CampusTint, selectedTextColor = CampusAccent))
            }
        }
    }) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            (message ?: data.error)?.let { text ->
                Row(Modifier.fillMaxWidth().background(CampusTint).padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(text, Modifier.weight(1f), color = CampusBlack, fontSize = 12.sp, lineHeight = 18.sp)
                    TextButton({
                        message = null
                        if (inviteFailed) inviteRetry++
                        else if (data.error != null) repository.listen(admin)
                    }) { Text(if (inviteFailed || data.error != null) "Reintenta" else "Tanca", fontSize = 10.sp) }
                }
            }
            when {
                current == null -> CloudLogin(busy, onSignIn = { email, password -> perform { repository.signIn(email,password) } },
                    onSignUp = { email,password -> perform { repository.signUp(email,password) } },
                    onReset = { email -> perform { repository.resetPassword(email); message = "Si aquest correu té un compte, rebràs les instruccions per recuperar l’accés." } })
                !verified -> CloudPage {
                    Pill("NOMÉS FALTA UN PAS", Mint, Green)
                    CloudHeading("Verifica el teu correu.", "T’hem enviat un enllaç a ${current.email}. Obre’l per confirmar que el correu és teu.")
                    ActionButton("Ja he verificat el correu", { perform {
                        verified = repository.refreshVerification()
                        if (!verified) message = "El correu encara no consta com a verificat. Obre l’enllaç i torna-ho a provar."
                    } }, enabled = !busy)
                    OutlinedButton({ perform { repository.sendVerification(); message = "Correu de verificació reenviat." } }, Modifier.fillMaxWidth(), enabled = !busy) { Text("Torna a enviar el correu") }
                    TextButton({ repository.signOut(); message = null }, enabled = !busy) { Text("Tanca la sessió") }
                }
                !roleReady -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = CampusAccent) }
                roleError != null -> CloudPage {
                    CloudHeading("Comprovem el teu accés.",roleError.orEmpty())
                    ActionButton("Torna a comprovar els permisos",{ roleRetry++ })
                    TextButton({ repository.signOut() }) { Text("Tanca la sessió") }
                }
                !admin && !AccountValidation.validInstitutionalEmail(current.email.orEmpty()) -> CloudPage {
                    CloudHeading("Aquest compte no té accés.","L’alumnat accedeix amb correu institucional. Els altres comptes necessiten un rol d’administració assignat al servidor.")
                    ActionButton("Tanca la sessió",{ repository.signOut() })
                }
                admin && data.loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = CampusAccent) }
                admin -> AdminPanel(data,repository::saveCampaign,repository::setCensus,repository::issueQr,repository::exportData,{ repository.signOut(); page = 0 })
                data.profileState.status != ProfileStatus.READY -> ProfileGate(data.profileState, { repository.listen(false) }, { repository.signOut() }) {
                    CloudCreateProfile(data.degrees, busy, { name, degree, year -> perform { repository.createProfile(name,degree,year) } }, { repository.signOut() })
                }
                else -> when (page) {
                    0 -> CloudHome(data, { page = 2 }, { code = ""; codeDialog = true })
                    1 -> CloudLeague(data) { repository.listen(false) }
                    2 -> CloudDonate(data, { selectedCampaign = it; selectedSlot = null }, { cancelDialog = true },
                        { code = ""; codeDialog = true }, invitedCampaign, onRetry = { repository.listen(false) })
                    3 -> CloudProfile(data, { repository.signOut(); message = null; page = 0 }, onQr = { personalQr = true }, onShare = { campaign ->
                        perform {
                            val invitationCode = repository.createInvitation(campaign.id)
                            sharedInvitation = SharedInvitation(campaign, InvitationLinks.url(invitationCode, BuildConfig.INVITATION_ORIGIN))
                        }
                    }, onInviteCode = { inviteCodeDialog = true }, busy = busy, onRetry = { repository.listen(false) })
                }
            }
        }
    }
    sharedInvitation?.let { ShareInvitationDialog(it) { sharedInvitation = null } }
    if (inviteCodeDialog) InvitationCodeDialog(pendingInvitation.orEmpty(), onAccept = { entered ->
        invitation?.let(onInvitationUsed)
        manualInvitation = entered
        inviteRetry++
        inviteCodeDialog = false
    }, onClose = { inviteCodeDialog = false })
    val scanCode = rememberQrScanner(onResult = { raw ->
        runCatching { QrTokens.code(raw) }.onSuccess { code = it; codeDialog = true; message = null }.onFailure { message = it.message }
    },onCancelled = { message = "Lectura cancel·lada. Pots introduir el codi manualment." })
    if (personalQr && current != null) QrDialog("El teu QR d’estudiant",QrTokens.student(current.uid),"Mostra’l al personal autoritzat perquè identifiqui el teu perfil. Aquest QR no concedeix punts.",{ personalQr = false })
    if (codeDialog) AlertDialog(onDismissRequest = { if (!busy) codeDialog = false }, title = { Text("Valida el teu gest.", fontWeight = FontWeight.Bold) }, text = {
        Column(Modifier.verticalScroll(rememberScrollState()),verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Text("Introdueix el codi personal d’un sol ús que t’ha facilitat l’organització després de validar la donació.", fontSize = 13.sp, lineHeight = 20.sp)
            ActionButton("Escaneja el QR de donació",scanCode,enabled = !busy,icon = Symbol.Code)
            OutlinedTextField(code, { code = it.take(140) }, Modifier.fillMaxWidth().testTag("cloud-code"), label = { Text("Codi de donació") }, singleLine = true, enabled = !busy, shape = RoundedCornerShape(12.dp))
            Text("Els punts els determina el codi validat. Un mateix codi o campanya no es pot comptabilitzar dues vegades.", fontSize = 11.sp, color = Muted, lineHeight = 17.sp)
            message?.let { Text(it, color = CampusAccent, fontSize = 12.sp) }
        }
    }, confirmButton = { TextButton({ perform { val points = repository.redeem(code); codeDialog = false; message = "+$points punts! El teu equip ja suma el teu gest." } }, enabled = !busy && code.isNotBlank()) { Text(if (busy) "Validant…" else "Valida") } }, dismissButton = { TextButton({ codeDialog = false }, enabled = !busy) { Text("Torna") } })

    selectedCampaign?.let { campaign -> AlertDialog(onDismissRequest = { if (!busy) selectedCampaign = null }, title = { Text("Tria el teu moment.") }, text = {
        Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(campaign.title, fontWeight = FontWeight.Bold)
            Text(campusDate(campaign.startAt), color = Muted, fontSize = 12.sp)
            campaign.slots.chunked(3).forEach { row -> Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                row.forEach { slot -> FilterChip(selected = selectedSlot == slot, onClick = { selectedSlot = slot }, label = { Text(slot, fontSize = 12.sp) }) }
            } }
            Text("La reserva es desa per a aquesta campanya del campus. No és una cita creada als sistemes del BST.", fontSize = 11.sp, color = Muted, lineHeight = 17.sp)
            message?.let { Text(it, color = CampusAccent, fontSize = 12.sp) }
        }
    }, confirmButton = { TextButton({ selectedSlot?.let { slot -> perform { repository.reserve(campaign.id,slot); selectedCampaign = null; message = "Reserva desada al teu compte." } } }, enabled = !busy && selectedSlot != null) { Text("Desa la reserva") } }, dismissButton = { TextButton({ selectedCampaign = null }, enabled = !busy) { Text("Torna") } }) }

    if (cancelDialog) AlertDialog(onDismissRequest = { if (!busy) cancelDialog = false }, title = { Text("Cancel·lar la reserva?") }, text = { Text("La reserva del teu compte quedarà cancel·lada. No es modifica cap cita externa del BST.") },
        confirmButton = { TextButton({ perform { repository.cancelReservation(); cancelDialog = false; message = "Reserva cancel·lada." } }, enabled = !busy) { Text("Cancel·la la reserva") } },
        dismissButton = { TextButton({ cancelDialog = false }, enabled = !busy) { Text("Conserva-la") } })
}

@Composable internal fun ProfileGate(state: ProfileState, onRetry: () -> Unit, onSignOut: () -> Unit, onCreate: @Composable () -> Unit) {
    when (state.status) {
        ProfileStatus.MISSING -> onCreate()
        ProfileStatus.LOADING -> Box(Modifier.fillMaxSize().testTag("profile-loading"), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = CampusAccent) }
        ProfileStatus.READY -> Unit
        else -> CloudPage {
            val invalid = state.status == ProfileStatus.INVALID
            CloudHeading(if (invalid) "El teu perfil necessita revisió." else "Comprovem el teu perfil.",
                if (invalid) "Hem trobat dades incompletes o inconsistents al compte. No tornis a donar-te d’alta: contacta amb l’organització per recuperar el perfil sense perdre els punts."
                else "Necessitem connexió per consultar les dades del teu compte. Això no significa que hagis de tornar a introduir el nom i el curs.")
            ActionButton("Torna a carregar el perfil", onRetry)
            TextButton(onSignOut) { Text("Tanca la sessió") }
        }
    }
}

@Composable internal fun CloudPage(content: @Composable ColumnScope.() -> Unit) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(Modifier.widthIn(max = 600.dp).fillMaxSize().imePadding().verticalScroll(rememberScrollState()).padding(22.dp), verticalArrangement = Arrangement.spacedBy(18.dp), content = content)
    }
}
@Composable internal fun CloudHeading(title: String, subtitle: String) {
    Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
        Box(Modifier.width(32.dp).height(3.dp).background(CampusGold))
        Text(title, fontSize = 30.sp, lineHeight = 35.sp, fontWeight = FontWeight.Light, letterSpacing = (-.6).sp)
        Text(subtitle, fontSize = 13.sp, lineHeight = 20.sp, color = Muted)
    }
}
@Composable private fun CloudLogin(busy: Boolean, onSignIn: (String,String) -> Unit, onSignUp: (String,String) -> Unit, onReset: (String) -> Unit) {
    var register by rememberSaveable { mutableStateOf(false) }
    var email by rememberSaveable { mutableStateOf("") }
    // Passwords deliberately do not use saved instance state or preferences.
    var password by remember { mutableStateOf("") }
    var confirm by remember { mutableStateOf("") }
    val validEmail = AccountValidation.validInstitutionalEmail(email)
    val validLogin = android.util.Patterns.EMAIL_ADDRESS.matcher(email.trim()).matches()
    CloudPage {
        Pill("LA TEVA COMUNITAT. EL TEU EQUIP.", CampusTint, CampusAccent)
        CloudHeading(if (register) "Fem bategar el campus." else "Torna al teu equip.", if (register) "Crea el teu compte amb el correu del TecnoCampus. Els teus punts t’acompanyaran en qualsevol dispositiu." else "Entra amb el compte de Bloodbag que has creat amb el teu correu institucional.")
        OutlinedTextField(email, { email = it.take(120) }, Modifier.fillMaxWidth().testTag("cloud-email"), label = { Text("Correu institucional") }, placeholder = { Text("nom@edu.tecnocampus.cat") }, singleLine = true, enabled = !busy, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email), shape = RoundedCornerShape(12.dp),
            supportingText = { Text("S’accepten @edu.tecnocampus.cat i @tecnocampus.cat.", fontSize = 10.sp) })
        OutlinedTextField(password, { password = it.take(128) }, Modifier.fillMaxWidth().testTag("cloud-password"), label = { Text("Contrasenya de Bloodbag") }, singleLine = true, enabled = !busy, visualTransformation = PasswordVisualTransformation(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password), shape = RoundedCornerShape(12.dp))
        if (register) {
            OutlinedTextField(confirm, { confirm = it.take(128) }, Modifier.fillMaxWidth(), label = { Text("Repeteix la contrasenya") }, singleLine = true, enabled = !busy, visualTransformation = PasswordVisualTransformation(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password), shape = RoundedCornerShape(12.dp))
            Text("Fes servir una contrasenya pròpia de Bloodbag, amb un mínim de 10 caràcters. No et demanem la contrasenya del correu universitari.", fontSize = 11.sp, lineHeight = 17.sp, color = Muted)
        }
        if (!register) Text("L’organització també pot entrar amb el seu compte d’administració autoritzat.",color = Muted,fontSize = 11.sp)
        ActionButton(if (register) "Crea el compte" else "Entra", { if (register) onSignUp(email,password) else onSignIn(email,password) }, enabled = !busy && (if (register) validEmail else validLogin) && password.isNotEmpty() && (!register || (password.length >= 10 && password == confirm)))
        if (!register) TextButton({ onReset(email) }, enabled = !busy && validLogin) { Text("He oblidat la contrasenya", fontSize = 12.sp) }
        OutlinedButton({ register = !register; password = ""; confirm = "" }, Modifier.fillMaxWidth(), enabled = !busy, shape = RoundedCornerShape(13.dp)) { Text(if (register) "Ja tinc compte" else "Encara no tinc compte", fontSize = 13.sp) }
        Text("El nom i el correu són privats. La classificació mostra el progrés dels equips.", color = Muted, fontSize = 11.sp, lineHeight = 17.sp)
    }
}
@Composable private fun CloudCreateProfile(degrees: List<LiveDegree>, busy: Boolean, onCreate: (String,String,Int) -> Unit, onSignOut: () -> Unit) {
    var name by rememberSaveable { mutableStateOf("") }
    var degreeId by rememberSaveable { mutableStateOf("info") }
    var year by rememberSaveable { mutableStateOf("1") }
    CloudPage {
        Pill("CORREU VERIFICAT", Mint, Green)
        CloudHeading("Troba el teu equip.", "Vincula el teu compte al grau i al curs on estudies. Tot el curs suma al mateix equip.")
        OutlinedTextField(name, { name = it.take(60) }, Modifier.fillMaxWidth().testTag("cloud-profile-name"), label = { Text("Nom") }, enabled = !busy, singleLine = true, shape = RoundedCornerShape(12.dp))
        LiveChoice("Grau", degrees.firstOrNull { it.id == degreeId }?.name ?: "Selecciona un grau", degrees.map { it.id to it.name }) { degreeId = it }
        LiveChoice("Curs", yearLabel(year.toInt()), (1..4).map { "$it" to yearLabel(it) }) { year = it }
        Text("Per mantenir una lliga justa, el grau i el curs queden vinculats al perfil. Si cal corregir-los, contacta amb l’organització.", color = Muted, fontSize = 12.sp, lineHeight = 18.sp)
        if (degrees.isEmpty()) Text("S’està carregant el catàleg de graus. Si no apareix, torna-ho a provar més tard.", color = Muted, fontSize = 12.sp)
        ActionButton("Uneix-me a la lliga", { onCreate(name,degreeId,year.toInt()) }, enabled = !busy && name.isNotBlank() && degrees.any { it.id == degreeId })
        TextButton(onSignOut, enabled = !busy) { Text("Tanca la sessió") }
    }
}
@Composable internal fun LiveChoice(label: String, value: String, options: List<Pair<String,String>>, onSelect: (String) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(label, color = Muted, fontSize = 11.sp)
        Box {
            Row(Modifier.fillMaxWidth().background(Color.White,RoundedCornerShape(12.dp)).clickable { expanded = true }.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(value, Modifier.weight(1f), fontSize = 13.sp); Mark(Symbol.Chevron,Muted,Modifier.size(15.dp))
            }
            DropdownMenu(expanded,{ expanded = false }) { options.forEach { (id,title) -> DropdownMenuItem(text = { Text(title,fontSize = 13.sp) }, onClick = { onSelect(id); expanded = false }) } }
        }
    }
}
@Composable internal fun CloudHome(data: FirebaseSnapshot, onDonate: () -> Unit, onCode: () -> Unit) {
    val mine = data.member
    val profile = requireNotNull(data.profile)
    CloudPage {
        CloudHeading("Hola, ${profile.name.substringBefore(' ')}!", "${profile.yearLabel} · ${data.degrees.firstOrNull { it.id == profile.degreeId }?.name.orEmpty()}")
        Panel(color = CampusBlack) {
            Text("EL CAMPUS QUE DONA VIDA", color = CampusGold, fontSize = 9.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
            HeroMessage("El teu gest\nfa equip.")
            ActionButton("Troba la teva campanya", onDonate)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Panel(Modifier.weight(1f)) { Text("ELS TEUS PUNTS", fontSize = 9.sp, color = Muted, fontWeight = FontWeight.Bold); Text("${mine?.points ?: 0}", fontSize = 37.sp, fontWeight = FontWeight.Bold); Text("Per al teu equip", fontSize = 11.sp, color = Muted) }
            Panel(Modifier.weight(1f)) { Text("ELS TEUS REFERITS", fontSize = 9.sp, color = Muted, fontWeight = FontWeight.Bold); Text("${mine?.referralPoints ?: 0}", fontSize = 37.sp, fontWeight = FontWeight.Bold); Text("Punts d'invitació", fontSize = 11.sp, color = Muted) }
        }
        ActionButton("Tinc un codi de donació", onCode, icon = Symbol.Code)
        if (!data.campaignsUnavailable) {
            SectionTitle("La propera parada")
            data.campaigns.firstOrNull()?.let { campaign -> LiveCampaignCard(campaign, onDonate) }
                ?: EmptyCard("La propera campanya encara no té data.", "Quan l'organització la publiqui, la trobaràs aquí.")
        }
        Text("La lliga suma els punts per donacions validades i invitacions utilitzades.", color = Muted, fontSize = 11.sp, lineHeight = 17.sp)
    }
}
@Composable internal fun CloudLeague(data: FirebaseSnapshot, onRetry: () -> Unit) {
    var byYear by rememberSaveable { mutableStateOf(false) }
    val mine = data.member
    CloudPage {
        CloudHeading("La competició\nque ens uneix.", "Graus i cursos que comparteixen una mateixa causa.")
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            FilterChip(!byYear,{ byYear = false }, label = { Text("Per graus") })
            FilterChip(byYear,{ byYear = true }, label = { Text("Per cursos") })
        }
        if (data.leagueUnavailable) Panel {
            Text("No es pot carregar la classificació del campus.", color = Muted)
            TextButton(onRetry) { Text("Reintenta") }
        }
        else if (data.league.isEmpty()) EmptyCard("Encara no hi ha resultats.", "Els totals dels equips apareixeran aquí.")
        else if (byYear) {
            InfoLine(Symbol.Info,"Cada equip reuneix tot l’alumnat d’un mateix grau i curs. La classificació suma els seus punts totals.")
            val rows = data.league.sortedWith(compareByDescending<LiveTeam> { it.points }.thenBy { it.yearKey })
            rows.forEachIndexed { index,row ->
                val degree = data.degrees.firstOrNull { it.id == row.degreeId }
                Panel(color = if (row.yearKey == mine?.yearKey) CampusTint else Color.White) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("${index+1}", Modifier.width(30.dp), color = CampusAccent, fontWeight = FontWeight.Bold)
                        Column(Modifier.weight(1f)) { Text(yearLabel(row.year), fontWeight = FontWeight.Bold, fontSize = 14.sp); Text(degree?.name.orEmpty(), color = Muted, fontSize = 11.sp) }
                        Text("${row.points}", fontWeight = FontWeight.Bold, fontSize = 21.sp, color = CampusAccent)
                    }
                }
            }
        } else {
            val totals = data.league.groupBy { it.degreeId }.map { (id,teams) -> (data.degrees.firstOrNull { it.id == id } ?: LiveDegree(id,id,0)) to teams.sumOf { it.points } }
            val completeCensus = totals.all { it.first.enrolled > 0 }
            if (!completeCensus) InfoLine(Symbol.Info,"La classificació ponderada estarà disponible quan l’organització incorpori el cens oficial. De moment es mostren els punts totals.")
            val sorted = if (completeCensus) totals.sortedByDescending { it.second.toDouble()/it.first.enrolled } else totals.sortedBy { it.first.name }
            sorted.forEach { (degree,points) -> Panel(color = if (degree.id == mine?.degreeId) CampusTint else Color.White) {
                Text(degree.name, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("$points punts totals", Modifier.weight(1f), color = Muted, fontSize = 12.sp)
                    Text(if (degree.enrolled > 0) String.format(Locale.forLanguageTag("ca-ES"),"%.2f pts/est.",points.toDouble()/degree.enrolled) else "Cens pendent", fontWeight = FontWeight.Bold, color = CampusAccent, fontSize = 12.sp)
                }
            } }
        }
        Text("La lliga comparteix els punts dels equips. Els noms, correus i historials individuals són privats.", fontSize = 11.sp, color = Muted, lineHeight = 17.sp)
    }
}
@Composable internal fun CloudDonate(data: FirebaseSnapshot, onBook: (LiveCampaign) -> Unit, onCancel: () -> Unit, onCode: () -> Unit,
    invitedCampaign: String? = null, onRetry: () -> Unit) {
    CloudPage {
        CloudHeading("Troba el teu moment.", "Campanyes publicades per l’organització al campus.")
        data.reservation?.let { reservation -> Panel(color = Mint) {
            InfoLine(Symbol.Check,"LA TEVA RESERVA",Green)
            Text(data.campaigns.firstOrNull { it.id == reservation.campaignId }?.title ?: "Campanya del campus", fontWeight = FontWeight.Bold)
            Text("Franja: ${reservation.slot} h", color = Green)
            TextButton(onCancel) { Text("Cancel·la la reserva", color = Green) }
        } }
        if (data.campaignsUnavailable) Panel {
            Text("No es poden consultar les campanyes.", color = Muted)
            TextButton(onRetry) { Text("Reintenta") }
        } else {
            if (data.campaigns.isEmpty()) EmptyCard("Encara no hi ha campanyes publicades.", "Quan l'organització publiqui una campanya, hi trobaràs les dates i les franges disponibles.")
            data.campaigns.sortedByDescending { it.id == invitedCampaign }.forEach {
                if (it.id == invitedCampaign) SectionTitle("Campanya de la invitació")
                LiveCampaignCard(it, { onBook(it) }, data.reservation == null)
            }
        }
        ActionButton("Valida una donació",onCode,icon = Symbol.Code)
    }
}
@Composable private fun LiveCampaignCard(campaign: LiveCampaign, onClick: () -> Unit, enabled: Boolean = true) {
    Panel {
        Text(campaign.title,fontSize = 20.sp,fontWeight = FontWeight.Bold)
        InfoLine(Symbol.Calendar,campusDate(campaign.startAt))
        InfoLine(Symbol.Pin,campaign.location)
        ActionButton(if (enabled) "Tria una franja" else "Ja tens una reserva activa",onClick, enabled = enabled)
    }
}
@Composable internal fun CloudProfile(data: FirebaseSnapshot, onSignOut: () -> Unit, onQr: () -> Unit,
    onShare: (LiveCampaign) -> Unit, onInviteCode: () -> Unit, busy: Boolean, onRetry: () -> Unit) {
    val profile = data.profile!!
    val member = data.member
    CloudPage {
        CloudHeading(profile.name,"${profile.yearLabel} · ${data.degrees.firstOrNull { it.id == profile.degreeId }?.name.orEmpty()}")
        Pill("CORREU VERIFICAT",Mint,Green)
        Text(profile.email,fontSize = 13.sp,color = Muted)
        ActionButton("Mostra el meu QR d’estudiant",onQr,icon = Symbol.Code)
        Panel {
            Text("${member?.points ?: 0} punts solidaris",fontSize = 27.sp,fontWeight = FontWeight.Bold)
            val count = member?.donationCount ?: 0
            Text(if (count == 1) "1 donació validada" else "$count donacions validades",color = Muted,fontSize = 13.sp)
            Text("${member?.referralPoints ?: 0} punts per invitacions",color = Muted,fontSize = 13.sp)
        }
        Panel {
            SectionTitle("Convida algú a donar sang")
            if (data.campaignsUnavailable) {
                Text("No es poden consultar les campanyes.", color = Muted, fontSize = 13.sp)
                TextButton(onRetry, enabled = !busy) { Text("Reintenta") }
            } else if (data.campaigns.isEmpty()) {
                Text("Podràs compartir una invitació quan hi hagi una campanya publicada i vigent.", color = Muted, fontSize = 13.sp)
            } else {
                data.campaigns.forEach { campaign ->
                    Text(campaign.title, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                    ActionButton("Comparteix", { onShare(campaign) }, enabled = !busy, icon = Symbol.Share)
                }
            }
            TextButton(onInviteCode, enabled = !busy) { Text("Tinc un codi d'invitació") }
        }
        SectionTitle("El teu historial")
        if (data.donations.isEmpty()) EmptyCard("Tot comença amb un primer gest.","Encara no tens donacions validades en aquest compte.")
        data.donations.forEach { donation -> Panel {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Donació validada",fontWeight = FontWeight.Bold,fontSize = 14.sp)
                    donation.createdAt?.let { Text(campusDate(it),fontSize = 11.sp,color = Muted) }
                }
                Text("+${donation.points}",color = CampusAccent,fontWeight = FontWeight.Bold,fontSize = 20.sp)
            }
        } }
        Panel(color = Mint) {
            Text("Gràcies per formar-ne part.",fontWeight = FontWeight.Bold,fontSize = 19.sp)
            Text("El teu nom, correu i historial només són accessibles des del teu compte i per l’organització. No publiquem dades de salut a la lliga.",fontSize = 12.sp,color = Green,lineHeight = 18.sp)
        }
        OutlinedButton(onSignOut,Modifier.fillMaxWidth(),shape = RoundedCornerShape(13.dp)) { Text("Tanca la sessió") }
    }
}
@Composable private fun EmptyCard(title: String, description: String) {
    Panel {
        Text(title,fontWeight = FontWeight.Bold,fontSize = 18.sp,lineHeight = 23.sp)
        Text(description,color = Muted,fontSize = 12.sp,lineHeight = 18.sp)
    }
}
internal fun campusDate(timestamp: com.google.firebase.Timestamp): String = timestamp.toDate().toInstant().atZone(ZoneId.of("Europe/Madrid"))
    .format(DateTimeFormatter.ofPattern("d MMM yyyy · HH:mm",Locale.forLanguageTag("ca-ES")))
