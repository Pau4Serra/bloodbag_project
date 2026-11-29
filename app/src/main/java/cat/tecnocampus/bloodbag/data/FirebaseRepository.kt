package cat.tecnocampus.bloodbag.data

import android.annotation.SuppressLint
import android.util.Base64
import cat.tecnocampus.bloodbag.domain.AccountValidation
import cat.tecnocampus.bloodbag.domain.Profile
import cat.tecnocampus.bloodbag.domain.ProfileState
import cat.tecnocampus.bloodbag.domain.ProfileStatus
import cat.tecnocampus.bloodbag.domain.ExistingLeagueAccountException
import cat.tecnocampus.bloodbag.domain.QrTokens
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.EmailAuthProvider
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreSettings
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.MemoryCacheSettings
import com.google.firebase.firestore.MetadataChanges
import com.google.firebase.firestore.Source
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.TimeoutCancellationException
import java.security.MessageDigest
import java.util.Locale
import java.security.SecureRandom
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

data class LiveDegree(val id: String, val name: String, val enrolled: Int)
data class LiveMember(val uid: String, val degreeId: String, val year: Int, val points: Int, val donationCount: Int, val referralPoints: Int = 0) {
    val yearKey get() = "$degreeId-$year"
}
data class LiveTeam(val yearKey: String, val degreeId: String, val year: Int, val points: Int)
data class InvitationResult(val status: String, val campaignId: String?)
data class LiveCampaign(val id: String, val title: String, val location: String, val startAt: Timestamp, val endAt: Timestamp, val slots: List<String>, val published: Boolean = true)
data class LiveStudent(val uid: String, val profile: Profile)
data class ManagedReservation(val uid: String, val campaignId: String, val slot: String, val status: String)
data class IssuedQr(val raw: String, val uid: String, val points: Int, val campaignId: String)
data class CampaignDraft(val id: String?, val title: String, val location: String, val date: String, val slots: String, val published: Boolean) {
    fun campaign(): LiveCampaign {
        require(title.trim().length in 1..100 && location.trim().length in 1..160) { "Escriu un títol i un lloc vàlids." }
        val day = runCatching { LocalDate.parse(date.trim()) }.getOrElse { error("La data ha de tenir el format AAAA-MM-DD.") }
        val times = slots.split(',').map { it.trim() }.filter { it.isNotEmpty() }.distinct().sorted()
        require(times.size in 1..24 && times.all { it.matches(Regex("^([01][0-9]|2[0-3]):[0-5][0-9]$")) }) { "Indica entre 1 i 24 franges HH:mm, separades per comes." }
        val zone = ZoneId.of("Europe/Madrid")
        val start = day.atTime(LocalTime.parse(times.first())).atZone(zone).toInstant()
        val end = day.atTime(LocalTime.parse(times.last())).atZone(zone).toInstant().plusSeconds(1800)
        require(!published || end.toEpochMilli() > System.currentTimeMillis()) { "La campanya publicada ha de ser vigent." }
        return LiveCampaign(id ?: java.util.UUID.randomUUID().toString(),title.trim(),location.trim(),Timestamp(java.util.Date.from(start)),Timestamp(java.util.Date.from(end)),times,published)
    }
}
data class LiveReservation(val campaignId: String, val slot: String, val status: String)
data class LiveDonation(val campaignId: String, val points: Int, val createdAt: Timestamp?)
data class FirebaseSnapshot(
    val loading: Boolean = true,
    val ownerUid: String? = null,
    val profileState: ProfileState = ProfileState(),
    val degrees: List<LiveDegree> = emptyList(),
    val members: List<LiveMember> = emptyList(),
    val member: LiveMember? = null,
    val league: List<LiveTeam> = emptyList(),
    val leagueUnavailable: Boolean = false,
    val campaigns: List<LiveCampaign> = emptyList(),
    val campaignsUnavailable: Boolean = false,
    val reservation: LiveReservation? = null,
    val donations: List<LiveDonation> = emptyList(),
    val students: List<LiveStudent> = emptyList(),
    val reservations: List<ManagedReservation> = emptyList(),
    val error: String? = null
) {
    val profile get() = profileState.profile
}

private object FirebaseConnections {
    private val app = FirebaseEnvironment.app()
    val auth: FirebaseAuth = FirebaseAuth.getInstance(app)
    // Firebase's process-scoped singleton retains only FirebaseApp.applicationContext.
    @SuppressLint("StaticFieldLeak")
    val db: FirebaseFirestore = FirebaseFirestore.getInstance(app).apply {
        firestoreSettings = FirebaseFirestoreSettings.Builder()
            .setLocalCacheSettings(MemoryCacheSettings.newBuilder().build()).build()
    }
    init {
        auth.setLanguageCode("ca")
        FirebaseEnvironment.configure(auth, db)
    }
}

/** Account data comes exclusively from Authentication and Firestore. */
class FirebaseRepository {
    val auth = FirebaseConnections.auth
    private val db = FirebaseConnections.db
    private val registrations = mutableListOf<ListenerRegistration>()
    private var generation = 0L
    private val _snapshot = MutableStateFlow(FirebaseSnapshot())
    val snapshot = _snapshot.asStateFlow()

    suspend fun signIn(email: String, password: String) {
        require(email.trim().contains('@')) { "Escriu el correu del teu compte." }
        auth.signInWithEmailAndPassword(email.trim().lowercase(Locale.ROOT), password).await()
    }
    suspend fun signUp(email: String, password: String) {
        require(AccountValidation.validInstitutionalEmail(email)) { "Utilitza un correu del TecnoCampus." }
        require(password.length >= 10) { "La contrasenya ha de tenir com a mínim 10 caràcters." }
        val user = auth.createUserWithEmailAndPassword(email.trim().lowercase(Locale.ROOT), password).await().user
        user?.sendEmailVerification()?.await()
    }
    suspend fun sendVerification() { auth.currentUser?.sendEmailVerification()?.await() }
    suspend fun refreshVerification(): Boolean {
        val user = requireNotNull(auth.currentUser)
        user.reload().await()
        user.getIdToken(true).await()
        return auth.currentUser?.isEmailVerified == true
    }
    suspend fun resetPassword(email: String) {
        require(email.trim().contains('@')) { "Escriu primer el correu del teu compte." }
        auth.sendPasswordResetEmail(email.trim().lowercase(Locale.ROOT)).await()
    }
    fun stopListening() { generation++; registrations.forEach { it.remove() }; registrations.clear() }
    fun signOut() { stopListening(); _snapshot.value = FirebaseSnapshot(); auth.signOut() }

    // The SDK persists the session and refreshes expired ID tokens; do not force a network refresh on every activity recreation.
    suspend fun isAdministrator(forceRefresh: Boolean = false): Boolean = auth.currentUser?.getIdToken(forceRefresh)?.await()?.claims?.get("admin") == true

    private fun member(d: DocumentSnapshot): LiveMember {
        val year = d.getLong("year")?.toInt() ?: d.getString("classKey")?.substringBeforeLast('-')?.substringAfterLast('-')?.toIntOrNull() ?: 0
        return LiveMember(d.id, d.getString("degreeId").orEmpty(), year, d.getLong("points")?.toInt() ?: 0,
            d.getLong("donationCount")?.toInt() ?: 0, d.getLong("referralPoints")?.toInt() ?: 0)
    }

    suspend fun createInvitation(campaignId: String): String {
        val uid = requireNotNull(auth.currentUser).uid
        val ownerLink = db.collection("profiles").document(uid).collection("referralLinks").document(campaignId)
        val campaignRef = db.collection("campaigns").document(campaignId)
        val memberRef = db.collection("members").document(uid)
        val bytes = ByteArray(16).also(SecureRandom()::nextBytes)
        val code = Base64.encodeToString(bytes, Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING)
        return db.runTransaction { tx ->
            val campaign = tx.get(campaignRef)
            require(campaign.isOpen()) { "La campanya ja no està disponible." }
            val existing = tx.get(ownerLink).getString("code")
            if (existing != null) return@runTransaction existing
            val member = tx.get(memberRef)
            check(member.exists()) { "Completa el teu perfil abans de convidar." }
            tx.set(db.collection("referralLinks").document(code), mapOf(
                "inviterUid" to uid, "campaignId" to campaignId,
                "degreeId" to requireNotNull(member.getString("degreeId")),
                "year" to requireNotNull(member.getLong("year")),
                "yearKey" to requireNotNull(member.getString("yearKey")),
            ))
            tx.set(ownerLink, mapOf("code" to code))
            code
        }.await()
    }

    suspend fun acceptInvitation(code: String): InvitationResult {
        val uid = requireNotNull(auth.currentUser).uid
        val link = db.collection("referralLinks").document(code).get(Source.SERVER).await()
        val campaignId = link.getString("campaignId") ?: return InvitationResult("unavailable", null)
        val inviter = requireNotNull(link.getString("inviterUid"))
        val campaign = db.collection("campaigns").document(campaignId)
        val open = try {
            campaign.get(Source.SERVER).await().isOpen()
        } catch (error: FirebaseFirestoreException) {
            if (error.code != FirebaseFirestoreException.Code.PERMISSION_DENIED) throw error
            false
        }
        if (!open) return InvitationResult("unavailable", null)
        if (uid == inviter) return InvitationResult("self", campaignId)
        val receipt = campaign.collection("referrals").document(uid)
        if (receipt.get(Source.SERVER).await().exists()) return InvitationResult("already", campaignId)

        // A batch uses server transforms, so the guest never reads the inviter's individual balance.
        val batch = db.batch()
        val time = FieldValue.serverTimestamp()
        batch.set(db.collection("referralActions").document(uid), mapOf("campaignId" to campaignId, "code" to code, "createdAt" to time))
        batch.set(receipt, mapOf("code" to code, "inviterUid" to inviter, "points" to 5, "createdAt" to time))
        batch.update(db.collection("members").document(inviter), mapOf(
            "points" to FieldValue.increment(5), "referralPoints" to FieldValue.increment(5), "updatedAt" to time,
        ))
        val teamRef = db.collection("leagueTeams").document(requireNotNull(link.getString("yearKey")))
        batch.set(teamRef, teamIncrement(link, 5), SetOptions.merge())
        try {
            batch.commit().await()
        } catch (error: FirebaseFirestoreException) {
            if (error.code == FirebaseFirestoreException.Code.PERMISSION_DENIED && receipt.get(Source.SERVER).await().exists()) {
                return InvitationResult("already", campaignId)
            }
            throw error
        }
        return InvitationResult("accepted", campaignId)
    }

    private fun DocumentSnapshot.isOpen() = getBoolean("published") == true && (getTimestamp("endAt") ?: Timestamp(0, 0)) > Timestamp.now()

    private fun teamIncrement(team: DocumentSnapshot, points: Int) = mapOf(
        "degreeId" to requireNotNull(team.getString("degreeId")),
        "year" to requireNotNull(team.getLong("year")),
        "points" to FieldValue.increment(points.toLong()),
    )

    suspend fun exportData(complete: Boolean, password: String, passphrase: String): ByteArray {
        if (complete) {
            val user = requireNotNull(auth.currentUser)
            val credential = EmailAuthProvider.getCredential(requireNotNull(user.email), password)
            user.reauthenticate(credential).await()
            user.getIdToken(true).await()
            check(auth.currentUser?.uid == user.uid) { "La sessió d'administració ha canviat." }
        }
        return try { withTimeout(120_000) { FirestoreExports(auth, db).create(complete, passphrase) } }
        catch (_: TimeoutCancellationException) { throw IllegalStateException("L'exportació ha trigat massa. Comprova la connexió i torna-ho a provar.") }
    }

    fun listen(admin: Boolean = false) {
        stopListening()
        val user = auth.currentUser ?: return
        if (!user.isEmailVerified || (!admin && !AccountValidation.validInstitutionalEmail(user.email.orEmpty()))) return
        val uid = user.uid
        val version = generation
        fun active() = auth.currentUser?.uid == uid && generation == version
        _snapshot.update { snapshot ->
            if (snapshot.ownerUid != uid) FirebaseSnapshot(ownerUid = uid)
            else {
                val current = if (admin) snapshot else snapshot.copy(members = emptyList(), students = emptyList(), reservations = emptyList())
                current.copy(loading = true, error = null, leagueUnavailable = false,
                    campaignsUnavailable = false, profileState = current.profileState.recheck())
            }
        }
        fun failed(error: Exception, profileRead: Boolean = false) {
            if (active()) _snapshot.update { it.copy(loading = false, error = firebaseMessage(error), profileState = if (profileRead) it.profileState.failed() else it.profileState) }
        }
        if (admin) {
            registrations += db.collection("profiles").addSnapshotListener { docs, error ->
                if (error != null) failed(error)
                else if (active()) _snapshot.update { it.copy(loading = false, students = docs?.documents.orEmpty().mapNotNull { d -> readProfile(d)?.let { p -> LiveStudent(d.id,p) } }) }
            }
            registrations += db.collection("reservations").addSnapshotListener { docs, error ->
                if (error != null) failed(error)
                else if (active()) _snapshot.update { it.copy(reservations = docs?.documents.orEmpty().map { d -> ManagedReservation(d.id,d.getString("campaignId").orEmpty(),d.getString("slot").orEmpty(),d.getString("status").orEmpty()) }) }
            }
        } else registrations += db.collection("profiles").document(uid).addSnapshotListener(MetadataChanges.INCLUDE) { doc, error ->
            if (error != null) failed(error, profileRead = true)
            else if (active() && doc != null) _snapshot.update { it.copy(loading = false,
                profileState = it.profileState.receive(doc.exists(), doc.metadata.isFromCache, doc.metadata.hasPendingWrites(), doc.data.orEmpty())) }
        }
        registrations += db.collection("degrees").addSnapshotListener { docs, error ->
            if (error != null) failed(error)
            else if (active()) _snapshot.update { it.copy(degrees = docs?.documents.orEmpty().map { d -> LiveDegree(d.id, d.getString("name").orEmpty(), d.getLong("enrolled")?.toInt() ?: 0) }) }
        }
        if (admin) {
            registrations += db.collection("members").addSnapshotListener { docs, error ->
                if (error != null) failed(error)
                else if (active()) _snapshot.update { it.copy(members = docs?.documents.orEmpty().map(::member)) }
            }
        } else {
            registrations += db.collection("members").document(uid).addSnapshotListener { doc, error ->
                if (error != null) failed(error)
                else if (active()) _snapshot.update { it.copy(member = doc?.takeIf { item -> item.exists() }?.let(::member)) }
            }
            registrations += db.collection("leagueTeams").addSnapshotListener { docs, error ->
                if (active() && error != null) _snapshot.update { it.copy(leagueUnavailable = true) }
                else if (active()) _snapshot.update { it.copy(league = docs?.documents.orEmpty().mapNotNull { d ->
                    val degree = d.getString("degreeId") ?: return@mapNotNull null
                    val year = d.getLong("year")?.toInt()?.takeIf { it in 1..4 } ?: return@mapNotNull null
                    LiveTeam(d.id, degree, year, d.getLong("points")?.toInt() ?: 0)
                }) }
            }
        }
        val campaignQuery = if (admin) db.collection("campaigns") else db.collection("campaigns").whereEqualTo("published", true)
        registrations += campaignQuery.addSnapshotListener { docs, error ->
            if (active() && error != null) _snapshot.update { it.copy(campaignsUnavailable = true) }
            else if (active()) _snapshot.update { it.copy(campaigns = docs?.documents.orEmpty().mapNotNull { d ->
                val start = d.getTimestamp("startAt") ?: return@mapNotNull null
                val end = d.getTimestamp("endAt") ?: return@mapNotNull null
                LiveCampaign(d.id, d.getString("title").orEmpty(), d.getString("location").orEmpty(), start, end, (d.get("slots") as? List<*>)?.filterIsInstance<String>().orEmpty(),d.getBoolean("published") == true)
            }.filter { c -> admin || c.endAt > Timestamp.now() }.sortedBy { c -> c.startAt }) }
        }
        if (!admin) registrations += db.collection("reservations").document(uid).addSnapshotListener { doc, error ->
            if (error != null) failed(error)
            else if (active()) _snapshot.update { it.copy(reservation = doc?.takeIf { d -> d.exists() && d.getString("status") == "reserved" }?.let { d ->
                LiveReservation(d.getString("campaignId").orEmpty(), d.getString("slot").orEmpty(), "reserved")
            }) }
        }
        if (!admin) registrations += db.collection("profiles").document(uid).collection("donations").addSnapshotListener { docs, error ->
            if (error != null) failed(error)
            else if (active()) _snapshot.update { it.copy(donations = docs?.documents.orEmpty().map { d ->
                LiveDonation(d.id, d.getLong("points")?.toInt() ?: 0, d.getTimestamp("createdAt"))
            }.sortedByDescending { d -> d.createdAt }) }
        }
    }

    suspend fun createProfile(name: String, degreeId: String, year: Int) {
        val user = requireNotNull(auth.currentUser)
        require(user.isEmailVerified) { "Verifica el correu abans de crear el perfil." }
        require(_snapshot.value.ownerUid == user.uid && _snapshot.value.profileState.status == ProfileStatus.MISSING) { "Cal confirmar al servidor que aquest compte encara no té perfil." }
        require(name.trim().isNotEmpty() && name.trim().length <= 60)
        require(degreeId.isNotBlank() && year in 1..4)
        val profile = Profile(name.trim(), user.email.orEmpty(), degreeId, year)
        val privateData = mapOf("name" to profile.name, "email" to profile.email, "degreeId" to degreeId, "year" to year,
            "yearKey" to profile.yearKey, "createdAt" to FieldValue.serverTimestamp())
        val publicData = mapOf("degreeId" to degreeId, "year" to year, "yearKey" to profile.yearKey, "points" to 0, "donationCount" to 0,
            "lastClaimId" to "", "updatedAt" to FieldValue.serverTimestamp())
        val profileRef = db.collection("profiles").document(user.uid)
        val memberRef = db.collection("members").document(user.uid)
        try {
            db.runTransaction { tx ->
                val existingProfile = tx.get(profileRef)
                val existingMember = tx.get(memberRef)
                if (existingProfile.exists() || existingMember.exists()) throw ExistingLeagueAccountException()
                tx.set(profileRef, privateData)
                tx.set(memberRef, publicData)
            }.await()
        } catch (error: Exception) {
            if (generateSequence<Throwable>(error) { it.cause }.any { it is ExistingLeagueAccountException } && auth.currentUser?.uid == user.uid) {
                _snapshot.update { it.copy(profileState = ProfileState(ProfileStatus.INVALID, hasExistingProfile = true)) }
            }
            throw error
        }
        if (auth.currentUser?.uid == user.uid) _snapshot.update { it.copy(profileState = ProfileState(ProfileStatus.READY, profile, hasExistingProfile = true)) }
    }
    suspend fun reserve(campaignId: String, slot: String) {
        val uid = requireNotNull(auth.currentUser).uid
        val ref = db.collection("reservations").document(uid)
        val campaignRef = db.collection("campaigns").document(campaignId)
        db.runTransaction { tx ->
            val existing = tx.get(ref)
            val campaign = tx.get(campaignRef)
            require(existing.getString("status") != "reserved") { "Ja tens una reserva activa. Cancel·la-la abans de triar-ne una altra." }
            require(campaign.getBoolean("published") == true && (campaign.getTimestamp("endAt") ?: Timestamp(0,0)) > Timestamp.now()) { "La campanya ja no està disponible." }
            require((campaign.get("slots") as? List<*>)?.contains(slot) == true) { "Franja no disponible." }
            tx.set(ref, mapOf("campaignId" to campaignId, "slot" to slot, "status" to "reserved", "updatedAt" to FieldValue.serverTimestamp()))
        }.await()
    }
    suspend fun cancelReservation() {
        val uid = requireNotNull(auth.currentUser).uid
        db.collection("reservations").document(uid).update(mapOf("status" to "cancelled", "updatedAt" to FieldValue.serverTimestamp())).await()
    }
    suspend fun redeem(raw: String): Int {
        val uid = requireNotNull(auth.currentUser).uid
        val normalized = QrTokens.code(raw)
        val hash = MessageDigest.getInstance("SHA-256").digest(normalized.toByteArray()).joinToString("") { "%02x".format(it) }
        val codeRef = db.collection("donationCodes").document(hash)
        val memberRef = db.collection("members").document(uid)
        val reservationRef = db.collection("reservations").document(uid)
        return db.runTransaction { tx ->
            val code = tx.get(codeRef)
            val member = tx.get(memberRef)
            val reservation = tx.get(reservationRef)
            require(code.exists() && code.getString("uid") == uid && code.getString("status") == "issued") { "Codi no vàlid o ja utilitzat." }
            require((code.getTimestamp("expiresAt") ?: Timestamp(0,0)) > Timestamp.now()) { "Aquest codi ha caducat." }
            val campaignId = requireNotNull(code.getString("campaignId"))
            val receiptRef = db.collection("profiles").document(uid).collection("donations").document(campaignId)
            val receipt = tx.get(receiptRef)
            require(!receipt.exists()) { "Aquesta campanya ja està comptabilitzada." }
            val points = code.getLong("points")?.toInt() ?: error("Codi incorrecte.")
            require(points in listOf(100,115,150,165))
            tx.update(codeRef, mapOf("status" to "used", "consumedAt" to FieldValue.serverTimestamp()))
            tx.update(memberRef, mapOf("points" to ((member.getLong("points") ?: 0) + points),
                "donationCount" to ((member.getLong("donationCount") ?: 0) + 1), "lastClaimId" to hash, "updatedAt" to FieldValue.serverTimestamp()))
            tx.set(receiptRef, mapOf("campaignId" to campaignId, "claimId" to hash, "points" to points, "createdAt" to FieldValue.serverTimestamp()))
            val teamRef = db.collection("leagueTeams").document(requireNotNull(member.getString("yearKey")))
            tx.set(teamRef, teamIncrement(member, points), SetOptions.merge())
            if (reservation.getString("campaignId") == campaignId && reservation.getString("status") == "reserved")
                tx.update(reservationRef, mapOf("status" to "attended", "updatedAt" to FieldValue.serverTimestamp()))
            points
        }.await()
    }
    suspend fun saveCampaign(draft: CampaignDraft) {
        val c = draft.campaign()
        if (draft.id != null) {
            val current = db.collection("campaigns").document(c.id).get(Source.SERVER).await()
            val bookings = db.collection("reservations").whereEqualTo("campaignId",c.id).get(Source.SERVER).await()
                .documents.filter { it.getString("status") == "reserved" }
            require(bookings.all { it.getString("slot") in c.slots }) { "Hi ha reserves en franges que vols eliminar. Conserva-les." }
            val zone = ZoneId.of("Europe/Madrid")
            require(bookings.isEmpty() || current.getTimestamp("startAt")?.toDate()?.toInstant()?.atZone(zone)?.toLocalDate() == c.startAt.toDate().toInstant().atZone(zone).toLocalDate()) {
                "Hi ha reserves actives. Conserva la data de la campanya." }
        }
        db.collection("campaigns").document(c.id).set(mapOf("title" to c.title,"location" to c.location,"startAt" to c.startAt,
            "endAt" to c.endAt,"slots" to c.slots,"published" to c.published)).await()
    }
    suspend fun setCensus(id: String, count: Int) {
        require(count in 0..100000) { "Cens fora de rang." }
        db.collection("degrees").document(id).update("enrolled",count).await()
    }
    suspend fun issueQr(uid: String, campaignId: String): IssuedQr {
        val raw = ByteArray(16).also { SecureRandom().nextBytes(it) }.joinToString("") { "%02X".format(it) }
        val hash = MessageDigest.getInstance("SHA-256").digest(raw.toByteArray()).joinToString("") { "%02x".format(it) }
        val result = db.runTransaction { tx ->
            val member = tx.get(db.collection("members").document(uid))
            val profile = tx.get(db.collection("profiles").document(uid))
            val campaign = tx.get(db.collection("campaigns").document(campaignId))
            val receipt = tx.get(db.collection("profiles").document(uid).collection("donations").document(campaignId))
            val reservation = tx.get(db.collection("reservations").document(uid))
            require(member.exists() && profile.exists()) { "Aquest estudiant encara no té perfil." }
            require(campaign.getBoolean("published") == true && (campaign.getTimestamp("endAt") ?: Timestamp(0,0)) > Timestamp.now()) { "Selecciona una campanya publicada i vigent." }
            require(!receipt.exists()) { "Aquesta campanya ja està comptabilitzada." }
            val points = 100 + (if ((member.getLong("donationCount") ?: 0) == 0L) 50 else 0) +
                (if (reservation.getString("campaignId") == campaignId && reservation.getString("status") == "reserved") 15 else 0)
            val expires = minOf(campaign.getTimestamp("endAt")!!.toDate().time,System.currentTimeMillis()+7*86400000L)
            tx.set(db.collection("donationCodes").document(hash),mapOf("uid" to uid,"campaignId" to campaignId,"points" to points,
                "status" to "issued","expiresAt" to Timestamp(java.util.Date(expires)),"issuedBy" to requireNotNull(auth.currentUser).uid,"createdAt" to FieldValue.serverTimestamp()))
            points
        }.await()
        return IssuedQr(raw,uid,result,campaignId)
    }
    private fun readProfile(doc: DocumentSnapshot): Profile? = Profile.fromFields(doc.data.orEmpty())
}

fun firebaseMessage(error: Throwable): String {
    // Firestore wraps exceptions thrown by transaction callbacks; retain our safe, actionable explanation.
    generateSequence(error) { it.cause }.filterIsInstance<ExistingLeagueAccountException>().firstOrNull()?.let { return it.message.orEmpty() }
    if (error is IllegalArgumentException || error is IllegalStateException) return error.message ?: "Revisa les dades introduïdes."
    return when ((error as? com.google.firebase.FirebaseException)?.let { (it as? com.google.firebase.auth.FirebaseAuthException)?.errorCode }) {
        "ERROR_INVALID_CREDENTIAL", "ERROR_WRONG_PASSWORD", "ERROR_USER_NOT_FOUND" -> "No s’ha pogut iniciar sessió. Revisa el correu i la contrasenya."
        "ERROR_EMAIL_ALREADY_IN_USE" -> "Aquest correu ja té un compte. Inicia sessió o recupera la contrasenya."
        "ERROR_WEAK_PASSWORD" -> "Tria una contrasenya més llarga i difícil d’endevinar."
        "ERROR_OPERATION_NOT_ALLOWED" -> "L’accés amb correu i contrasenya encara no està activat al projecte."
        "ERROR_TOO_MANY_REQUESTS" -> "Massa intents seguits. Espera una estona abans de tornar-ho a provar."
        else -> when (error) {
            is com.google.firebase.FirebaseNetworkException -> "No s’ha pogut connectar. Comprova la connexió i torna-ho a provar."
            is com.google.firebase.firestore.FirebaseFirestoreException -> if (error.code == com.google.firebase.firestore.FirebaseFirestoreException.Code.PERMISSION_DENIED)
                "No s’ha autoritzat aquesta operació. Verifica el correu o comprova el codi i els permisos del projecte." else "No s’ha pogut completar l’operació amb la base de dades. Torna-ho a provar."
            else -> "No s’ha pogut completar l’operació. Torna-ho a provar."
        }
    }
}
