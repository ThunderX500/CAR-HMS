package seg3x02.carhms.application.usecases

import seg3x02.carhms.application.dtos.queries.TrailUsageReportQuery
import seg3x02.carhms.application.dtos.responses.TrailUsageReportDTO

/**
 * Cas d'utilisation : Generer un rapport d'utilisation des sentiers
 * (Generate Trail Usage Report).
 *
 * Exclu des livrables precedents, il est requis au livrable 3. Reserve aux
 * administrateurs.
 */
interface ReportTrailUsage {

    /**
     * Agrege, par sentier et sur la periode demandee, les randonnees tenues, les
     * randonnees annulees, le nombre de participants confirmes et le taux de
     * remplissage moyen.
     */
    fun generateTrailUsageReport(query: TrailUsageReportQuery): TrailUsageReportDTO
}
