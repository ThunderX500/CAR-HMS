# application.usecases

Une interface par cas d'utilisation du CAR-HMS. Chaque interface declare une
fonction par commande d'application derivee du cas d'utilisation.

| Interface          | Cas d'utilisation                        | Commandes |
| ------------------ | ---------------------------------------- | --------- |
| BrowseHikes        | Parcourir les randonnees                 | 4         |
| BrowseTrails       | Consulter le catalogue de sentiers CCN    | 2         |
| RegisterHiker      | Enregistrer un randonneur                | 1         |
| SignUpForHike      | S'inscrire a une randonnee               | 1         |
| CancelSignUp       | Annuler une inscription                  | 2         |
| UpdateHiker        | Mettre a jour un randonneur              | 4         |
| CloseHike          | Fermer une randonnee                     | 1         |
| SendHikeReminder   | Envoyer un rappel de randonnee           | 1         |
| CreateHike         | Creer une randonnee                      | 1         |
| CancelHike         | Annuler une randonnee                    | 1         |
| ManageSession      | Se connecter / Se deconnecter            | 2         |
| ReportTrailUsage   | Generer un rapport d'utilisation         | 1         |

## Livrable 3

Les trois cas d'utilisation exclus des livrables precedents sont desormais
declares : `ManageSession` (Sign In, Sign Out) et `ReportTrailUsage`
(Generate Trail Usage Report).

Les types de retour provisoires (`Any`) sont remplaces par les types precis que
`ContractUseCases` produisait deja. Les interfaces parlent donc le langage du
domaine, ce que la couche applicative a le droit de faire.

Les DTO de reponse se trouvent dans `application.dtos.responses` et forment la
frontiere web : l'adaptateur `infrastructure.web` ne nomme que ces types. La
fonction polymorphe `toResponse` y convertit n'importe quel resultat de
commande, de sorte qu'aucune conversion par commande n'est necessaire.

`BrowseTrails` remplace l'ancien `domain.trails.TrailController`, qui placait un
controleur dans la couche domaine.
