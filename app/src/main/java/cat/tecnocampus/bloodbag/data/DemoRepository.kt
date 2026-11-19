package cat.tecnocampus.bloodbag.data

import android.content.Context
import cat.tecnocampus.bloodbag.domain.*
import com.google.firebase.Timestamp
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.security.SecureRandom
import java.util.Date

/** Shared local world for both simulated roles; a different store from all real accounts. */
class DemoRepository(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("bloodbag_demo_v2",Context.MODE_PRIVATE)
    private val _world = MutableStateFlow(runCatching { decode(JSONObject(prefs.getString("world",null) ?: error("seed"))) }.getOrElse { DemoEngine.seed() })
    val world = _world.asStateFlow()
    private fun commit(w: DemoWorld) { prefs.edit().putString("world",encode(w).toString()).apply(); _world.value = w }
    fun reset() = commit(DemoEngine.seed())
    fun addProfile(profile: Profile): String {
        val uid = "demo-${java.util.UUID.randomUUID()}"
        commit(world.value.copy(students = world.value.students + DemoStudent(uid,profile)))
        return uid
    }
    fun snapshot(uid: String, admin: Boolean = false): FirebaseSnapshot {
        val w = world.value
        fun timestamp(ms: Long) = Timestamp(Date(ms))
        return FirebaseSnapshot(loading = false,profile = w.students.firstOrNull { it.uid == uid }?.profile,
            degrees = degrees.map { LiveDegree(it.id,it.name,w.census[it.id] ?: 0) },
            members = w.students.map { s -> val receipts = w.receipts.filter { it.uid == s.uid }; LiveMember(s.uid,s.profile.degreeId,s.profile.year,receipts.sumOf { it.points },receipts.size) },
            campaigns = w.campaigns.filter { admin || (it.published && it.end > System.currentTimeMillis()) }.sortedBy { it.start }
                .map { LiveCampaign(it.id,it.title,it.location,timestamp(it.start),timestamp(it.end),it.slots,it.published) },
            reservation = w.reservations.firstOrNull { it.uid == uid && it.status == "reserved" }?.let { LiveReservation(it.campaignId,it.slot,it.status) },
            donations = w.receipts.filter { it.uid == uid }.sortedByDescending { it.at }.map { LiveDonation(it.campaignId,it.points,timestamp(it.at)) },
            students = if (admin) w.students.map { LiveStudent(it.uid,it.profile) } else emptyList(),
            reservations = if (admin) w.reservations.map { ManagedReservation(it.uid,it.campaignId,it.slot,it.status) } else emptyList())
    }
    fun reserve(uid: String, campaign: String, slot: String) = commit(DemoEngine.reserve(world.value,uid,campaign,slot,System.currentTimeMillis()))
    fun cancel(uid: String) = commit(world.value.copy(reservations = world.value.reservations.map { if (it.uid == uid && it.status == "reserved") it.copy(status = "cancelled") else it }))
    fun redeem(uid: String, raw: String): Int {
        val (next,points) = DemoEngine.redeem(world.value,uid,raw,System.currentTimeMillis()); commit(next); return points
    }
    fun issueQr(uid: String, campaign: String): IssuedQr {
        val raw = ByteArray(16).also { SecureRandom().nextBytes(it) }.joinToString("") { "%02X".format(it) }
        val (next,code) = DemoEngine.issue(world.value,uid,campaign,raw,System.currentTimeMillis()); commit(next)
        return IssuedQr(code.raw,uid,code.points,campaign)
    }
    fun saveCampaign(draft: CampaignDraft) {
        val c = draft.campaign()
        val next = DemoCampaign(c.id,c.title,c.location,c.startAt.toDate().time,c.endAt.toDate().time,c.slots,c.published)
        val existing = world.value.reservations.filter { it.campaignId == c.id && it.status == "reserved" }
        require(existing.all { it.slot in c.slots }) { "Hi ha reserves en franges que vols eliminar. Conserva-les." }
        val zone = java.time.ZoneId.of("Europe/Madrid")
        require(existing.isEmpty() || world.value.campaigns.first { it.id == c.id }.start.let { java.time.Instant.ofEpochMilli(it).atZone(zone).toLocalDate() } == c.startAt.toDate().toInstant().atZone(zone).toLocalDate()) {
            "Hi ha reserves actives. Conserva la data de la campanya." }
        commit(world.value.copy(campaigns = world.value.campaigns.filterNot { it.id == c.id } + next))
    }
    fun setCensus(id: String, count: Int) {
        require(count in 0..100000) { "Cens fora de rang." }
        commit(world.value.copy(census = world.value.census + (id to count)))
    }
    fun pendingCode(uid: String) = world.value.codes.lastOrNull { it.uid == uid && !it.used && it.expires > System.currentTimeMillis()
        && world.value.receipts.none { r -> r.uid == uid && r.campaignId == it.campaignId } }

    private fun array(items: List<JSONObject>) = JSONArray(items)
    private fun JSONArray.objects() = (0 until length()).map { getJSONObject(it) }
    private fun profile(p: Profile) = JSONObject().put("name",p.name).put("email",p.email).put("degree",p.degreeId).put("year",p.year)
    private fun encode(w: DemoWorld) = JSONObject().put("students",array(w.students.map { JSONObject().put("uid",it.uid).put("profile",profile(it.profile)) }))
        .put("campaigns",array(w.campaigns.map { JSONObject().put("id",it.id).put("title",it.title).put("location",it.location).put("start",it.start).put("end",it.end).put("slots",JSONArray(it.slots)).put("published",it.published) }))
        .put("reservations",array(w.reservations.map { JSONObject().put("uid",it.uid).put("campaign",it.campaignId).put("slot",it.slot).put("status",it.status) }))
        .put("receipts",array(w.receipts.map { JSONObject().put("uid",it.uid).put("campaign",it.campaignId).put("points",it.points).put("at",it.at) }))
        .put("codes",array(w.codes.map { JSONObject().put("raw",it.raw).put("uid",it.uid).put("campaign",it.campaignId).put("points",it.points).put("expires",it.expires).put("used",it.used) }))
        .put("census",JSONObject(w.census))
    private fun decode(j: JSONObject): DemoWorld = DemoWorld(
        // Legacy group fields are deliberately ignored; existing receipts and reservations survive.
        students = j.getJSONArray("students").objects().map { val p = it.getJSONObject("profile"); DemoStudent(it.getString("uid"),Profile(p.getString("name"),p.getString("email"),p.getString("degree"),p.getInt("year"))) },
        campaigns = j.getJSONArray("campaigns").objects().map { val a = it.getJSONArray("slots"); DemoCampaign(it.getString("id"),it.getString("title"),it.getString("location"),it.getLong("start"),it.getLong("end"),(0 until a.length()).map(a::getString),it.getBoolean("published")) },
        reservations = j.getJSONArray("reservations").objects().map { DemoReservation(it.getString("uid"),it.getString("campaign"),it.getString("slot"),it.getString("status")) },
        receipts = j.getJSONArray("receipts").objects().map { DemoReceipt(it.getString("uid"),it.getString("campaign"),it.getInt("points"),it.getLong("at")) },
        codes = j.getJSONArray("codes").objects().map { DemoCode(it.getString("raw"),it.getString("uid"),it.getString("campaign"),it.getInt("points"),it.getLong("expires"),it.getBoolean("used")) },
        census = j.getJSONObject("census").let { c -> c.keys().asSequence().associateWith { c.getInt(it) } })
}
