package cat.tecnocampus.bloodbag

import android.graphics.Bitmap
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.SemanticsActions
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import java.time.Instant

/** End-to-end SDK + UI test; both services must point at local demo-bloodbag emulators. */
@RunWith(AndroidJUnit4::class)
class FirebaseIntegrationTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()
    private val email = "prova-${System.currentTimeMillis()}@edu.tecnocampus.cat"
    private val password = "LocalOnlyPass!2026"
    private val code = "0123456789ABCDEF0123456789ABCDEF"

    private fun local(port: Int, path: String, body: JSONObject, method: String = "POST"): JSONObject {
        // No configurable host or production URL: this helper cannot touch the real project.
        val connection = URL("http://10.0.2.2:$port/$path").openConnection() as HttpURLConnection
        connection.requestMethod = method
        connection.setRequestProperty("Content-Type", "application/json")
        connection.setRequestProperty("Authorization", "Bearer owner")
        connection.doOutput = method != "DELETE"
        connection.connectTimeout = 10000; connection.readTimeout = 10000
        if (method != "DELETE") connection.outputStream.use { it.write(body.toString().toByteArray()) }
        val status = connection.responseCode
        val result = (if (status in 200..299) connection.inputStream else connection.errorStream).bufferedReader().use { it.readText() }
        check(status in 200..299) { "Local emulator HTTP $status: $result" }
        return JSONObject(result.ifBlank { "{}" })
    }
    private fun writeDocument(path: String, fields: JSONObject) = JSONObject().put("update", JSONObject()
        .put("name", "projects/demo-bloodbag/databases/(default)/documents/$path").put("fields", fields))
    private fun string(value: String) = JSONObject().put("stringValue",value)
    private fun number(value: Int) = JSONObject().put("integerValue",value.toString())
    private fun timestamp(value: Instant) = JSONObject().put("timestampValue",value.toString())
    private fun waitForText(text: String, substring: Boolean = false) {
        try { compose.waitUntil(20000) { compose.onAllNodesWithText(text, substring = substring).fetchSemanticsNodes().isNotEmpty() } }
        catch (error: ComposeTimeoutException) { throw AssertionError("Missing '$text' in emulator UI:\n${compose.onRoot().printToString()}", error) }
    }
    private fun click(text: String, scroll: Boolean = false) {
        compose.waitForIdle()
        val node=compose.onNodeWithText(text)
        if (scroll) node.performScrollTo()
        node.assertIsEnabled()
        // Use the same accessibility click action without racing Android's IME/inset animations.
        node.performSemanticsAction(SemanticsActions.OnClick) { it() }
    }
    private fun screenshot(name: String) {
        val file=File(InstrumentationRegistry.getInstrumentation().targetContext.filesDir,name)
        compose.waitForIdle()
        InstrumentationRegistry.getInstrumentation().uiAutomation.waitForIdle(500,5000)
        val bitmap = checkNotNull(InstrumentationRegistry.getInstrumentation().uiAutomation.takeScreenshot())
        file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG,100,it) }
    }
    @Test fun verifiedAccountCreatesProfileReservesRedeemsAndSurvivesRecreation() {
        assumeTrue("Run the isolated integration variant; never test against production.", BuildConfig.BUILD_TYPE == "integration")
        FirebaseAuth.getInstance(FirebaseApp.getInstance("bloodbag-emulator")).signOut()
        local(9099,"emulator/v1/projects/demo-bloodbag/accounts",JSONObject(),"DELETE")
        local(8080,"emulator/v1/projects/demo-bloodbag/databases/(default)/documents",JSONObject(),"DELETE")
        val created=local(9099,"identitytoolkit.googleapis.com/v1/accounts:signUp?key=fake-api-key",JSONObject()
            .put("email",email).put("password",password).put("returnSecureToken",true))
        val uid=created.getString("localId")
        val hash=MessageDigest.getInstance("SHA-256").digest(code.toByteArray()).joinToString("") { "%02x".format(it) }
        val now=Instant.now()
        val campaign=JSONObject().put("title",string("Campanya del test local")).put("location",string("Campus · prova local"))
            .put("published",JSONObject().put("booleanValue",true)).put("startAt",timestamp(now.plusSeconds(3600)))
            .put("endAt",timestamp(now.plusSeconds(86400))).put("slots",JSONObject().put("arrayValue",JSONObject().put("values",JSONArray().put(string("10:00")).put(string("10:30")))))
        val writes=JSONArray()
            .put(writeDocument("degrees/info",JSONObject().put("name",string("Enginyeria Informàtica")).put("enrolled",number(360))))
            .put(writeDocument("campaigns/native-test",campaign))
            .put(writeDocument("donationCodes/$hash",JSONObject().put("uid",string(uid)).put("campaignId",string("native-test")).put("points",number(165)).put("status",string("issued")).put("expiresAt",timestamp(now.plusSeconds(86400)))))
        local(8080,"v1/projects/demo-bloodbag/databases/(default)/documents:commit",JSONObject().put("writes",writes))
        compose.waitUntil(20000) {
            listOf("Entra amb el teu compte", "Connecta’t", "Torna al teu equip.").any { compose.onAllNodesWithText(it).fetchSemanticsNodes().isNotEmpty() }
        }
        if (compose.onAllNodesWithText("Entra amb el teu compte").fetchSemanticsNodes().isNotEmpty()) click("Entra amb el teu compte",scroll=true)
        else if (compose.onAllNodesWithText("Connecta’t").fetchSemanticsNodes().isNotEmpty()) click("Connecta’t")
        waitForText("Torna al teu equip.")
        compose.onNodeWithContentDescription("Banc de Sang i Teixits").assertIsDisplayed()
        compose.onAllNodesWithText("Demo", substring = true).assertCountEquals(0)
        screenshot("firebase-login.png")
        compose.onNodeWithTag("cloud-email").performTextReplacement(email)
        compose.onNodeWithTag("cloud-email").assertTextContains(email)
        compose.onNodeWithTag("cloud-password").performTextReplacement(password)
        click("Entra",scroll=true)
        waitForText("Verifica el teu correu.")
        local(9099,"identitytoolkit.googleapis.com/v1/accounts:update?key=fake-api-key",JSONObject().put("localId",uid).put("emailVerified",true).put("targetProjectId","demo-bloodbag"))
        click("Ja he verificat el correu",scroll=true)
        waitForText("Troba el teu equip.")
        compose.onAllNodesWithText("Grup",substring = false).assertCountEquals(0)
        compose.onNodeWithText("1r curs").assertExists()
        compose.onNodeWithTag("cloud-profile-name").performTextInput("Prova")
        compose.waitUntil(20000) { compose.onAllNodesWithText("Enginyeria Informàtica").fetchSemanticsNodes().isNotEmpty() }
        click("Uneix-me a la lliga",scroll=true)
        waitForText("Hola, Prova!")
        click("Dona")
        waitForText("Campanya del test local")
        click("Tria una franja",scroll=true)
        click("10:00")
        click("Desa la reserva")
        waitForText("LA TEVA RESERVA")
        click("Valida una donació",scroll=true)
        compose.onNodeWithTag("cloud-code").performScrollTo().performTextInput(code)
        click("Valida")
        waitForText("+165 punts!",substring=true)
        click("Perfil")
        waitForText("165 punts solidaris")
        screenshot("firebase-profile.png")
        compose.activityRule.scenario.recreate()
        waitForText("165 punts solidaris")
        compose.onNodeWithText("bloodbag").assertIsDisplayed()
        click("Lliga")
        waitForText("0,46 pts/est.")
        screenshot("firebase-league.png")
        click("Per cursos")
        waitForText("1r curs")
        compose.onAllNodesWithText("1r curs").assertCountEquals(1)
        compose.onNodeWithText("165").assertExists()
        screenshot("firebase-league-years.png")
        click("Dona")
        click("Valida una donació",scroll=true)
        compose.onNodeWithTag("cloud-code").performScrollTo().performTextInput(code)
        click("Valida")
        waitForText("Codi no vàlid o ja utilitzat.")
        click("Torna")
        click("Perfil")
        waitForText("165 punts solidaris")
        click("Tanca la sessió",scroll=true)
        waitForText("Torna al teu equip.")
        check(FirebaseAuth.getInstance(FirebaseApp.getInstance("bloodbag-emulator")).currentUser == null)
        // A separate, verified Gmail identity has a server-issued role only in the emulator.
        val adminEmail = "organitzacio.prova@gmail.com"
        val organizer = local(9099,"identitytoolkit.googleapis.com/v1/accounts:signUp?key=fake-api-key",JSONObject()
            .put("email",adminEmail).put("password",password).put("returnSecureToken",true))
        local(9099,"identitytoolkit.googleapis.com/v1/accounts:update?key=fake-api-key",JSONObject()
            .put("localId",organizer.getString("localId")).put("emailVerified",true).put("customAttributes",JSONObject().put("admin",true).toString()).put("targetProjectId","demo-bloodbag"))
        compose.onNodeWithTag("cloud-email").performTextClearance()
        compose.onNodeWithTag("cloud-email").performTextInput(adminEmail)
        compose.onNodeWithTag("cloud-password").performTextInput(password)
        click("Entra",true)
        waitForText("Organitzem el nostre impacte.")
        screenshot("firebase-admin.png")
        click("Campanyes"); click("Crea una campanya",true)
        compose.onNodeWithTag("admin-campaign-title").performTextInput("Campanya creada des de l’app")
        compose.onNode(isToggleable()).performScrollTo().performSemanticsAction(SemanticsActions.OnClick) { it() }
        compose.onNode(isToggleable()).assertIsOn()
        click("Desa la campanya")
        waitForText("Campanya desada.")
        waitForText("Campanya creada des de l’app")
        click("Validació")
        click("Selecciona un estudiant",true); compose.onNodeWithText("Prova ·",substring = true).performClick()
        click("Selecciona una campanya publicada",true); click("Campanya creada des de l’app")
        compose.onNode(isToggleable()).performScrollTo().performClick()
        click("Emet QR personal de donació",true)
        waitForText("Donació autoritzada · 100 punts")
        val issuedCode = compose.onNodeWithTag("issued-qr-code").fetchSemanticsNode().config[SemanticsProperties.Text].first().text
        check(issuedCode.matches(Regex("^[A-F0-9]{32}$")))
        screenshot("firebase-issued-qr.png")
        click("Tanca")
        click("Tanca la sessió d’administració",true)
        waitForText("Torna al teu equip.")
        compose.onNodeWithTag("cloud-email").performTextInput(email)
        compose.onNodeWithTag("cloud-password").performTextInput(password)
        click("Entra",true); waitForText("Hola, Prova!")
        click("Dona"); click("Valida una donació",true)
        compose.onNodeWithTag("cloud-code").performScrollTo().performTextInput(cat.tecnocampus.bloodbag.domain.QrTokens.donation(issuedCode))
        click("Valida"); waitForText("+100 punts!",true)
        click("Perfil"); waitForText("265 punts solidaris")
        screenshot("firebase-two-donations.png")
        click("Tanca la sessió",true); waitForText("Torna al teu equip.")
    }
}
