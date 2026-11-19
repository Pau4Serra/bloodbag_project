package cat.tecnocampus.bloodbag

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.remember
import cat.tecnocampus.bloodbag.data.FirebaseRepository
import cat.tecnocampus.bloodbag.ui.BloodbagTheme
import cat.tecnocampus.bloodbag.ui.ConnectedApp

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            BloodbagTheme {
                val repository = remember { FirebaseRepository() }
                ConnectedApp(repository)
            }
        }
    }
}
