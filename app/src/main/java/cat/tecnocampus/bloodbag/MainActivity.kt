package cat.tecnocampus.bloodbag

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cat.tecnocampus.bloodbag.domain.*
import cat.tecnocampus.bloodbag.ui.*
import cat.tecnocampus.bloodbag.data.FirebaseRepository
import java.util.Locale


class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            BloodbagTheme {
                val repository = remember { FirebaseRepository() }
                var connected by rememberSaveable { mutableStateOf(repository.auth.currentUser != null) }
                if (connected) ConnectedApp(repository, onDemo = { connected = false })
                else DemoApp(onCloud = { connected = true })
            }
        }
    }
}

@Composable private fun Footer() {
    Column(Modifier.fillMaxWidth().padding(top = 10.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        HorizontalDivider(color = Line)
        Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
            CampusLogo(Modifier.width(220.dp))
        }
        Text("Una iniciativa de donació de sang al campus", color = Ink, fontSize = 11.sp)
        Text("Projecte acadèmic per al Banc de Sang i Teixits · Grup 10", color = Muted, fontSize = 9.sp, textAlign = TextAlign.Center)
    }
}

@Composable internal fun WelcomeScreen(onDemo: () -> Unit, onRegister: (Profile, Boolean) -> Unit, onCloud: () -> Unit) {
    var form by rememberSaveable { mutableStateOf(false) }
    BackHandler(form) { form = false }
    Surface(color = Color.White, modifier = Modifier.fillMaxSize()) {
        if (form) RegistrationScreen({ form = false }, onRegister)
        else Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing).verticalScroll(rememberScrollState()).padding(24.dp), verticalArrangement = Arrangement.spacedBy(24.dp)) {
            CampusLogo(Modifier.width(250.dp))
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(CampusBlack)) {
                Box(Modifier.fillMaxWidth().height(4.dp).background(CampusGold))
                Column(Modifier.padding(22.dp), verticalArrangement = Arrangement.spacedBy(18.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Mark(Symbol.Drop, CampusGold, Modifier.size(20.dp))
                        Text("BLOODBAG PROJECT", color = Color.White, fontSize = 11.sp, letterSpacing = 1.4.sp, fontWeight = FontWeight.Medium)
                    }
                    HeroMessage("Portes la\nsolidaritat\na la sang.")
                    Text("EL CAMPUS QUE DONA VIDA", color = CampusGold, fontSize = 9.sp, letterSpacing = 1.4.sp, fontWeight = FontWeight.Medium)
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("El teu grau. La teva classe.\nUna mateixa causa.", fontSize = 25.sp, lineHeight = 30.sp, fontWeight = FontWeight.Medium, letterSpacing = (-.5).sp)
                Text("Dona sang i suma al teu equip. Fem del TecnoCampus una comunitat encara més solidària.", fontSize = 14.sp, lineHeight = 21.sp, color = Muted)
            }
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                ActionButton("Entra amb el teu compte", onCloud)
                OutlinedButton(onDemo, Modifier.fillMaxWidth().heightIn(min = 50.dp), shape = RoundedCornerShape(8.dp), colors = ButtonDefaults.outlinedButtonColors(contentColor = Ink)) {
                    Text("Explora la demostració", Modifier.weight(1f), fontSize = 13.sp, fontWeight = FontWeight.Medium)
                    Mark(Symbol.Arrow, Ink, Modifier.size(18.dp))
                }
                TextButton({ form = true }, Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text("Crea el teu perfil local", fontSize = 12.sp) }
                Text("La demo és independent del compte real. No en traspassa les dades ni els punts.", Modifier.padding(top = 7.dp), fontSize = 10.sp, lineHeight = 15.sp, color = Muted, textAlign = TextAlign.Center)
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
    var attempted by rememberSaveable { mutableStateOf(false) }
    val validEmail = LeagueEngine.validInstitutionalEmail(email)
    Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing).imePadding().verticalScroll(rememberScrollState()).padding(24.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        TextButton(onBack, contentPadding = PaddingValues(0.dp)) { Text("← Torna") }
        Brand(compact = true)
        Text("Troba el teu equip.", fontSize = 31.sp, fontWeight = FontWeight.Light, letterSpacing = (-1).sp)
        Text("Comença amb el teu grau i la teva classe. No cal haver donat sang abans.", color = Muted, fontSize = 13.sp, lineHeight = 20.sp)
        OutlinedTextField(name, { name = it.take(60) }, label = { Text("Nom") }, singleLine = true, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp), isError = attempted && name.isBlank())
        OutlinedTextField(email, { email = it.take(120) }, label = { Text("Correu institucional") }, placeholder = { Text("nom@edu.tecnocampus.cat") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
            modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp), isError = attempted && !validEmail,
            supportingText = { Text(if (attempted && !validEmail) "Utilitza un correu @edu.tecnocampus.cat o @tecnocampus.cat" else "Es comprova el format; el correu no es verifica a la demo.") })
        ChoiceField("Grau", degrees.first { it.id == degree }.name, degrees.map { it.id to it.name }) { degree = it }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(Modifier.weight(1f)) { ChoiceField("Curs", year, (1..4).map { "$it" to "$it" }) { year = it } }
            Box(Modifier.weight(1f)) { ChoiceField("Grup", group, listOf("A" to "A", "B" to "B")) { group = it } }
        }
        Text("El perfil i les dades opcionals es desen només en aquest dispositiu. Pots esborrar-ho tot des del perfil. No es crea cap compte oficial.", fontSize = 11.sp, lineHeight = 17.sp, color = Muted)
        ActionButton("Entra a la lliga", {
            attempted = true
            if (name.isNotBlank() && validEmail) onRegister(Profile(name.trim(), email.trim().lowercase(Locale.ROOT), degree, year.toInt(), group), true)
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
