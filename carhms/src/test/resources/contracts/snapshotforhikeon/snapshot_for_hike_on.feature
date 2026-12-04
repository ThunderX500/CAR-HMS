Feature: Renvouier tous les trailsnapshot disponible correspondant au nom est date
  Commande d'application: TrailApplicationService.snapshotForHikeOn(trailName,date)
  Cas d'utilisation: Voir tous les trailsnapshot disponible

  Scenario: Des trails snapshot sont disponible
  Given Des Trails snapshot sont disponible a un nom et un date
  Then Des Trails sont retourner

  Scenario: Sentier inconnu ou introuvable
    Given Aucun sentier n'existe pour un nom donné et une date
    Then Un message est journalisé pour indiquer que le sentier est inconnu
    And Aucune erreur n'est levée

  Scenario: La randonnée n'est pas permise sur le sentier
    Given Un sentier existe pour un nom donné
    And La randonnée n'est pas permise sur ce sentier
    Then Un message est journalisé pour indiquer que la randonnée n'est pas permise
    And Aucune erreur n'est levée

  Scenario: La date est en dehors de la saison d'ouverture
    Given Un sentier existe pour un nom donné et la randonnée y est permise
    And La date est en dehors de la saison d'ouverture du sentier
    Then Un message est journalisé pour indiquer que la date est hors saison
    And Aucune erreur n'est levée