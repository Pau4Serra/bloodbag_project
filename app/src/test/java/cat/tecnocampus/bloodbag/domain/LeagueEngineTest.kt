package cat.tecnocampus.bloodbag.domain

import java.time.LocalDate
import org.junit.Assert.*
import org.junit.Test

class LeagueEngineTest {
    private val initial = AppState(profile = Profile())
    private val today = LocalDate.of(2026, 11, 11)

    @Test fun `institutional email validates exact domain`() {
        assertTrue(LeagueEngine.validInstitutionalEmail("pau@tecnocampus.cat"))
        assertTrue(LeagueEngine.validInstitutionalEmail(" Pau@TecnoCampus.cat "))
        assertTrue(LeagueEngine.validInstitutionalEmail("pserrac@edu.tecnocampus.cat"))
        assertFalse(LeagueEngine.validInstitutionalEmail("pau@edu.tecnocampus.cat.evil.com"))
        assertFalse(LeagueEngine.validInstitutionalEmail("pau@gmail.com"))
        assertFalse(LeagueEngine.validInstitutionalEmail("pau@tecnocampus.cat.evil.com"))
        assertFalse(LeagueEngine.validInstitutionalEmail("@tecnocampus.cat"))
        assertFalse(LeagueEngine.validInstitutionalEmail("p au@tecnocampus.cat"))
    }
    @Test fun `blood group bonus cannot be farmed by editing or clearing`() {
        val state = LeagueEngine.updateBloodGroup(initial, "A+", today)
        val cleared = LeagueEngine.updateBloodGroup(state, "No ho sé", today)
        val changed = LeagueEngine.updateBloodGroup(cleared, "O−", today)
        assertEquals(10, changed.points)
        assertEquals(1, changed.movements.size)
    }
    @Test fun `first donation awards one bonus and duplicate campaign cannot be redeemed`() {
        val result = LeagueEngine.redeem(initial, " demo-2026 ", today)
        assertTrue(result.success)
        assertEquals(150, result.state.points)
        assertFalse(LeagueEngine.redeem(result.state, "DEMO-2026", today).success)
        assertFalse(LeagueEngine.redeem(result.state, "DEMO-TCM26", today).success)
        assertEquals(1, result.state.donations.size)
    }
    @Test fun `reservation awards no points until attendance is validated`() {
        val reserved = LeagueEngine.reserve(initial, "campus-tardor", "10:00").state
        assertEquals(0, reserved.points)
        assertFalse(LeagueEngine.reserve(reserved, "campus-hivern", "10:00").success)
        val result = LeagueEngine.redeem(reserved, "DEMO-2026", today)
        assertEquals(165, result.state.points)
        assertNull(result.state.reservation)
    }
    @Test fun `existing donor receives no first lifetime bonus`() {
        assertEquals(100, LeagueEngine.redeem(initial.copy(firstEverDonation = false), "DEMO-2026", today).state.points)
    }
    @Test fun `invalid code and invalid slot leave state unchanged`() {
        assertEquals(initial, LeagueEngine.redeem(initial, "INVALID", today).state)
        assertEquals(initial, LeagueEngine.reserve(initial, "campus-tardor", "18:00").state)
    }
    @Test fun `weighted degree and absolute year rankings include earned points`() {
        val state = LeagueEngine.redeem(initial, "DEMO-2026", today).state
        val degree = LeagueEngine.ranking(state, false).first { it.isMine }
        assertEquals(4290, degree.points)
        assertEquals(4290.0 / 360, degree.score, 0.0001)
        assertEquals(1630, LeagueEngine.ranking(state, true).first { it.isMine }.points)
        val newYear = state.copy(profile = Profile(degreeId = "av", year = 1))
        assertEquals(150, LeagueEngine.ranking(newYear, true).first { it.isMine }.points)
    }
    @Test fun `year team keys distinguish degrees and years without a group`() {
        assertEquals("info-4", Profile().yearKey)
        assertNotEquals(Profile().yearKey, Profile(year = 3).yearKey)
        assertNotEquals(Profile().yearKey, Profile(degreeId = "inf").yearKey)
        assertEquals(listOf("1r curs", "2n curs", "3r curs", "4t curs"), (1..4).map(::yearLabel))
    }
}
