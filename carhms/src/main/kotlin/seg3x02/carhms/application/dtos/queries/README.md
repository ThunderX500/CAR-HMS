# application.dtos.queries

DTO de requete utilises pour invoquer les commandes d'application declarees dans
application.usecases. Un DTO par commande, sauf listOpenHikes() qui ne prend
aucun parametre.

| DTO                               | Commande d'application                        |
| --------------------------------- | --------------------------------------------- |
| SearchHikesQuery                  | BrowseHikes.searchHikes                       |
| HikeDetailsQuery                  | BrowseHikes.viewHikeDetails                   |
| MatchingHikesQuery                | BrowseHikes.listHikesMatchingSkillLevel       |
| RegisterHikerQuery                | RegisterHiker.registerHiker                   |
| SignUpForHikeQuery                | SignUpForHike.signUpForHike                   |
| HikerSignUpsQuery                 | CancelSignUp.listHikerSignUps                 |
| CancelSignUpQuery                 | CancelSignUp.cancelSignUp                     |
| HikerDetailsQuery                 | UpdateHiker.viewHikerDetails                  |
| UpdateHikerInfoQuery              | UpdateHiker.updateHikerInfo                   |
| UpdateMembershipStatusQuery       | UpdateHiker.updateMembershipStatus            |
| RegisterLeaderCertificationQuery  | UpdateHiker.registerLeaderCertification       |
| CloseHikeQuery                    | CloseHike.closeHike                           |
| SendHikeReminderQuery             | SendHikeReminder.sendHikeReminder             |
| CreateHikeQuery                   | CreateHike.createHike                         |
| CancelHikeQuery                   | CancelHike.cancelHike                         |
| TrailByNameQuery                  | BrowseTrails.getTrailByName                   |
| SignInQuery                       | ManageSession.signIn                          |
| SignOutQuery                      | ManageSession.signOut                         |
| TrailUsageReportQuery             | ReportTrailUsage.generateTrailUsageReport     |

Les valeurs enumerees du domaine (difficulte, niveau d'habilete, niveau
d'organisateur, statut d'adhesion) sont transportees comme String; la couche
applicative les convertit et refuse les libelles inconnus. Les DTO de reponse
les restituent sous la forme { code, label } (voir application.dtos.responses).

Les champs qui portent l'identite de l'appelant (hikerEmail, requestedBy,
updatedBy, registeredBy, cancelledBy, organizerEmail, email) sont ecrases par
l'adaptateur web avec le courriel authentifie : un client ne peut jamais se
declarer quelqu'un d'autre. Voir CommandCatalog dans infrastructure.web.
