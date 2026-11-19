package cat.tecnocampus.bloodbag.domain

enum class ProfileStatus { LOADING, WAITING_FOR_SERVER, MISSING, READY, INVALID, ERROR }

class ExistingLeagueAccountException : IllegalStateException("Aquest compte ja té dades de la lliga. No es poden substituir ni reiniciar els punts. Torna a carregar el perfil o contacta amb l’organització.")

/** Only an acknowledged server response can authorize the initial profile form. */
data class ProfileState(
    val status: ProfileStatus = ProfileStatus.LOADING,
    val profile: Profile? = null,
    val hasExistingProfile: Boolean = false
) {
    fun receive(exists: Boolean, fromCache: Boolean, pendingWrites: Boolean, fields: Map<String, Any?>): ProfileState {
        if (pendingWrites) return this
        val parsed = if (exists) Profile.fromFields(fields) else null
        if (parsed != null) return ProfileState(ProfileStatus.READY, parsed, hasExistingProfile = true)
        // An empty or incomplete cache is not evidence that the account has no profile.
        if (fromCache) return if (profile != null) this else copy(status = ProfileStatus.WAITING_FOR_SERVER)
        if (exists || hasExistingProfile) return ProfileState(ProfileStatus.INVALID, hasExistingProfile = true)
        return ProfileState(ProfileStatus.MISSING)
    }

    fun failed(): ProfileState = if (profile != null) this else copy(status = ProfileStatus.ERROR)

    fun recheck(): ProfileState = if (profile != null) this else copy(status = ProfileStatus.LOADING)
}
