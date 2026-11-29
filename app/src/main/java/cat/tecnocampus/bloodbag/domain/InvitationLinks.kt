package cat.tecnocampus.bloodbag.domain

import java.net.URI

object InvitationLinks {
    private const val productionOrigin = "https://bloodbag-project.web.app"
    private val codePattern = Regex("[A-Za-z0-9_-]{22}")
    private val pathPattern = Regex("/i/([A-Za-z0-9_-]{22})/?")

    fun url(code: String, origin: String = productionOrigin): String {
        require(codePattern.matches(code))
        return "$origin/i/$code"
    }

    fun parse(input: String, origin: String = productionOrigin): String? {
        val text = input.trim()
        if (codePattern.matches(text)) return text
        val uri = runCatching { URI(text) }.getOrNull() ?: return null
        val expected = URI(origin)
        if (uri.scheme != expected.scheme || uri.rawAuthority != expected.rawAuthority) return null
        return pathPattern.matchEntire(uri.rawPath.orEmpty())?.groupValues?.get(1)
    }

    fun parseLaunchUrl(input: String, origin: String): String? {
        val uri = runCatching { URI(input) }.getOrNull() ?: return null
        if (origin == productionOrigin && uri.scheme == "bloodbag" && uri.rawAuthority == "invite" &&
            uri.rawQuery == null && uri.rawFragment == null) {
            return pathPattern.matchEntire(uri.rawPath.orEmpty())?.groupValues?.get(1)
        }
        return if (uri.isAbsolute) parse(input, origin) else null
    }
}
