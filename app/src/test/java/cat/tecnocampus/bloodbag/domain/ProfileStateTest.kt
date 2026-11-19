package cat.tecnocampus.bloodbag.domain

import org.junit.Assert.*
import org.junit.Test

class ProfileStateTest {
    private val fields = mapOf("name" to "Student", "email" to "student@edu.tecnocampus.cat", "degreeId" to "info", "year" to 4L)
    private fun ProfileState.server(exists: Boolean, data: Map<String, Any?> = fields) = receive(exists, false, false, data)

    @Test fun emptyColdCacheWaitsForServerInsteadOfOpeningRegistration() {
        val state = ProfileState().receive(false, true, false, emptyMap())
        assertEquals(ProfileStatus.WAITING_FOR_SERVER, state.status)
        assertNull(state.profile)
        assertEquals(ProfileStatus.READY, state.server(true).status)
    }
    @Test fun onlyConfirmedServerAbsenceAuthorizesRegistration() {
        assertEquals(ProfileStatus.MISSING, ProfileState().server(false).status)
        assertEquals(ProfileStatus.WAITING_FOR_SERVER, ProfileState().receive(false, true, false, emptyMap()).status)
    }
    @Test fun malformedServerDocumentIsNotTreatedAsANewAccount() {
        val invalid = ProfileState().server(true, fields - "year")
        assertEquals(ProfileStatus.INVALID, invalid.status)
        assertEquals(ProfileStatus.INVALID, invalid.server(false).status)
        assertEquals(ProfileStatus.INVALID, invalid.recheck().server(false).status)
        assertEquals(ProfileStatus.READY, invalid.server(true).status)
    }
    @Test fun malformedCacheWaitsUntilServerCanRepairIt() {
        val state = ProfileState().receive(true, true, false, fields - "degreeId")
        assertEquals(ProfileStatus.WAITING_FOR_SERVER, state.status)
        assertEquals(ProfileStatus.READY, state.server(true).status)
    }
    @Test fun pendingLocalWritesCannotConfirmEitherExistenceOrAbsence() {
        for (exists in listOf(true, false)) {
            assertEquals(ProfileState(), ProfileState().receive(exists, false, true, fields))
        }
    }
    @Test fun cachedValidProfileCanBeDisplayedWithoutWaitingForNetwork() {
        val state = ProfileState().receive(true, true, false, fields)
        assertEquals(ProfileStatus.READY, state.status)
        assertEquals("info-4", state.profile!!.yearKey)
    }
    @Test fun retryNetworkFailureAndEmptyCacheCannotForgetAnExistingProfile() {
        val ready = ProfileState().server(true)
        assertEquals(ready, ready.recheck())
        assertEquals(ready, ready.failed())
        assertEquals(ready, ready.receive(false, true, false, emptyMap()))
    }
    @Test fun deletedKnownProfileNeverReopensRegistrationEvenAfterRepeatedEvents() {
        val deleted = ProfileState().server(true).server(false)
        assertEquals(ProfileStatus.INVALID, deleted.status)
        assertEquals(ProfileStatus.INVALID, deleted.server(false).status)
        assertEquals(ProfileStatus.INVALID, deleted.failed().recheck().server(false).status)
    }
    @Test fun readFailureIsAnErrorNotAMissingAccount() {
        assertEquals(ProfileStatus.ERROR, ProfileState().failed().status)
        assertEquals(ProfileStatus.LOADING, ProfileState().failed().recheck().status)
    }
    @Test fun receivingCreatedProfileClosesRegistrationAndFreshAccountStateDoesNotReuseIt() {
        val created = ProfileState().server(false).server(true)
        assertEquals(ProfileStatus.READY, created.status)
        assertEquals(ProfileStatus.LOADING, ProfileState().status)
        assertNull(ProfileState().profile)
    }
    @Test fun profileParserRejectsMissingInvalidAndOverflowingYearsWithoutInventingDefaults() {
        for (year in listOf(null, 0L, 5L, Long.MAX_VALUE, "4", 4.0)) {
            assertNull(Profile.fromFields(fields + ("year" to year)))
        }
        assertNull(Profile.fromFields(fields + ("name" to "")))
        assertNull(Profile.fromFields(fields - "email"))
        assertNull(Profile.fromFields(fields - "degreeId"))
        for (year in 1L..4L) assertEquals(year.toInt(), Profile.fromFields(fields + ("year" to year))!!.year)
    }
    @Test fun yearLabelsAndKeysDependOnlyOnDegreeAndYear() {
        assertEquals(listOf("1r curs", "2n curs", "3r curs", "4t curs"), (1..4).map(::yearLabel))
        assertEquals("info-4", Profile.fromFields(fields)!!.yearKey)
        assertEquals("inf-4", Profile.fromFields(fields + ("degreeId" to "inf"))!!.yearKey)
    }
    @Test fun institutionalEmailRequiresAnExactCampusDomain() {
        for (email in listOf("student@edu.tecnocampus.cat", " Staff@TecnoCampus.cat ")) assertTrue(AccountValidation.validInstitutionalEmail(email))
        for (email in listOf("student@gmail.com", "a@edu.tecnocampus.cat.evil.com", "@tecnocampus.cat", "a b@tecnocampus.cat")) assertFalse(AccountValidation.validInstitutionalEmail(email))
    }
}
