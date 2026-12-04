Feature: Renvouier tous les trail disponible
  Commande d'application: TrailApplicationService.getAllTrails()
  Cas d'utilisation: Voir tous les trails disponible

  Scenario: CcnAPI retourne tous les trails pour voire
  Given Des Trails data sont disponible pour recupérer
  Then Des Trails objects sont populer est valide

  Scenario: CcnAPI return des donner vides
  Given Dest Trails data ne sont pas disponible pour recuoperer
  Then Un message de Warning est renvouier 
