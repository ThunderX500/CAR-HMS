package seg3x02.carhms.application.usecases

import seg3x02.carhms.application.dtos.queries.SignInQuery
import seg3x02.carhms.application.dtos.queries.SignOutQuery
import seg3x02.carhms.application.dtos.responses.SessionDTO

/**
 * Cas d'utilisation : Se connecter / Se deconnecter (Sign In / Sign Out).
 *
 * Exclus des livrables precedents, ils sont requis au livrable 3. Le mecanisme
 * d'authentification lui-meme reste dans l'infrastructure, derriere le port
 * `CredentialService` : la couche applicative ne connait que le resultat.
 */
interface ManageSession {

    /**
     * Verifie les identifiants et ouvre une session. Retourne les roles du
     * compte; refuse sans distinguer un compte inconnu d'un mot de passe errone.
     */
    fun signIn(query: SignInQuery): SessionDTO

    /** Termine la session courante du compte. */
    fun signOut(query: SignOutQuery): SessionDTO
}
