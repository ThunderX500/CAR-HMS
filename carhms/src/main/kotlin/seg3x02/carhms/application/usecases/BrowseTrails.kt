package seg3x02.carhms.application.usecases

import seg3x02.carhms.application.dtos.TrailDTO
import seg3x02.carhms.application.dtos.queries.TrailByNameQuery

/**
 * Consultation du catalogue de sentiers publie par la CCN.
 *
 * Remplace l'ancien `domain.trails.TrailController`, qui placait un controleur
 * dans la couche domaine. L'interface vit ici pour que l'adaptateur web ne
 * depende que de la couche applicative.
 */
interface BrowseTrails {

    /** Liste les sentiers ou la randonnee est permise, triee par nom. */
    fun getAllTrails(): List<TrailDTO>

    /** Retourne le sentier portant ce nom, ou null s'il est introuvable. */
    fun getTrailByName(query: TrailByNameQuery): TrailDTO?
}
