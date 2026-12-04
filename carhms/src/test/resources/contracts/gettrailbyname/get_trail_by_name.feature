Feature: Renvouier tous les trail disponible correspondant au nom
  Commande d'application: TrailApplicationService.getAllTrailByName(name)
  Cas d'utilisation: Voir tous les trails disponible avec un nom

   Scenario: CcnAPI a des trails coorspondant a un nom
  Given Des Trails data correspondant a un nom sont disponible pour recupérer
  Then Des Trails objects correspondant sont populer est  valide

  Scenario: CcnAPI return des donner vides pour nom de trail inexistant
  Given Des Trails data ne sont pas disponible pour recuperer avec un nom
  Then Un message de Information est renvouier 