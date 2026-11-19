package cat.tecnocampus.bloodbag

import androidx.compose.material3.Text
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import cat.tecnocampus.bloodbag.domain.ProfileState
import cat.tecnocampus.bloodbag.domain.ProfileStatus
import cat.tecnocampus.bloodbag.ui.BloodbagTheme
import cat.tecnocampus.bloodbag.ui.ProfileGate
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ProfileGateTest {
    @get:Rule val compose = createComposeRule()

    @Test fun registrationIsNeverShownForLoadingOfflineInvalidOrFailedReads() {
        val state = mutableStateOf(ProfileState())
        compose.setContent { BloodbagTheme { ProfileGate(state.value, {}, {}) { Text("FORMULARI D’ALTA") } } }
        for (status in listOf(ProfileStatus.LOADING, ProfileStatus.WAITING_FOR_SERVER, ProfileStatus.INVALID, ProfileStatus.ERROR)) {
            compose.runOnIdle { state.value = ProfileState(status) }
            compose.onNodeWithText("FORMULARI D’ALTA").assertDoesNotExist()
        }
        compose.runOnIdle { state.value = ProfileState().receive(false, false, false, emptyMap()) }
        compose.onNodeWithText("FORMULARI D’ALTA").assertExists()
    }

    @Test fun emptyCacheThenExistingServerProfileNeverFlashesTheRegistrationForm() {
        val state = mutableStateOf(ProfileState())
        compose.setContent { BloodbagTheme { ProfileGate(state.value, {}, {}) { Text("FORMULARI D’ALTA") } } }
        compose.runOnIdle { state.value = state.value.receive(false, true, false, emptyMap()) }
        compose.onNodeWithText("Comprovem el teu perfil.").assertExists()
        compose.onNodeWithText("FORMULARI D’ALTA").assertDoesNotExist()
        compose.runOnIdle { state.value = state.value.receive(true, false, false,
            mapOf("name" to "Student", "email" to "student@edu.tecnocampus.cat", "degreeId" to "info", "year" to 2L)) }
        compose.onNodeWithText("FORMULARI D’ALTA").assertDoesNotExist()
    }
}
