package cat.tecnocampus.bloodbag.domain

import java.time.LocalDate
import java.util.Locale

data class Degree(val id: String, val name: String, val shortName: String, val enrolled: Int, val basePoints: Int)
val degrees = listOf(
    Degree("inf", "Infermeria", "Infermeria", 480, 6240),
    Degree("info", "Enginyeria Informàtica", "Informàtica", 360, 4140),
    Degree("ade", "Administració i Direcció d’Empreses", "ADE", 520, 5200),
    Degree("mkt", "Màrqueting i Comunitats Digitals", "Màrqueting", 300, 2760),
    Degree("cafe", "Ciències de l’Activitat Física i de l’Esport", "CAFE", 400, 3200),
    Degree("av", "Mitjans Audiovisuals", "Audiovisuals", 320, 2240)
)
val bloodGroups = listOf("No ho sé", "A+", "A−", "B+", "B−", "AB+", "AB−", "O+", "O−")
fun yearLabel(year: Int) = "${year}${when (year) { 1, 3 -> "r"; 2 -> "n"; else -> "t" }} curs"
data class Profile(val name: String = "Pau", val email: String = "pau@tecnocampus.cat", val degreeId: String = "info", val year: Int = 4) {
    val degree get() = degrees.first { it.id == degreeId }
    val yearLabel get() = yearLabel(year)
    val yearKey get() = "$degreeId-$year"
}
data class Movement(val title: String, val points: Int, val date: String)
data class Donation(val campaignId: String, val date: String)
data class Reservation(val campaignId: String, val slot: String)
data class AppState(
    val profile: Profile? = null,
    val bloodGroup: String = "No ho sé",
    val bloodRewarded: Boolean = false,
    val movements: List<Movement> = emptyList(),
    val donations: List<Donation> = emptyList(),
    val usedCodes: Set<String> = emptySet(),
    val reservation: Reservation? = null,
    val firstEverDonation: Boolean = true,
    val ambassadorShared: Boolean = false
) {
    val points get() = movements.sumOf { it.points }
}
data class Campaign(val id: String, val title: String, val day: String, val month: String, val fullDate: String, val place: String, val hours: String, val slots: List<String>)
val campaigns = listOf(
    Campaign("campus-tardor", "El bus arriba al campus", "26", "NOV", "Dijous, 26 de novembre de 2026", "Plaça del TecnoCampus · TCM1", "09:00 – 14:00", listOf("09:00", "09:30", "10:00", "10:30", "11:00", "11:30", "12:00", "12:30", "13:00", "13:30")),
    Campaign("campus-hivern", "Tanquem l’any donant vida", "10", "DES", "Dijous, 10 de desembre de 2026", "Vestíbul del TCM1", "10:00 – 14:00", listOf("10:00", "10:30", "11:00", "11:30", "12:00", "12:30", "13:00", "13:30"))
)
data class RankingEntry(val key: String, val name: String, val subtitle: String, val points: Int, val score: Double, val isMine: Boolean)
data class ActionResult(val state: AppState, val message: String, val success: Boolean)

object LeagueEngine {
    fun validInstitutionalEmail(email: String): Boolean = Regex("^[A-Za-z0-9.!#$%&'*+/=?^_`{|}~-]+@(?:edu\\.)?tecnocampus\\.cat$", RegexOption.IGNORE_CASE).matches(email.trim())

    fun ranking(state: AppState, byYear: Boolean): List<RankingEntry> {
        val profile = state.profile ?: Profile()
        val rows = if (!byYear) degrees.map { degree ->
            val points = degree.basePoints + if (degree.id == profile.degreeId) state.points else 0
            RankingEntry(degree.id, degree.shortName, "${degree.enrolled} estudiants", points, points.toDouble() / degree.enrolled, degree.id == profile.degreeId)
        } else {
            val samples = listOf(
                Triple("inf-2", "2n curs · Infermeria", 1820),
                Triple("ade-3", "3r curs · ADE", 1640),
                Triple("info-4", "4t curs · Informàtica", 1480),
                Triple("mkt-2", "2n curs · Màrqueting", 1310),
                Triple("cafe-1", "1r curs · CAFE", 1150),
                Triple("av-3", "3r curs · Audiovisuals", 980)
            )
            val withMine = if (samples.any { it.first == profile.yearKey }) samples else samples + Triple(profile.yearKey, "${profile.yearLabel} · ${profile.degree.shortName}", 0)
            withMine.map { (id, name, base) ->
                val points = base + if (id == profile.yearKey) state.points else 0
                RankingEntry(id, name, "Punts de curs", points, points.toDouble(), id == profile.yearKey)
            }
        }
        return rows.sortedWith(compareByDescending<RankingEntry> { it.score }.thenBy { it.name })
    }

    fun updateBloodGroup(state: AppState, group: String, today: LocalDate = LocalDate.now()): AppState {
        if (group !in bloodGroups) return state
        val reward = group != "No ho sé" && !state.bloodRewarded
        return state.copy(bloodGroup = group, bloodRewarded = state.bloodRewarded || reward,
            movements = if (reward) state.movements + Movement("Grup sanguini completat", 10, today.toString()) else state.movements)
    }

    fun reserve(state: AppState, campaignId: String, slot: String): ActionResult {
        val campaign = campaigns.find { it.id == campaignId }
        if (campaign == null || slot !in campaign.slots) return ActionResult(state, "Aquesta franja no està disponible.", false)
        if (state.reservation != null) return ActionResult(state, "Ja tens una reserva. Cancel·la-la abans de triar-ne una altra.", false)
        if (state.donations.any { it.campaignId == campaignId }) return ActionResult(state, "Ja has validat aquesta campanya de demostració.", false)
        return ActionResult(state.copy(reservation = Reservation(campaignId, slot)), "Reserva de prova desada. No és una cita real amb el BST.", true)
    }

    fun redeem(state: AppState, rawCode: String, today: LocalDate = LocalDate.now()): ActionResult {
        val code = rawCode.trim().uppercase(Locale.ROOT)
        val campaignId = mapOf("DEMO-2026" to "campus-tardor", "DEMO-TCM26" to "campus-tardor")[code]
            ?: return ActionResult(state, "Codi no vàlid. Per provar-ho, utilitza DEMO-2026.", false)
        if (code in state.usedCodes) return ActionResult(state, "Aquest codi ja s’ha utilitzat.", false)
        if (state.donations.any { it.campaignId == campaignId }) return ActionResult(state, "Aquesta donació ja està comptabilitzada.", false)
        val firstBonus = state.donations.isEmpty() && state.firstEverDonation
        val attended = state.reservation?.campaignId == campaignId
        val ledger = mutableListOf(Movement("Donació validada · demo", 100, today.toString()))
        if (firstBonus) ledger += Movement("Primera donació · demo", 50, today.toString())
        if (attended) ledger += Movement("Cita assistida · demo", 15, today.toString())
        val total = ledger.sumOf { it.points }
        return ActionResult(state.copy(
            movements = state.movements + ledger,
            donations = state.donations + Donation(campaignId, today.toString()),
            usedCodes = state.usedCodes + code,
            reservation = if (attended) null else state.reservation
        ), "+$total punts! El teu curs ja suma el teu gest. Validació de demostració.", true)
    }
}
