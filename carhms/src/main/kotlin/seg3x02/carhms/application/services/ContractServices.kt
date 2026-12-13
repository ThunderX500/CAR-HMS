package seg3x02.carhms.application.services

// Ports extracted from the existing Cucumber test doubles.
fun interface AdministratorService {
    fun isAdmin(email: String): Boolean
}

/**
 * Port d'authentification des comptes. Le domaine ne stocke aucun mot de passe :
 * les identifiants sont detenus par l'infrastructure (hachage, session), ce qui
 * garde les couches metier et applicative independantes du mecanisme choisi.
 */
interface CredentialService {

    /**
     * Verifie les identifiants et retourne les roles du compte, ou null si le
     * couple courriel / mot de passe est invalide. Ne distingue jamais un
     * compte inconnu d'un mot de passe errone.
     */
    fun authenticate(email: String, password: String): Set<String>?

    /** Termine la session courante du compte. */
    fun invalidate(email: String)

    companion object {
        /**
         * Implementation par defaut tant qu'aucun adaptateur de securite n'est
         * installe : aucun identifiant n'est accepte (fail closed).
         */
        val DENY_ALL: CredentialService = object : CredentialService {
            override fun authenticate(email: String, password: String): Set<String>? = null
            override fun invalidate(email: String) = Unit
        }
    }
}
