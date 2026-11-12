package cat.tecnocampus.bloodbag.domain

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

data class DemoStudent(val uid: String, val profile: Profile)
data class DemoCampaign(val id: String, val title: String, val location: String, val start: Long, val end: Long, val slots: List<String>, val published: Boolean = true)
data class DemoReservation(val uid: String, val campaignId: String, val slot: String, val status: String = "reserved")
data class DemoReceipt(val uid: String, val campaignId: String, val points: Int, val at: Long)
data class DemoCode(val raw: String, val uid: String, val campaignId: String, val points: Int, val expires: Long, val used: Boolean = false)
data class DemoWorld(
    val students: List<DemoStudent>, val campaigns: List<DemoCampaign>,
    val reservations: List<DemoReservation> = emptyList(), val receipts: List<DemoReceipt> = emptyList(),
    val codes: List<DemoCode> = emptyList(), val census: Map<String,Int> = degrees.associate { it.id to it.enrolled }
)

/** Entirely local simulation. These identities and scores are never sent to Firebase. */
object DemoEngine {
    const val MAIN_STUDENT = "demo-pau"
    const val ADMIN_EMAIL = "2001pauserra@gmail.com"
    fun seed(now: Long = System.currentTimeMillis()): DemoWorld {
        val zone = ZoneId.of("Europe/Madrid")
        val today = Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
        fun campaign(id: String, title: String, days: Long, published: Boolean = true): DemoCampaign {
            val day = today.plusDays(days)
            return DemoCampaign(id,title,"Plaça del TecnoCampus · TCM1",day.atTime(9,0).atZone(zone).toInstant().toEpochMilli(),
                day.atTime(14,0).atZone(zone).toInstant().toEpochMilli(),listOf("09:00","09:30","10:00","10:30","11:00","11:30","12:00","12:30","13:00","13:30"),published)
        }
        val students = listOf(
            DemoStudent(MAIN_STUDENT, Profile("Pau Serra","pau.demo@edu.tecnocampus.cat","info",4,"A")),
            DemoStudent("demo-laia",Profile("Laia Soler","laia.demo@edu.tecnocampus.cat","inf",2,"A")),
            DemoStudent("demo-marc",Profile("Marc Riera","marc.demo@edu.tecnocampus.cat","ade",3,"A")),
            DemoStudent("demo-nora",Profile("Nora Puig","nora.demo@edu.tecnocampus.cat","mkt",2,"B")),
            DemoStudent("demo-arnau",Profile("Arnau Costa","arnau.demo@edu.tecnocampus.cat","cafe",1,"A")),
            DemoStudent("demo-julia",Profile("Júlia Vidal","julia.demo@edu.tecnocampus.cat","av",3,"B")),
            DemoStudent("demo-aina",Profile("Aina Martí","aina.demo@edu.tecnocampus.cat","info",4,"A")),
            DemoStudent("demo-pol",Profile("Pol Ferrer","pol.demo@edu.tecnocampus.cat","inf",2,"B"))
        )
        val past = campaign("demo-anterior","Campanya anterior · mostra",-35)
        return DemoWorld(students,listOf(campaign("demo-campus","El campus que dona vida",1),campaign("demo-seguent","Una nova oportunitat per sumar",8),
            campaign("demo-esborrany","Campanya en preparació",15,false),past),
            reservations = listOf(DemoReservation("demo-laia","demo-campus","10:00"),DemoReservation("demo-marc","demo-campus","10:30")),
            receipts = students.drop(1).mapIndexed { i,s -> DemoReceipt(s.uid,past.id,if (i % 2 == 0) 165 else 150,past.start) })
    }
    fun reserve(w: DemoWorld, uid: String, campaignId: String, slot: String, now: Long): DemoWorld {
        require(w.students.any { it.uid == uid }) { "Estudiant no disponible." }
        val c = w.campaigns.firstOrNull { it.id == campaignId } ?: error("Campanya no disponible.")
        require(c.published && c.end > now && slot in c.slots) { "Aquesta franja no està disponible." }
        require(w.reservations.none { it.uid == uid && it.status == "reserved" }) { "Ja tens una reserva activa. Cancel·la-la abans de triar-ne una altra." }
        require(w.receipts.none { it.uid == uid && it.campaignId == campaignId }) { "Aquesta campanya ja està comptabilitzada." }
        return w.copy(reservations = w.reservations.filterNot { it.uid == uid } + DemoReservation(uid,campaignId,slot))
    }
    fun issue(w: DemoWorld, uid: String, campaignId: String, raw: String, now: Long): Pair<DemoWorld,DemoCode> {
        require(w.students.any { it.uid == uid }) { "Estudiant no disponible." }
        val c = w.campaigns.firstOrNull { it.id == campaignId } ?: error("Campanya no disponible.")
        require(c.published && c.end > now) { "Publica una campanya vigent abans d’emetre el QR." }
        require(w.receipts.none { it.uid == uid && it.campaignId == campaignId }) { "Aquesta campanya ja està comptabilitzada." }
        val code = DemoCode(QrTokens.code(raw,true),uid,campaignId,100 + (if (w.receipts.none { it.uid == uid }) 50 else 0) +
            (if (w.reservations.any { it.uid == uid && it.campaignId == campaignId && it.status == "reserved" }) 15 else 0),minOf(c.end,now+7*86400000L))
        require(w.codes.none { it.raw == code.raw })
        return w.copy(codes = w.codes + code) to code
    }
    fun redeem(w: DemoWorld, uid: String, raw: String, now: Long): Pair<DemoWorld,Int> {
        val value = QrTokens.code(raw,true)
        val c = w.codes.firstOrNull { it.raw == value && it.uid == uid } ?: error("Codi no vàlid per a aquest estudiant.")
        require(!c.used) { "Codi no vàlid o ja utilitzat." }
        require(c.expires > now) { "Aquest codi ha caducat." }
        require(w.receipts.none { it.uid == uid && it.campaignId == c.campaignId }) { "Aquesta campanya ja està comptabilitzada." }
        return w.copy(codes = w.codes.map { if (it.raw == value) it.copy(used = true) else it },
            receipts = w.receipts + DemoReceipt(uid,c.campaignId,c.points,now),
            reservations = w.reservations.map { if (it.uid == uid && it.campaignId == c.campaignId && it.status == "reserved") it.copy(status = "attended") else it }) to c.points
    }
}
