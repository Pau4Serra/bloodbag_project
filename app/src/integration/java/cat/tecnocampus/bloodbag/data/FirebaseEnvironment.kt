package cat.tecnocampus.bloodbag.data

import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore

/** Compiled only into the separate integration-test application. */
internal object FirebaseEnvironment {
    fun app(): FirebaseApp {
        val default = FirebaseApp.getInstance()
        return FirebaseApp.getApps(default.applicationContext).firstOrNull { it.name == "bloodbag-emulator" }
            ?: FirebaseApp.initializeApp(default.applicationContext, FirebaseOptions.Builder()
                .setProjectId("demo-bloodbag")
                .setApplicationId(default.options.applicationId)
                .setApiKey("fake-api-key").build(), "bloodbag-emulator")
    }

    fun configure(auth: FirebaseAuth, db: FirebaseFirestore) {
        auth.useEmulator("10.0.2.2", 9099)
        db.useEmulator("10.0.2.2", 8080)
    }

}
