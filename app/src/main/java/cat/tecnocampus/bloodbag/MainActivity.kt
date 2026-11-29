package cat.tecnocampus.bloodbag

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import cat.tecnocampus.bloodbag.data.FirebaseRepository
import cat.tecnocampus.bloodbag.domain.InvitationLinks
import cat.tecnocampus.bloodbag.ui.BloodbagTheme
import cat.tecnocampus.bloodbag.ui.ConnectedApp

class MainActivity : ComponentActivity() {
    private val invitation = mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        invitation.value = if (savedInstanceState == null) invitationFrom(intent) else savedInstanceState.getString("invitation")
        enableEdgeToEdge()
        setContent {
            BloodbagTheme {
                val repository = remember { FirebaseRepository() }
                ConnectedApp(repository, invitation.value) { usedCode ->
                    if (invitation.value == usedCode) invitation.value = null
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        invitationFrom(intent)?.let { invitation.value = it }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putString("invitation", invitation.value)
        super.onSaveInstanceState(outState)
    }

    private fun invitationFrom(intent: Intent): String? =
        intent.dataString?.takeIf { intent.action == Intent.ACTION_VIEW }?.let {
            InvitationLinks.parseLaunchUrl(it, BuildConfig.INVITATION_ORIGIN)
        }
}
