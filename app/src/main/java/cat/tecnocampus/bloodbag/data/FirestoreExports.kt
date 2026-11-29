package cat.tecnocampus.bloodbag.data

import cat.tecnocampus.bloodbag.domain.ExportFiles
import cat.tecnocampus.bloodbag.domain.ExportRow
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldPath
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.Source
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

/** Uses the signed-in administrator's Firestore permissions; works on Spark without a function endpoint. */
internal class FirestoreExports(private val auth: FirebaseAuth, private val db: FirebaseFirestore) {
    suspend fun create(complete: Boolean, passphrase: String): ByteArray {
        val user = requireNotNull(auth.currentUser) { "Cal iniciar sessió." }
        val token = user.getIdToken(true).await()
        check(token.claims["admin"] == true && token.claims["email_verified"] == true) { "Cal accés d'administració verificat." }
        if (complete) {
            require(passphrase.trim().length >= 16 && passphrase.length <= 128) { "Tria una contrasenya del ZIP d'entre 16 i 128 caràcters." }
            // Fresh authentication is enforced by the audit rule using server time, not the device clock.
        }
        fun sameSession() { check(auth.currentUser?.uid == user.uid) { "La sessió d'administració ha canviat." } }
        var remaining = ExportFiles.MAX_ROWS
        var retainedBytes = 0L
        suspend fun load(query: Query, fields: List<String>): List<ExportRow> {
            val result = mutableListOf<ExportRow>()
            val ordered = query.orderBy(FieldPath.documentId())
            var last: DocumentSnapshot? = null
            while (true) {
                sameSession()
                val pageSize = minOf(500, remaining + 1)
                val page = (last?.let { ordered.startAfter(it) } ?: ordered).limit(pageSize.toLong()).get(Source.SERVER).await()
                sameSession()
                require(page.size() <= remaining) { "L'exportació supera les 25.000 files del panell." }
                remaining -= page.size()
                for (doc in page.documents) {
                    val values = fields.associateWith { field ->
                        when (val value = doc.get(field)) { is Timestamp -> value.toDate().toInstant().toString(); else -> value }
                    }
                    retainedBytes += doc.reference.path.toByteArray(Charsets.UTF_8).size + values.toString().toByteArray(Charsets.UTF_8).size
                    require(retainedBytes <= ExportFiles.MAX_BYTES) { "L'exportació supera els 8 MiB del panell." }
                    result += ExportRow(doc.reference.path, values)
                }
                if (page.size() < pageSize) break
                last = page.documents.last()
            }
            return result
        }
        val data = linkedMapOf<String, List<ExportRow>>()
        val profiles = load(db.collection("profiles"), if (complete) ExportFiles.columns.getValue("perfils") else emptyList())
        if (complete) {
            data["perfils"] = profiles
            data["graus"] = load(db.collection("degrees"), ExportFiles.columns.getValue("graus"))
            data["punts"] = load(db.collection("members"), ExportFiles.columns.getValue("punts"))
        }
        data["campanyes"] = load(db.collection("campaigns"), ExportFiles.columns.getValue("campanyes"))
        data["reserves_actuals"] = load(db.collection("reservations"), ExportFiles.columns.getValue("reserves_actuals"))
        data["donacions"] = profiles.flatMap { profile ->
            load(db.document(profile.path).collection("donations"), ExportFiles.columns.getValue("donacions"))
        }
        data["referits"] = data.getValue("campanyes").flatMap { campaign ->
            load(db.document(campaign.path).collection("referrals"), ExportFiles.columns.getValue("referits"))
        }
        val file = withContext(Dispatchers.Default) {
            if (!complete) ExportFiles.summary(data)
            else ExportFiles.archive(data, passphrase)
        }
        try {
            sameSession()
            // Fail closed: no file is offered unless the audit has reached the server.
            db.collection("exportAudits").add(mapOf("uid" to user.uid, "scope" to if (complete) "complete" else "summary",
                "createdAt" to FieldValue.serverTimestamp())).await()
            sameSession()
            return file
        } catch (error: Throwable) { file.fill(0); throw error }
    }
}
