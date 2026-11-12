package cat.tecnocampus.bloodbag.domain

import java.net.URI
import java.util.Locale

/** QR data is an identifier or recipient-bound token, never a trusted points value. */
object QrTokens {
    fun student(uid: String, demo: Boolean = false) = "bloodbag://${if (demo) "demo-student" else "student"}/v1/$uid"
    fun donation(code: String, demo: Boolean = false) = "bloodbag://${if (demo) "demo-donation" else "donation"}/v1/${code.uppercase(Locale.ROOT)}"
    private fun payload(raw: String, host: String): String {
        val uri = runCatching { URI(raw.trim()) }.getOrNull()
        require(uri != null && uri.scheme == "bloodbag" && uri.host == host && uri.port == -1 && uri.userInfo == null
            && uri.query == null && uri.fragment == null && uri.path.startsWith("/v1/")) { "Aquest QR no correspon a aquest entorn de Bloodbag." }
        return uri.path.removePrefix("/v1/")
    }
    fun studentId(raw: String, demo: Boolean = false): String = payload(raw, if (demo) "demo-student" else "student").also {
        require(it.matches(Regex("^[A-Za-z0-9_-]{1,128}$"))) { "QR d’estudiant incorrecte." }
    }
    fun code(raw: String, demo: Boolean = false): String {
        val value = if (raw.trim().startsWith("bloodbag:")) payload(raw, if (demo) "demo-donation" else "donation") else raw.trim()
        return value.uppercase(Locale.ROOT).also { require(it.matches(Regex("^[A-F0-9]{32}$"))) { "Escaneja el QR de donació o introdueix els 32 caràcters del codi personal." } }
    }
}
