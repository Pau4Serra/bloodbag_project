package cat.tecnocampus.bloodbag.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class InvitationLinksTest {
    private val code = "ABCDEFGHIJKLMNOPQRSTUV"

    @Test fun acceptsSharedUrlAndManualCode() {
        assertEquals(code, InvitationLinks.parse(" $code "))
        assertEquals(code, InvitationLinks.parse(InvitationLinks.url(code)))
        assertEquals(code, InvitationLinks.parse(InvitationLinks.url(code) + "?campaign=1"))
    }

    @Test fun rejectsNonVerifiedOriginsAndInvalidPaths() {
        assertNull(InvitationLinks.parse("http://bloodbag-project.web.app/i/$code"))
        assertNull(InvitationLinks.parse("https://bloodbag-project.web.app.example/i/$code"))
        assertNull(InvitationLinks.parse("https://example@bloodbag-project.web.app/i/$code"))
        assertNull(InvitationLinks.parse("https://bloodbag-project.web.app/i/$code/other"))
        assertNull(InvitationLinks.parse("https://bloodbag-project.web.app/i/%41${code.drop(1)}"))
    }

    @Test fun acceptsEmulatorUrlsOnlyWhenTheTestOriginIsConfigured() {
        val emulator = "http://10.0.2.2:5000"
        val link = InvitationLinks.url(code, emulator)
        assertEquals(code, InvitationLinks.parse(link, emulator))
        assertNull(InvitationLinks.parse(link))
        assertNull(InvitationLinks.parse(InvitationLinks.url(code), emulator))
        assertNull(InvitationLinks.parse("http://10.0.2.2:5001/i/$code", emulator))
    }

    @Test fun acceptsTheBrowserFallbackOnlyForTheExactProductionAppRoute() {
        val production = "https://bloodbag-project.web.app"
        val fallback = "bloodbag://invite/i/$code"
        assertEquals(code, InvitationLinks.parseLaunchUrl(fallback, production))
        assertEquals(code, InvitationLinks.parseLaunchUrl(InvitationLinks.url(code), production))
        assertNull(InvitationLinks.parseLaunchUrl(fallback, "http://10.0.2.2:5000"))
        assertNull(InvitationLinks.parseLaunchUrl("bloodbag://example@invite/i/$code", production))
        assertNull(InvitationLinks.parseLaunchUrl("$fallback?other=1", production))
        assertNull(InvitationLinks.parseLaunchUrl(code, production))
    }
}
