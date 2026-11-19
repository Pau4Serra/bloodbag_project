package cat.tecnocampus.bloodbag

import android.graphics.Bitmap
import android.Manifest
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.espresso.Espresso.onView
import androidx.test.espresso.Espresso.pressBack
import androidx.test.espresso.assertion.ViewAssertions.matches
import androidx.test.espresso.matcher.ViewMatchers.isDisplayed
import androidx.test.espresso.matcher.ViewMatchers.withText
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.rule.GrantPermissionRule
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

@RunWith(AndroidJUnit4::class)
class DemoFlowTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()
    @get:Rule val cameraPermission: GrantPermissionRule = GrantPermissionRule.grant(Manifest.permission.CAMERA)
    private fun waitFor(text: String) = compose.waitUntil(20000) { compose.onAllNodesWithText(text,substring = true).fetchSemanticsNodes().isNotEmpty() }
    private fun click(text: String, scroll: Boolean = false) { val n = compose.onNodeWithText(text); if(scroll) n.performScrollTo(); n.performClick() }
    private fun capture(name: String) {
        compose.waitForIdle()
        InstrumentationRegistry.getInstrumentation().uiAutomation.waitForIdle(500,5000)
        val bitmap = checkNotNull(InstrumentationRegistry.getInstrumentation().uiAutomation.takeScreenshot())
        File(InstrumentationRegistry.getInstrumentation().targetContext.filesDir,name).outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG,100,it) }
    }
    @Test fun localDemoCanReserveIssueQrScanValidatePersistAndReset() {
        waitFor("Explora la demostració")
        click("Explora la demostració",true)
        click("Admin")
        click("Reinicia tota la demostració",true)
        click("Reinicia la demo")
        waitFor("Hola, Pau!")
        click("Tanca")
        click("Dona")
        compose.onAllNodesWithText("Tria una franja").onFirst().performScrollTo().performClick()
        click("10:00"); click("Desa la reserva")
        waitFor("Reserva fictícia desada."); click("Tanca")
        click("Admin"); click("Validació")
        click("Selecciona un estudiant",true)
        compose.onNodeWithText("Pau Serra",substring = true).performClick()
        click("Selecciona una campanya publicada",true)
        click("El campus que dona vida")
        compose.onNode(isToggleable()).performScrollTo().performClick()
        click("Emet QR personal de donació",true)
        waitFor("Donació autoritzada · 165 punts")
        capture("demo-admin-qr.png")
        click("Simula la lectura com a estudiant",true)
        // The scanner activity is genuinely opened; the demo helper is a separate, explicit path.
        click("Escaneja el QR de donació",true)
        onView(withText("Escaneja un QR de Bloodbag")).check(matches(isDisplayed()))
        pressBack()
        click("Valida")
        waitFor("+165 punts!")
        click("Tanca"); click("Perfil")
        waitFor("165 punts solidaris")
        capture("demo-student-profile.png")
        compose.activityRule.scenario.recreate()
        waitFor("165 punts solidaris")
        click("Lliga"); waitFor("315 punts totals")
        capture("demo-league.png")
        click("Per cursos")
        waitFor("2n curs")
        compose.onAllNodesWithText("2n curs").assertCountEquals(2) // Nursing and Marketing, not A/B splits.
        compose.onAllNodesWithText("Grup A").assertCountEquals(0)
        capture("demo-league-years.png")
        click("Admin")
        click("Reinicia tota la demostració",true); click("Reinicia la demo")
        waitFor("Hola, Pau!")
        click("Tanca"); click("Perfil"); waitFor("0 punts solidaris")
    }
}
