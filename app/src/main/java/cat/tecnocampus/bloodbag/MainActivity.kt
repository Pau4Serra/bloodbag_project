package cat.tecnocampus.bloodbag

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cat.tecnocampus.bloodbag.data.LocalStore
import cat.tecnocampus.bloodbag.domain.*
import cat.tecnocampus.bloodbag.ui.*
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale

private const val BST_INFO = "https://www.bancsang.net/ca/donacions/sang/"
private const val BST_BOOK = "https://www.bancsang.net/ca/donacions/sang/on/"

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent { BloodbagTheme { BloodbagApp() } }
    }
}

@Composable private fun BloodbagApp() {
    val context = LocalContext.current
    val store = remember { LocalStore(context) }
    var state by remember { mutableStateOf(store.load()) }
    var page by rememberSaveable { mutableIntStateOf(0) }
    var dialog by rememberSaveable { mutableStateOf<String?>(null) }
    var bookingId by rememberSaveable { mutableStateOf<String?>(null) }
    val snack = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    fun update(value: AppState) { state = value; store.save(value) }
    fun notify(message: String) { scope.launch { snack.showSnackbar(message, duration = SnackbarDuration.Long) } }
    fun open(url: String) {
        try { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
        catch (_: ActivityNotFoundException) { Toast.makeText(context, "Cap navegador disponible per obrir l’enllaç.", Toast.LENGTH_LONG).show() }
    }
    fun share() {
        val profile = state.profile ?: return
        val invitation = "Fem bategar el TecnoCampus! Uneix-te a la classe ${profile.classLabel} de ${profile.degree.shortName} a Bloodbag Project. Prototip de la lliga solidària. Consulta les donacions reals: $BST_BOOK"
        try {
            context.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).apply { type = "text/plain"; putExtra(Intent.EXTRA_TEXT, invitation) }, "Comparteix la lliga"))
            update(state.copy(ambassadorShared = true))
        } catch (_: ActivityNotFoundException) { notify("No hi ha cap aplicació disponible per compartir.") }
    }

    BackHandler(enabled = dialog != null || bookingId != null || page != 0) {
        if (dialog != null) dialog = null else if (bookingId != null) bookingId = null else page = 0
    }
    if (state.profile == null) {
        WelcomeScreen(onDemo = { update(AppState(profile = Profile())) }, onRegister = { profile, first -> update(AppState(profile = profile, firstEverDonation = first)) })
        return
    }
    Scaffold(containerColor = Paper, snackbarHost = { SnackbarHost(snack) },
        topBar = {
            Column(Modifier.background(Paper).windowInsetsPadding(WindowInsets.statusBars)) {
                Row(Modifier.fillMaxWidth().padding(horizontal = 22.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Brand(compact = true); Spacer(Modifier.weight(1f))
                    Box(Modifier.size(48.dp).clip(CircleShape).background(Color.White).border(1.dp, Line, CircleShape).semantics { contentDescription = "Avisos del campus" }.clickable { dialog = "news" }, contentAlignment = Alignment.Center) {
                        Mark(Symbol.Bell, Ink, Modifier.size(20.dp))
                        Box(Modifier.align(Alignment.TopEnd).padding(7.dp).size(6.dp).clip(CircleShape).background(Gold))
                    }
                }
                Row(Modifier.fillMaxWidth().background(Color(0xFFF1EEE7)).padding(horizontal = 22.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(5.dp).clip(CircleShape).background(Gold)); Spacer(Modifier.width(7.dp))
                    Text("PROTOTIP", fontSize = 8.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                    Spacer(Modifier.width(8.dp)); Text("Campanyes i classificacions de demostració", fontSize = 9.sp, color = Muted)
                }
            }
        },
        bottomBar = {
            NavigationBar(containerColor = Color.White, tonalElevation = 0.dp) {
                val labels = listOf("Inici", "Lliga", "Dona", "Perfil")
                val icons = listOf(Symbol.Home, Symbol.Trophy, Symbol.Drop, Symbol.User)
                labels.forEachIndexed { index, label ->
                    NavigationBarItem(selected = page == index, onClick = { page = index },
                        icon = { Mark(icons[index], if (page == index) Red else Muted, Modifier.size(21.dp)) },
                        label = { Text(label, fontSize = 10.sp, fontWeight = if (page == index) FontWeight.Bold else FontWeight.Medium) },
                        colors = NavigationBarItemDefaults.colors(indicatorColor = Blush, selectedTextColor = Red, unselectedTextColor = Muted))
                }
            }
        }
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.TopCenter) {
            when (page) {
                0 -> HomeScreen(state, { page = 1 }, { page = 2 }, { dialog = "redeem" }, { bookingId = campaigns.first().id })
                1 -> LeagueScreen(state, { dialog = "rules" }, ::share)
                2 -> DonateScreen(state, { bookingId = it }, { dialog = "cancel" }, { open(BST_BOOK) }, { open(BST_INFO) }, { dialog = "redeem" })
                3 -> ProfileScreen(state, { dialog = "blood" }, { dialog = "redeem" }, ::share, { dialog = "reset" }, { open(BST_INFO) })
            }
        }
    }

    when (dialog) {
        "redeem" -> RedeemDialog(onDismiss = { dialog = null }) { code ->
            val result = LeagueEngine.redeem(state, code)
            if (result.success) { update(result.state); dialog = null; notify(result.message) }
            result
        }
        "blood" -> BloodDialog(state.bloodGroup, { dialog = null }) { group ->
            val before = state.points
            val next = LeagueEngine.updateBloodGroup(state, group)
            update(next); dialog = null
            notify(if (next.points > before) "Grup desat. +10 punts per completar el perfil!" else "Grup sanguini actualitzat.")
        }
        "rules" -> TextDialog("Cada gest suma", { dialog = null }, listOf(
            "100 punts · Donació validada amb un codi d’un sol ús.",
            "+50 punts · Si és la primera donació de la teva vida.",
            "+15 punts · Cita reservada i assistència validada. Reservar no dona punts.",
            "+10 punts · Completar el grup sanguini, una sola vegada. És opcional i no es publica.",
            "Graus: punts totals dividits entre el nombre d’estudiants matriculats. Classes: punts totals de la classe.",
            "Ambaixadors: es proposen 50 punts quan un company convidat dona i es valida. En aquesta versió només pots compartir la invitació; compartir no suma punts.",
            "Participa al teu ritme. La lliga no marca la freqüència de donació ni determina si pots donar."
        ))
        "news" -> TextDialog("El tauler del campus", { dialog = null }, listOf(
            "Repte de tardor · Exemple de campanya: arribar a 250 donacions al campus.",
            "El bus al TecnoCampus · 26 de novembre. Data fictícia per provar l’app.",
            "Tothom pot formar-ne part · Si no pots donar, ajuda’ns a fer córrer la veu.",
            "Aquests avisos són locals. La primera versió encara no rep notificacions del BST."
        ))
        "cancel" -> AlertDialog(onDismissRequest = { dialog = null }, title = { Text("Cancel·lar la reserva?") },
            text = { Text("S’eliminarà la reserva de demostració. Podràs triar una altra franja.") },
            confirmButton = { TextButton({ update(state.copy(reservation = null)); dialog = null; notify("Reserva de prova cancel·lada.") }) { Text("Cancel·la la reserva") } },
            dismissButton = { TextButton({ dialog = null }) { Text("Conserva-la") } })
        "reset" -> AlertDialog(onDismissRequest = { dialog = null }, title = { Text("Reiniciar la demostració?") },
            text = { Text("S’esborraran el perfil local, els punts i les reserves d’aquest dispositiu.") },
            confirmButton = { TextButton({ update(AppState()); dialog = null; page = 0 }) { Text("Reinicia") } },
            dismissButton = { TextButton({ dialog = null }) { Text("Torna") } })
    }
    bookingId?.let { id ->
        val campaign = campaigns.first { it.id == id }
        BookingDialog(campaign, state.reservation != null, { bookingId = null }) { slot ->
            val result = LeagueEngine.reserve(state, campaign.id, slot)
            if (result.success) { update(result.state); bookingId = null }
            notify(result.message)
        }
    }
}

@Composable private fun ScreenContent(content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.widthIn(max = 600.dp).fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 22.dp).padding(top = 22.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp), content = content)
}

@Composable private fun HomeScreen(state: AppState, onLeague: () -> Unit, onDonate: () -> Unit, onRedeem: () -> Unit, onBook: () -> Unit) {
    val profile = state.profile!!
    val rankings = LeagueEngine.ranking(state, true)
    val position = rankings.indexOfFirst { it.isMine } + 1
    ScreenContent {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Hola, ${profile.name.substringBefore(' ')}!", fontSize = 27.sp, fontWeight = FontWeight.Bold, letterSpacing = (-1).sp)
                Text("Avui també pots marcar la diferència.", color = Muted, fontSize = 12.sp)
            }
            Pill("TARDOR ’26", Color(0xFFF5EDDA), Color(0xFF795700))
        }
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(Burgundy).padding(20.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(5.dp).clip(CircleShape).background(Color(0xFFE9B83C))); Spacer(Modifier.width(7.dp))
                Text("LA LLIGA QUE DONA VIDA", color = Color(0xFFE9C990), fontSize = 9.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.5.sp)
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("El teu grau.\nUna mateixa\ncausa.", color = Color.White, fontSize = 32.sp, fontWeight = FontWeight.ExtraBold, lineHeight = 35.sp, letterSpacing = (-1.3).sp)
                    Spacer(Modifier.height(10.dp))
                    Text("Dona sang. Suma al teu equip.", color = Color(0xFFE8CDD4), fontSize = 11.sp)
                }
                HeroArt(Modifier.width(122.dp).height(145.dp))
            }
            Button(onDonate, Modifier.fillMaxWidth().heightIn(min = 48.dp), shape = RoundedCornerShape(13.dp), colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Burgundy)) {
                Text("Vull formar-ne part", Modifier.weight(1f), fontSize = 13.sp, fontWeight = FontWeight.Bold); Mark(Symbol.Arrow, Burgundy, Modifier.size(19.dp))
            }
        }
        Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom) {
                Text("Un campus, un gran objectiu", Modifier.weight(1f), fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
                Text("${186 + state.donations.size}", fontSize = 19.sp, fontWeight = FontWeight.Bold, color = Red)
                Text(" / 250", fontSize = 11.sp, color = Muted)
            }
            LinearProgressIndicator(progress = { ((186 + state.donations.size) / 250f).coerceAtMost(1f) }, modifier = Modifier.fillMaxWidth().height(7.dp).clip(CircleShape), color = Red, trackColor = Line, drawStopIndicator = {})
            Text("Donacions de mostra · Cada gest ens acosta a la meta.", color = Muted, fontSize = 10.sp)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            StatCard("ELS TEUS PUNTS", "${state.points}", "Petits gestos, gran impacte", Symbol.Drop, Red, Modifier.weight(1f))
            StatCard("LA TEVA CLASSE", "${position}a", "${profile.classLabel} · ${profile.degree.shortName}", Symbol.Trophy, Gold, Modifier.weight(1f))
        }
        Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Blush).clickable(onClick = onRedeem).padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Mark(Symbol.Code, Red, Modifier.size(27.dp)); Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text("Ja has fet el teu gest?", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Burgundy)
                Text("Valida el teu codi de donació", fontSize = 11.sp, color = Red)
            }
            Mark(Symbol.Arrow, Red, Modifier.size(19.dp))
        }
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            SectionTitle("El pols de la lliga", "Veure lliga", onLeague)
            Panel {
                LeagueEngine.ranking(state, false).take(3).forEachIndexed { index, entry ->
                    RankingRow(index + 1, entry, false)
                    if (index < 2) HorizontalDivider(color = Line)
                }
            }
        }
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            SectionTitle("La propera parada", "Totes", onDonate)
            CampaignCard(campaigns.first(), state, onBook)
        }
        Footer()
    }
}

@Composable private fun StatCard(label: String, value: String, note: String, symbol: Symbol, accent: Color, modifier: Modifier) {
    Panel(modifier) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(label, Modifier.weight(1f), fontSize = 8.sp, fontWeight = FontWeight.Bold, color = Muted, letterSpacing = .6.sp)
            Mark(symbol, accent, Modifier.size(17.dp))
        }
        Text(value, fontSize = 35.sp, lineHeight = 36.sp, fontWeight = FontWeight.Bold, letterSpacing = (-1).sp)
        Text(note, color = Muted, fontSize = 10.sp, lineHeight = 14.sp)
    }
}

@Composable private fun LeagueScreen(state: AppState, onRules: () -> Unit, onShare: () -> Unit) {
    var byClass by rememberSaveable { mutableStateOf(false) }
    val rows = LeagueEngine.ranking(state, byClass)
    val mine = rows.first { it.isMine }
    val place = rows.indexOf(mine) + 1
    ScreenContent {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Pill("LLIGA SOLIDÀRIA · TARDOR 2026", Color(0xFFF5EDDA), Color(0xFF795700))
            Text("La competició\nque ens uneix.", fontSize = 32.sp, fontWeight = FontWeight.ExtraBold, lineHeight = 35.sp, letterSpacing = (-1).sp)
            Text("Diferents equips. Les mateixes ganes d’ajudar.", color = Muted, fontSize = 12.sp)
        }
        Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(Color(0xFFF0EDE7)).padding(4.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            listOf("Per graus", "Per classes").forEachIndexed { index, label ->
                val selected = byClass == (index == 1)
                Box(Modifier.weight(1f).clip(RoundedCornerShape(11.dp)).background(if (selected) Color.White else Color.Transparent).clickable { byClass = index == 1 }.padding(13.dp), contentAlignment = Alignment.Center) {
                    Text(label, color = if (selected) Red else Muted, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
        Panel(color = Burgundy) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(50.dp).clip(RoundedCornerShape(14.dp)).background(Color.White.copy(alpha = .1f)), contentAlignment = Alignment.Center) { Mark(Symbol.Trophy, Color(0xFFE9B83C), Modifier.size(27.dp)) }
                Spacer(Modifier.width(13.dp))
                Column(Modifier.weight(1f)) {
                    Text(if (byClass) "LA TEVA CLASSE" else "EL TEU GRAU", color = Color(0xFFE9C990), fontSize = 9.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                    Text(mine.name, color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                    Text(if (byClass) "${mine.points} punts compartits" else "${formatScore(mine.score)} punts / estudiant", color = Color(0xFFE8CDD4), fontSize = 11.sp)
                }
                Text("${place}a", color = Color.White, fontSize = 37.sp, fontWeight = FontWeight.Bold)
            }
        }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("CLASSIFICACIÓ", Modifier.weight(1f), color = Muted, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
            Text(if (byClass) "PUNTS TOTALS" else "PTS / ESTUDIANT", color = Muted, fontSize = 9.sp, fontWeight = FontWeight.Bold)
        }
        Panel {
            rows.forEachIndexed { index, entry ->
                RankingRow(index + 1, entry, byClass)
                if (index < rows.lastIndex) HorizontalDivider(color = Line)
            }
        }
        InfoLine(Symbol.Info, if (byClass) "La classe més solidària suma els punts de tots els seus membres." else "Lliga equilibrada: punts del grau ÷ estudiants matriculats.")
        Text("Les xifres i el cens d’estudiants són exemples ficticis.", fontSize = 10.sp, color = Muted)
        OutlinedButton(onRules, Modifier.fillMaxWidth().heightIn(min = 48.dp), shape = RoundedCornerShape(14.dp)) { Text("Com se sumen els punts?", fontWeight = FontWeight.Bold, fontSize = 13.sp) }
        Panel(color = Color(0xFFF5EDDA)) {
            Text("El teu equip també és fora de l’app.", fontSize = 18.sp, fontWeight = FontWeight.Bold)
            Text("Convida els companys. També pots ajudar si no pots donar sang.", color = Muted, fontSize = 12.sp)
            ActionButton("Convida la teva classe", onShare, color = Ink, icon = Symbol.Share)
        }
        Footer()
    }
}

@Composable private fun RankingRow(position: Int, entry: RankingEntry, byClass: Boolean) {
    Row(Modifier.fillMaxWidth().then(if (entry.isMine) Modifier.clip(RoundedCornerShape(11.dp)).background(Blush).padding(9.dp) else Modifier.padding(vertical = 5.dp)), verticalAlignment = Alignment.CenterVertically) {
        Text(position.toString().padStart(2, '0'), Modifier.width(30.dp), fontSize = 14.sp, fontWeight = FontWeight.Bold, color = if (position == 1) Gold else Muted)
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(entry.name, Modifier.weight(1f, fill = false), fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
                if (entry.isMine) Text("  TU", fontSize = 8.sp, fontWeight = FontWeight.Bold, color = Red)
            }
            Text(entry.subtitle, color = Muted, fontSize = 9.sp)
        }
        Spacer(Modifier.width(8.dp))
        Text(if (byClass) "${entry.points}" else formatScore(entry.score), fontWeight = FontWeight.Bold, fontSize = 16.sp, color = if (entry.isMine) Red else Ink)
    }
}

@Composable private fun DonateScreen(state: AppState, onBook: (String) -> Unit, onCancel: () -> Unit, onRealBooking: () -> Unit, onInfo: () -> Unit, onRedeem: () -> Unit) {
    ScreenContent {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Pill("UN PETIT GEST. MOLTÍSSIMA VIDA.")
            Text("La teva propera\nbona acció.", fontSize = 32.sp, lineHeight = 35.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = (-1).sp)
            Text("Troba un moment. Fes-lo comptar.", color = Muted, fontSize = 12.sp)
        }
        Panel(color = Color(0xFFF5EDDA)) {
            InfoLine(Symbol.Info, "Les dates i les franges d’aquesta pantalla són fictícies.", Ink)
            Text("Les reserves es desen només en aquest dispositiu. Per donar de veritat, consulta els punts i la disponibilitat del Banc de Sang.", color = Muted, fontSize = 12.sp, lineHeight = 18.sp)
            ActionButton("Troba una cita real al BST", onRealBooking, color = Ink)
        }
        state.reservation?.let { reservation ->
            val campaign = campaigns.first { it.id == reservation.campaignId }
            Panel(color = Mint) {
                InfoLine(Symbol.Check, "LA TEVA RESERVA DE PROVA", Green)
                Text(campaign.fullDate, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                InfoLine(Symbol.Calendar, "${reservation.slot} h · ${campaign.place}", Green)
                Text("No és una cita confirmada amb el BST.", fontSize = 11.sp, color = Green)
                TextButton(onCancel, contentPadding = PaddingValues(0.dp)) { Text("Cancel·la la reserva de prova", color = Green, fontSize = 12.sp) }
            }
        }
        SectionTitle("Al teu campus")
        campaigns.forEach { campaign -> CampaignCard(campaign, state, { onBook(campaign.id) }) }
        Panel {
            InfoLine(Symbol.Heart, "LA PRIMERA VEGADA?", Red)
            Text("T’acompanyem en el primer pas.", fontSize = 20.sp, fontWeight = FontWeight.Bold)
            Text("Informa’t sobre el procés i resol els teus dubtes amb el Banc de Sang. L’equip sanitari valorarà si pots donar.", fontSize = 12.sp, lineHeight = 19.sp, color = Muted)
            OutlinedButton(onInfo, Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp)) { Text("Com funciona la donació?", fontSize = 12.sp) }
        }
        ActionButton("Ja tinc un codi de donació", onRedeem, icon = Symbol.Code)
        Footer()
    }
}

@Composable private fun CampaignCard(campaign: Campaign, state: AppState, onBook: () -> Unit) {
    val completed = state.donations.any { it.campaignId == campaign.id }
    val reserved = state.reservation?.campaignId == campaign.id
    Panel {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.width(53.dp).clip(RoundedCornerShape(13.dp)).background(Color(0xFFF5EDDA)).padding(vertical = 9.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(campaign.day, fontSize = 27.sp, fontWeight = FontWeight.Bold, color = Ink)
                Text(campaign.month, fontSize = 9.sp, fontWeight = FontWeight.Bold, color = Color(0xFF795700), letterSpacing = 1.sp)
            }
            Spacer(Modifier.width(13.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("CAMPANYA DE MOSTRA", fontSize = 8.sp, color = Red, fontWeight = FontWeight.Bold, letterSpacing = .7.sp)
                Text(campaign.title, fontSize = 16.sp, fontWeight = FontWeight.Bold, lineHeight = 20.sp)
            }
        }
        InfoLine(Symbol.Pin, campaign.place)
        InfoLine(Symbol.Calendar, campaign.hours)
        if (completed) Pill("Donació demo validada", Mint, Green)
        else ActionButton(if (reserved) "Ja tens una reserva de prova" else "Reserva una franja de prova", onBook, enabled = !reserved, color = if (reserved) Green else Red)
    }
}

@Composable private fun ProfileScreen(state: AppState, onBlood: () -> Unit, onRedeem: () -> Unit, onShare: () -> Unit, onReset: () -> Unit, onInfo: () -> Unit) {
    val profile = state.profile!!
    val lastDate = state.donations.lastOrNull()?.date?.let { LocalDate.parse(it) }
    ScreenContent {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(62.dp).clip(CircleShape).background(Burgundy), contentAlignment = Alignment.Center) {
                Text(profile.name.take(1).uppercase(), color = Color.White, fontSize = 27.sp, fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.width(15.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(profile.name, fontSize = 25.sp, fontWeight = FontWeight.Bold, letterSpacing = (-.6).sp)
                Text("${profile.classLabel} · ${profile.degree.shortName}", color = Muted, fontSize = 12.sp)
                Text(profile.email, color = Muted, fontSize = 10.sp)
            }
        }
        Pill("PERFIL LOCAL · CORREU SENSE VERIFICAR", Color(0xFFF5EDDA), Color(0xFF795700))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            StatCard("PUNTS SOLIDARIS", "${state.points}", "Per al teu equip", Symbol.Trophy, Gold, Modifier.weight(1f))
            StatCard("DONACIONS DEMO", "${state.donations.size}", "Historial de prova", Symbol.Drop, Red, Modifier.weight(1f))
        }
        Panel {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("El teu grup sanguini", fontSize = 16.sp, fontWeight = FontWeight.Bold)
                    Text("Opcional · Només el veus tu", fontSize = 11.sp, color = Muted)
                }
                Pill(state.bloodGroup)
            }
            Text(if (state.bloodRewarded) "Ja has rebut els 10 punts per completar aquesta dada." else "Si el coneixes, completa’l i suma 10 punts. No cal saber-lo per participar.", fontSize = 12.sp, color = Muted, lineHeight = 18.sp)
            OutlinedButton(onBlood, Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp)) { Text("Actualitza el grup sanguini", fontSize = 12.sp) }
        }
        Panel(color = Mint) {
            InfoLine(Symbol.Heart, "AL TEU RITME", Green)
            Text(if (lastDate == null) "La solidaritat no té pressa." else "Gràcies pel teu gest.", fontSize = 21.sp, fontWeight = FontWeight.Bold)
            if (lastDate != null) {
                val next = lastDate.plusMonths(2)
                val days = ChronoUnit.DAYS.between(LocalDate.now(), next).coerceAtLeast(0)
                Text("Última validació demo: ${displayDate(lastDate.toString())}", fontSize = 11.sp, color = Green)
                LinearProgressIndicator(progress = { (1f - days / ChronoUnit.DAYS.between(lastDate, next).toFloat()).coerceIn(0f, 1f) }, modifier = Modifier.fillMaxWidth().height(6.dp).clip(CircleShape), color = Green, trackColor = Color(0xFFD9E8DF), drawStopIndicator = {})
                Text("Referència de 2 mesos: ${displayDate(next.toString())} · $days dies", fontSize = 11.sp, color = Green)
            }
            Text("El BST indica un mínim de 2 mesos entre donacions de sang, amb límits anuals. Aquesta referència no determina si pots donar; consulta sempre l’equip sanitari.", fontSize = 12.sp, lineHeight = 18.sp, color = Green)
            TextButton(onInfo, contentPadding = PaddingValues(0.dp)) { Text("Consulta els criteris del BST →", color = Green, fontSize = 12.sp) }
        }
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            SectionTitle("Els teus assoliments")
            Row(horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                Badge("Primer gest", Symbol.Drop, state.donations.isNotEmpty(), Modifier.weight(1f))
                Badge("En equip", Symbol.Share, state.ambassadorShared, Modifier.weight(1f))
                Badge("250 punts", Symbol.Medal, state.points >= 250, Modifier.weight(1f))
            }
        }
        ActionButton("Valida una donació", onRedeem, icon = Symbol.Code)
        Panel(color = Color(0xFFF5EDDA)) {
            Text("També pots ser ambaixador.", fontSize = 19.sp, fontWeight = FontWeight.Bold)
            Text("La teva veu suma. Comparteix la lliga amb els teus companys, puguis donar o no.", fontSize = 12.sp, color = Muted, lineHeight = 18.sp)
            ActionButton("Comparteix la invitació", onShare, color = Ink, icon = Symbol.Share)
            Text("La verificació de referits i el bonus de 50 punts s’incorporaran amb el servidor.", fontSize = 10.sp, color = Muted)
        }
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            SectionTitle("El teu historial de punts")
            Panel {
                if (state.movements.isEmpty()) {
                    Text("Tot comença amb un primer gest.", fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                    Text("Encara no tens moviments. Prova el codi DEMO-2026 per veure com suma la teva classe.", fontSize = 12.sp, color = Muted, lineHeight = 18.sp)
                }
                state.movements.asReversed().forEachIndexed { index, movement ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(movement.title, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                            Text(displayDate(movement.date), fontSize = 10.sp, color = Muted)
                        }
                        Text("+${movement.points}", color = Red, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    }
                    if (index < state.movements.lastIndex) HorizontalDivider(color = Line)
                }
            }
        }
        Text("Les dades es guarden en aquest dispositiu. Aquest prototip no té connexió amb comptes del TecnoCampus ni amb historials del BST.", fontSize = 11.sp, lineHeight = 17.sp, color = Muted)
        TextButton(onReset, Modifier.fillMaxWidth()) { Text("Reinicia la demostració", fontSize = 12.sp, color = Muted) }
        Footer()
    }
}

@Composable private fun Badge(title: String, symbol: Symbol, unlocked: Boolean, modifier: Modifier) {
    Column(modifier.clip(RoundedCornerShape(18.dp)).background(if (unlocked) Color(0xFFF5EDDA) else Color(0xFFF0EEE9)).padding(horizontal = 6.dp, vertical = 18.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Mark(symbol, if (unlocked) Color(0xFF8D6600) else Color(0xFFAAA69F), Modifier.size(27.dp))
        Text(title, fontSize = 10.sp, color = if (unlocked) Ink else Muted, fontWeight = FontWeight.Bold)
        Text(if (unlocked) "Aconseguit" else "Per descobrir", fontSize = 8.sp, color = Muted)
    }
}

@Composable private fun Footer() {
    Column(Modifier.fillMaxWidth().padding(top = 10.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        HorizontalDivider(color = Line)
        Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
            Text("TecnoCampus", color = Color(0xFF976800), fontWeight = FontWeight.Bold, fontSize = 14.sp)
            Text("  ×  ", color = Muted, fontSize = 14.sp)
            Text("Banc de Sang i Teixits", fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
        }
        Text("Projecte acadèmic · Bloodbag Project · Grup 10", color = Muted, fontSize = 9.sp)
    }
}

private fun formatScore(value: Double) = String.format(Locale.forLanguageTag("ca-ES"), "%.2f", value)
private fun displayDate(iso: String) = runCatching { LocalDate.parse(iso).format(DateTimeFormatter.ofPattern("d MMM yyyy", Locale.forLanguageTag("ca-ES"))) }.getOrDefault(iso)

@Composable private fun TextDialog(title: String, onDismiss: () -> Unit, paragraphs: List<String>) {
    AlertDialog(onDismissRequest = onDismiss, title = { Text(title, fontWeight = FontWeight.Bold) },
        text = { Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(15.dp)) { paragraphs.forEach { Text(it, fontSize = 13.sp, lineHeight = 20.sp) } } },
        confirmButton = { TextButton(onDismiss) { Text("Entesos") } })
}

@Composable private fun RedeemDialog(onDismiss: () -> Unit, onRedeem: (String) -> ActionResult) {
    var code by rememberSaveable { mutableStateOf("") }
    var error by rememberSaveable { mutableStateOf<String?>(null) }
    AlertDialog(onDismissRequest = onDismiss, icon = { Mark(Symbol.Code, Red, Modifier.size(30.dp)) }, title = { Text("Cada donació compta.", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(13.dp)) {
                Text("Introdueix el codi de la teva targeta per sumar punts al teu grau i a la teva classe.", fontSize = 13.sp)
                Pill("VALIDACIÓ DE DEMOSTRACIÓ")
                OutlinedTextField(code, { code = it.take(30); error = null }, label = { Text("Codi de donació") }, singleLine = true, isError = error != null,
                    supportingText = { Text(error ?: "Codi per provar: DEMO-2026") }, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp))
                Text("En la versió final, els codis els emetrà i validarà el personal autoritzat. Aquesta prova no registra una donació real.", fontSize = 11.sp, color = Muted, lineHeight = 17.sp)
            }
        }, confirmButton = { TextButton({ val result = onRedeem(code); if (!result.success) error = result.message }, enabled = code.isNotBlank()) { Text("Valida el codi", fontWeight = FontWeight.Bold) } },
        dismissButton = { TextButton(onDismiss) { Text("Ara no") } })
}

@Composable private fun BookingDialog(campaign: Campaign, hasReservation: Boolean, onDismiss: () -> Unit, onConfirm: (String) -> Unit) {
    var slot by rememberSaveable(campaign.id) { mutableStateOf<String?>(null) }
    AlertDialog(onDismissRequest = onDismiss, title = { Text("Fem lloc al teu gest.", fontWeight = FontWeight.Bold) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Pill("RESERVA DE PROVA")
                Text(campaign.fullDate, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                Text(campaign.place, color = Muted, fontSize = 12.sp)
                if (hasReservation) Text("Ja tens una reserva. Cancel·la-la a la pantalla Dona abans de reservar-ne una altra.", color = Red, fontSize = 12.sp)
                campaign.slots.chunked(3).forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                        row.forEach { time ->
                            Box(Modifier.weight(1f).clip(RoundedCornerShape(10.dp)).background(if (slot == time) Red else Paper).border(1.dp, if (slot == time) Red else Line, RoundedCornerShape(10.dp)).clickable(enabled = !hasReservation) { slot = time }.padding(vertical = 13.dp), contentAlignment = Alignment.Center) {
                                Text(time, color = if (slot == time) Color.White else Ink, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                        repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
                Text("No s’envia cap reserva al BST. Reserva i donació reals sempre a través dels seus canals.", color = Muted, fontSize = 11.sp, lineHeight = 17.sp)
            }
        }, confirmButton = { TextButton({ slot?.let(onConfirm) }, enabled = slot != null && !hasReservation) { Text("Desa la reserva de prova", fontWeight = FontWeight.Bold) } },
        dismissButton = { TextButton(onDismiss) { Text("Torna") } })
}

@Composable private fun BloodDialog(current: String, onDismiss: () -> Unit, onSave: (String) -> Unit) {
    var selected by rememberSaveable { mutableStateOf(current) }
    AlertDialog(onDismissRequest = onDismiss, title = { Text("El teu grup sanguini") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Text("És opcional. Si no el coneixes, deixa «No ho sé». Només es desa localment.", fontSize = 12.sp, color = Muted)
                bloodGroups.forEach { group ->
                    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).clickable { selected = group }.padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        RadioButton(selected == group, { selected = group }); Text(group, fontSize = 14.sp)
                    }
                }
            }
        }, confirmButton = { TextButton({ onSave(selected) }) { Text("Desa") } }, dismissButton = { TextButton(onDismiss) { Text("Torna") } })
}

@Composable private fun WelcomeScreen(onDemo: () -> Unit, onRegister: (Profile, Boolean) -> Unit) {
    var form by rememberSaveable { mutableStateOf(false) }
    BackHandler(form) { form = false }
    Surface(color = Paper, modifier = Modifier.fillMaxSize()) {
        if (form) RegistrationScreen({ form = false }, onRegister)
        else Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing).verticalScroll(rememberScrollState()).padding(28.dp), verticalArrangement = Arrangement.spacedBy(18.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) { Brand(); Spacer(Modifier.weight(1f)); Pill("v0.1", Color(0xFFF5EDDA), Color(0xFF795700)) }
            Box(Modifier.fillMaxWidth().height(190.dp).clip(RoundedCornerShape(30.dp)).background(Burgundy), contentAlignment = Alignment.Center) {
                HeroArt(Modifier.width(182.dp).height(186.dp))
                Text("EL CAMPUS QUE DONA VIDA", Modifier.align(Alignment.BottomCenter).padding(bottom = 17.dp), color = Color(0xFFE9C990), fontSize = 9.sp, letterSpacing = 2.sp, fontWeight = FontWeight.Bold)
            }
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Portes la\nsolidaritat\na la sang.", fontSize = 40.sp, fontWeight = FontWeight.ExtraBold, lineHeight = 42.sp, letterSpacing = (-2).sp)
                Text("El teu grau. La teva classe. Una lliga per fer bategar el TecnoCampus.", fontSize = 14.sp, lineHeight = 21.sp, color = Muted)
            }
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                ActionButton("Explora la demostració", onDemo)
                OutlinedButton({ form = true }, Modifier.fillMaxWidth().heightIn(min = 50.dp), shape = RoundedCornerShape(14.dp)) { Text("Crea el teu perfil local", fontSize = 13.sp, fontWeight = FontWeight.Bold) }
                Text("Primera versió amb dades fictícies. Sense connexió amb comptes institucionals.", Modifier.padding(top = 7.dp), fontSize = 10.sp, lineHeight = 15.sp, color = Muted, textAlign = TextAlign.Center)
            }
            Footer()
        }
    }
}

@Composable private fun RegistrationScreen(onBack: () -> Unit, onRegister: (Profile, Boolean) -> Unit) {
    var name by rememberSaveable { mutableStateOf("") }
    var email by rememberSaveable { mutableStateOf("") }
    var degree by rememberSaveable { mutableStateOf("info") }
    var year by rememberSaveable { mutableStateOf("1") }
    var group by rememberSaveable { mutableStateOf("A") }
    var first by rememberSaveable { mutableStateOf(true) }
    var attempted by rememberSaveable { mutableStateOf(false) }
    val validEmail = LeagueEngine.validInstitutionalEmail(email)
    Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing).imePadding().verticalScroll(rememberScrollState()).padding(24.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        TextButton(onBack, contentPadding = PaddingValues(0.dp)) { Text("← Torna") }
        Brand(compact = true)
        Text("Troba el teu equip.", fontSize = 31.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = (-1).sp)
        Text("Comença amb el teu grau i la teva classe. No cal haver donat sang abans.", color = Muted, fontSize = 13.sp, lineHeight = 20.sp)
        OutlinedTextField(name, { name = it.take(60) }, label = { Text("Nom") }, singleLine = true, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp), isError = attempted && name.isBlank())
        OutlinedTextField(email, { email = it.take(120) }, label = { Text("Correu institucional") }, placeholder = { Text("nom@tecnocampus.cat") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
            modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp), isError = attempted && !validEmail,
            supportingText = { Text(if (attempted && !validEmail) "Utilitza un correu @tecnocampus.cat" else "Es comprova el format; el correu no es verifica.") })
        ChoiceField("Grau", degrees.first { it.id == degree }.name, degrees.map { it.id to it.name }) { degree = it }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(Modifier.weight(1f)) { ChoiceField("Curs", year, (1..4).map { "$it" to "$it" }) { year = it } }
            Box(Modifier.weight(1f)) { ChoiceField("Grup", group, listOf("A" to "A", "B" to "B")) { group = it } }
        }
        Row(Modifier.fillMaxWidth().clickable { first = !first }, verticalAlignment = Alignment.CenterVertically) {
            Checkbox(first, { first = it }); Text("Encara no he donat sang mai", fontSize = 13.sp)
        }
        Text("El perfil i les dades opcionals es desen només en aquest dispositiu. Pots esborrar-ho tot des del perfil. No es crea cap compte oficial.", fontSize = 11.sp, lineHeight = 17.sp, color = Muted)
        ActionButton("Entra a la lliga", {
            attempted = true
            if (name.isNotBlank() && validEmail) onRegister(Profile(name.trim(), email.trim().lowercase(Locale.ROOT), degree, year.toInt(), group), first)
        })
    }
}

@Composable private fun ChoiceField(label: String, value: String, options: List<Pair<String, String>>, onSelect: (String) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    Column {
        Text(label, fontSize = 11.sp, color = Muted, modifier = Modifier.padding(start = 4.dp, bottom = 6.dp))
        Box {
            Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).border(1.dp, Muted, RoundedCornerShape(12.dp)).clickable { expanded = true }.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(value, Modifier.weight(1f), fontSize = 13.sp); Mark(Symbol.Chevron, Muted, Modifier.size(15.dp))
            }
            DropdownMenu(expanded, { expanded = false }) { options.forEach { (id, text) -> DropdownMenuItem(text = { Text(text, fontSize = 13.sp) }, onClick = { onSelect(id); expanded = false }) } }
        }
    }
}
