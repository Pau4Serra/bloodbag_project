package cat.tecnocampus.bloodbag.domain

import org.junit.Assert.*
import org.junit.Test

class DemoEngineTest {
    private val now = 1800000000000L
    private val uid = DemoEngine.MAIN_STUDENT
    private val raw = "1234567890ABCDEF1234567890ABCDEF"
    private fun rejected(block: () -> Unit) { assertThrows(IllegalArgumentException::class.java) { block() } }
    @Test fun reservationQrRedemptionUpdatesBothTeamsAndAttendanceExactlyOnce() {
        val seed = DemoEngine.seed(now)
        val booked = DemoEngine.reserve(seed,uid,"demo-campus","10:00",now)
        val (issued,code) = DemoEngine.issue(booked,uid,"demo-campus",raw,now)
        assertEquals(165,code.points)
        val (done,points) = DemoEngine.redeem(issued,uid,QrTokens.donation(raw,true),now+1)
        assertEquals(165,points)
        assertEquals("attended",done.reservations.first { it.uid == uid }.status)
        assertEquals(165,done.receipts.filter { it.uid == uid }.sumOf { it.points })
        val profile = done.students.first { it.uid == uid }.profile
        val yearIds = done.students.filter { it.profile.yearKey == profile.yearKey }.map { it.uid }
        assertEquals(seed.receipts.filter { it.uid in yearIds }.sumOf { it.points }+165,done.receipts.filter { it.uid in yearIds }.sumOf { it.points })
        rejected { DemoEngine.redeem(done,uid,raw,now+2) }
        rejected { DemoEngine.issue(done,uid,"demo-campus","F".repeat(32),now+3) }
    }
    @Test fun wrongRecipientExpiredCodeDraftAndDuplicateReservationAreRejected() {
        val seed = DemoEngine.seed(now)
        val (issued,_) = DemoEngine.issue(seed,uid,"demo-campus",raw,now)
        assertThrows(IllegalStateException::class.java) { DemoEngine.redeem(issued,"demo-laia",raw,now+1) }
        rejected { DemoEngine.redeem(issued,uid,raw,now+8*86400000L) }
        rejected { DemoEngine.issue(seed,uid,"demo-esborrany",raw,now) }
        rejected { DemoEngine.reserve(seed,uid,"demo-campus","99:00",now) }
        val booked = DemoEngine.reserve(seed,uid,"demo-campus","10:00",now)
        rejected { DemoEngine.reserve(booked,uid,"demo-seguent","10:30",now) }
    }
    @Test fun cancelledReservationDoesNotGiveBonusAndPriorParticipantGetsNoFirstBonus() {
        val seed = DemoEngine.seed(now)
        assertEquals(150,DemoEngine.issue(seed,uid,"demo-campus",raw,now).second.points)
        assertEquals(115,DemoEngine.issue(seed,"demo-laia","demo-campus",raw,now).second.points)
        val cancelled = seed.copy(reservations = seed.reservations.map { it.copy(status = "cancelled") })
        assertEquals(100,DemoEngine.issue(cancelled,"demo-laia","demo-campus",raw,now).second.points)
    }
    @Test fun twoIssuedCodesForOneCampaignCannotDoubleCount() {
        val (first,_) = DemoEngine.issue(DemoEngine.seed(now),uid,"demo-campus",raw,now)
        val (second,_) = DemoEngine.issue(first,uid,"demo-campus","F".repeat(32),now)
        val (done,_) = DemoEngine.redeem(second,uid,raw,now+1)
        rejected { DemoEngine.redeem(done,uid,"F".repeat(32),now+2) }
    }
    @Test fun seedIsReproducibleHasEveryDegreeAndDoesNotDependOnFixedPresentationDates() {
        val seed = DemoEngine.seed(now)
        assertEquals(seed,DemoEngine.seed(now))
        assertEquals(6,seed.students.map { it.profile.degreeId }.distinct().size)
        assertTrue(seed.campaigns.filter { it.id != "demo-anterior" }.all { it.end > now })
        assertTrue(seed.receipts.none { it.uid == uid })
    }
    @Test fun previouslySeparateGroupsShareOneYearTeam() {
        val seed = DemoEngine.seed(now)
        val nursing = seed.students.filter { it.profile.degreeId == "inf" && it.profile.year == 2 }
        assertEquals(2,nursing.size)
        assertEquals(1,nursing.map { it.profile.yearKey }.distinct().size)
        val ids = nursing.map { it.uid }
        assertEquals(330,seed.receipts.filter { it.uid in ids }.sumOf { it.points })
    }
}
