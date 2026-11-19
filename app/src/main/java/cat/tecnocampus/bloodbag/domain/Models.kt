package cat.tecnocampus.bloodbag.domain

fun yearLabel(year: Int) = "${year}${when (year) { 1, 3 -> "r"; 2 -> "n"; else -> "t" }} curs"

data class Profile(val name: String, val email: String, val degreeId: String, val year: Int) {
    val yearLabel get() = yearLabel(year)
    val yearKey get() = "$degreeId-$year"

    companion object {
        fun fromFields(fields: Map<String, Any?>): Profile? {
            val name = fields["name"] as? String ?: return null
            val email = fields["email"] as? String ?: return null
            val degree = fields["degreeId"] as? String ?: return null
            val year = when (val value = fields["year"]) {
                is Long -> value.takeIf { it in 1L..4L }?.toInt()
                is Int -> value.takeIf { it in 1..4 }
                else -> null
            } ?: return null
            if (name.isBlank() || name.length > 60 || email.isBlank() || degree.isBlank()) return null
            return Profile(name, email, degree, year)
        }
    }
}

object AccountValidation {
    fun validInstitutionalEmail(email: String): Boolean = Regex("^[A-Za-z0-9.!#$%&'*+/=?^_`{|}~-]+@(?:edu\\.)?tecnocampus\\.cat$", RegexOption.IGNORE_CASE).matches(email.trim())
}
