package cat.tecnocampus.bloodbag.data

import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore

internal object FirebaseEnvironment {
    fun app(): FirebaseApp = FirebaseApp.getInstance()
    fun configure(auth: FirebaseAuth, db: FirebaseFirestore) = Unit
}
