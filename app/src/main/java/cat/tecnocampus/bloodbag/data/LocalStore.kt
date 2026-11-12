package cat.tecnocampus.bloodbag.data

import android.content.Context
import cat.tecnocampus.bloodbag.domain.*
import org.json.JSONArray
import org.json.JSONObject

/** Local prototype storage. No credentials, clinical records or server connection. */
class LocalStore(context: Context) {
    private val prefs = context.getSharedPreferences("bloodbag_demo_v1", Context.MODE_PRIVATE)
    fun load(): AppState = runCatching {
        val root = JSONObject(prefs.getString("state", "{}") ?: "{}")
        val user = root.optJSONObject("profile")
        val profile = user?.let { Profile(it.getString("name"), it.getString("email"), it.getString("degree"), it.getInt("year"), it.getString("group")) }
        if (profile != null && (degrees.none { it.id == profile.degreeId } || profile.year !in 1..4 || profile.group !in listOf("A", "B"))) return@runCatching AppState()
        val movements = root.optJSONArray("movements").objects().map { Movement(it.getString("title"), it.getInt("points"), it.getString("date")) }
        val donations = root.optJSONArray("donations").objects().map { Donation(it.getString("campaign"), it.getString("date")) }
        val codes = root.optJSONArray("codes") ?: JSONArray()
        val reservation = root.optJSONObject("reservation")?.let { Reservation(it.getString("campaign"), it.getString("slot")) }
        AppState(profile, root.optString("blood", "No ho sé"), root.optBoolean("bloodRewarded"), movements, donations,
            (0 until codes.length()).map { codes.getString(it) }.toSet(), reservation, root.optBoolean("firstEver", true), root.optBoolean("shared"))
    }.getOrDefault(AppState())

    fun save(state: AppState) {
        val root = JSONObject().apply {
            state.profile?.let { put("profile", JSONObject().put("name", it.name).put("email", it.email).put("degree", it.degreeId).put("year", it.year).put("group", it.group)) }
            put("blood", state.bloodGroup); put("bloodRewarded", state.bloodRewarded)
            put("firstEver", state.firstEverDonation); put("shared", state.ambassadorShared)
            put("movements", JSONArray().apply { state.movements.forEach { put(JSONObject().put("title", it.title).put("points", it.points).put("date", it.date)) } })
            put("donations", JSONArray().apply { state.donations.forEach { put(JSONObject().put("campaign", it.campaignId).put("date", it.date)) } })
            put("codes", JSONArray(state.usedCodes.toList()))
            state.reservation?.let { put("reservation", JSONObject().put("campaign", it.campaignId).put("slot", it.slot)) }
        }
        prefs.edit().putString("state", root.toString()).apply()
    }
    private fun JSONArray?.objects(): List<JSONObject> = if (this == null) emptyList() else (0 until length()).map { getJSONObject(it) }
}
