package cat.tecnocampus.bloodbag

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.lifecycle.Lifecycle
import androidx.test.ext.junit.runners.AndroidJUnit4
import cat.tecnocampus.bloodbag.data.FirebaseRepository
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.tasks.await
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.net.HttpURLConnection
import java.net.URL
import java.time.Instant

/** These fixtures can only reach the local emulator through the isolated integration APK. */
@RunWith(AndroidJUnit4::class)
class SessionRecoveryTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()
    private val email = "session-${System.nanoTime()}@edu.tecnocampus.cat"
    private val password = "SessionOnlyPass!2026"
    private val auth get() = FirebaseAuth.getInstance(FirebaseApp.getInstance("bloodbag-emulator"))
    private val db get() = FirebaseFirestore.getInstance(FirebaseApp.getInstance("bloodbag-emulator"))
    private val store = "v1/projects/demo-bloodbag/databases/(default)/documents"

    private fun local(port: Int, path: String, body: JSONObject? = null): JSONObject {
        check(BuildConfig.BUILD_TYPE == "integration")
        val connection = URL("http://10.0.2.2:$port/$path").openConnection() as HttpURLConnection
        connection.requestMethod = if (body == null) "GET" else "POST"
        connection.setRequestProperty("Content-Type", "application/json")
        connection.setRequestProperty("Authorization", "Bearer owner")
        connection.connectTimeout = 10000; connection.readTimeout = 10000
        if (body != null) {
            connection.doOutput = true
            connection.outputStream.use { it.write(body.toString().toByteArray()) }
        }
        val status = connection.responseCode
        val content = (if (status in 200..299) connection.inputStream else connection.errorStream).bufferedReader().use { it.readText() }
        check(status in 200..299) { "Local fixture HTTP $status" }
        return JSONObject(content.ifBlank { "{}" })
    }
    private fun string(value: String) = JSONObject().put("stringValue", value)
    private fun number(value: Int) = JSONObject().put("integerValue", value.toString())
    private fun write(path: String, fields: JSONObject) = JSONObject().put("update", JSONObject()
        .put("name", "projects/demo-bloodbag/databases/(default)/documents/$path").put("fields", fields))
    private fun seed(profile: Boolean = true, valid: Boolean = true): String {
        val account = local(9099, "identitytoolkit.googleapis.com/v1/accounts:signUp?key=fake-api-key",
            JSONObject().put("email", email).put("password", password).put("returnSecureToken", true))
        val uid = account.getString("localId")
        local(9099, "identitytoolkit.googleapis.com/v1/accounts:update?key=fake-api-key",
            JSONObject().put("localId", uid).put("emailVerified", true).put("targetProjectId", "demo-bloodbag"))
        val fields = profileFields(valid)
        val writes = JSONArray().put(write("degrees/info", JSONObject().put("name", string("Enginyeria Informàtica")).put("enrolled", number(360))))
            .put(write("members/$uid", JSONObject().put("degreeId", string("info")).put("year", number(2)).put("yearKey", string("info-2"))
                .put("points", number(230)).put("donationCount", number(2)).put("lastClaimId", string("a".repeat(64)))
                .put("updatedAt", JSONObject().put("timestampValue", Instant.now().toString()))))
        if (profile) writes.put(write("profiles/$uid", fields))
        local(8080, "$store:commit", JSONObject().put("writes", writes))
        return uid
    }
    private fun profileFields(valid: Boolean): JSONObject = JSONObject().put("name", string("Persistent"))
        .put("email", string(email)).put("degreeId", string("info")).put("yearKey", string("info-2"))
        .put("createdAt", JSONObject().put("timestampValue", "2026-11-01T10:00:00Z"))
        .apply { if (valid) put("year", number(2)) }
    private fun waitFor(text: String) {
        try { compose.waitUntil(20000) { compose.onAllNodesWithText(text, substring = true).fetchSemanticsNodes().isNotEmpty() } }
        catch (error: ComposeTimeoutException) { throw AssertionError("Missing '$text' in emulator UI:\n${compose.onRoot().printToString()}", error) }
    }
    private fun noRegistration() {
        compose.onAllNodesWithTag("cloud-profile-name").assertCountEquals(0)
        compose.onAllNodesWithText("Uneix-me a la lliga").assertCountEquals(0)
    }
    @Before fun isolate() {
        assumeTrue(BuildConfig.BUILD_TYPE == "integration")
        runBlocking { db.enableNetwork().await() }
        auth.signOut()
        waitFor("Torna al teu equip.")
    }

    @Test fun coldOfflineCacheTokenRefreshAndRecreationNeverReopenRegistrationOrResetPoints() {
        val uid = seed()
        try {
            runBlocking {
                db.disableNetwork().await()
                FirebaseRepository().signIn(email, password)
            }
            waitFor("Comprovem el teu perfil.")
            noRegistration()
            assertEquals(uid, auth.currentUser!!.uid)
            runBlocking { db.enableNetwork().await() }
            waitFor("Hola, Persistent!")
            compose.onNodeWithText("Perfil").performClick()
            waitFor("230 punts solidaris")
            noRegistration()
            runBlocking { auth.currentUser!!.getIdToken(true).await() }
            compose.activityRule.scenario.recreate()
            waitFor("230 punts solidaris")
            noRegistration()
            compose.activityRule.scenario.moveToState(Lifecycle.State.CREATED)
            compose.activityRule.scenario.moveToState(Lifecycle.State.RESUMED)
            waitFor("230 punts solidaris")
            noRegistration()
            assertEquals(uid, auth.currentUser!!.uid)
            val persisted = local(8080, "$store/members/$uid").getJSONObject("fields")
            assertEquals("230", persisted.getJSONObject("points").getString("integerValue"))
            assertEquals("2", persisted.getJSONObject("donationCount").getString("integerValue"))
        } finally {
            runBlocking { db.enableNetwork().await() }
            auth.signOut()
        }
    }

    @Test fun malformedExistingProfileRequiresRepairNotRegistration() {
        val uid = seed(valid = false)
        try {
            runBlocking { FirebaseRepository().signIn(email, password) }
            waitFor("El teu perfil necessita revisió.")
            noRegistration()
            compose.activityRule.scenario.recreate()
            waitFor("El teu perfil necessita revisió.")
            noRegistration()
            local(8080, "$store:commit", JSONObject().put("writes", JSONArray().put(write("profiles/$uid", profileFields(true)))))
            waitFor("Hola, Persistent!")
            compose.onNodeWithText("Perfil").performClick()
            waitFor("230 punts solidaris")
            noRegistration()
        } finally { auth.signOut() }
    }

    @Test fun missingProfileWithExistingMembershipCannotOverwriteTheBalance() {
        val uid = seed(profile = false)
        try {
            runBlocking { FirebaseRepository().signIn(email, password) }
            waitFor("Troba el teu equip.")
            compose.onNodeWithTag("cloud-profile-name").performTextInput("Partial")
            compose.onNodeWithText("Uneix-me a la lliga").performScrollTo().performClick()
            waitFor("Aquest compte ja té dades de la lliga.")
            val persisted = local(8080, "$store/members/$uid").getJSONObject("fields")
            assertEquals("230", persisted.getJSONObject("points").getString("integerValue"))
            assertEquals("2", persisted.getJSONObject("donationCount").getString("integerValue"))
        } finally { auth.signOut() }
    }
}
