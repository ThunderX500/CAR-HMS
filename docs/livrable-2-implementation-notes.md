# Notes d'implémentation — Livrable 2

Ce document de travail ne remplace pas le rapport de conception du groupe.

La déclaration d’utilisation de l’IA générative figure dans la [section 6 du rapport](livrable-2.md#6-déclaration-dutilisation-de-lia-générative).

## Vérification à effectuer

Depuis le dossier carhms : `./gradlew test` (Windows : `gradlew.bat test`). Vérifier les contrats Cucumber et les résultats de compilation. Vérifier aussi le modèle et le code avec les diagrammes du groupe. La gestion des identifiants d'authentification n'est pas implémentée ici; le vocabulaire et les signatures des événements de domaine doivent être validés avec la conception du groupe.

## Mise à jour de l'intégration

Le mécanisme technique d'émission des changements d'état déjà décrits dans les postconditions du livrable 1 a été ajouté, ainsi qu'un stub d'enregistrement. Les versions initiales des diagrammes ont été réalisées par les membres de l'équipe. Le contrat de rappel est conservé tant que la solution de référence ne justifie pas sa suppression. Le workflow de vérification a été créé après le début de l'implémentation; il ne constitue pas une preuve du bonus TDD.

## Preuve d'exécution

- [Exécution GitHub Actions réussie](https://github.com/ThunderX500/CAR-HMS/actions/runs/47460904525) : compilation Kotlin, compilation des tests et `./gradlew test`, avec rapport de tests archivé.
- [Rapport des tests (artefact)](https://github.com/ThunderX500/CAR-HMS/actions/runs/47460904525/artifacts/15906404468).
- Le workflow initial a servi à la vérification unique de la demande de fusion; le workflow final est uniquement manuel (`workflow_dispatch`). Aucun bonus TDD n'est revendiqué : le workflow a été ajouté après l'implémentation.
- Le rapport d'exécution vérifie le code à la révision `43bc70ea6de0041ef80894919e3f89634f10dca6`; les changements suivants concernent seulement cette note et le déclencheur du workflow.

## Vérification finale du code

La transmission de la date de randonnée au service météorologique a été corrigée et la validation de la description a été ajoutée. Les contrats vérifient désormais les émissions d'événements pour les transitions principales, l'absence d'événements lors des commandes refusées et la position annoncée dans le courriel de liste d'attente. Le workflow vérifie également le nombre de tests réellement exécutés. Aucun diagramme UML n'a été modifié.

### Résultat final de vérification

- [Exécution finale GitHub Actions](https://github.com/ThunderX500/CAR-HMS/actions/runs/47480732528) : `BUILD SUCCESSFUL` en 44 secondes; 75 tests exécutés, 0 échec, 0 ignoré. Les 19 fichiers de contrats ont été conservés.
- [Artefact du rapport de tests](https://github.com/ThunderX500/CAR-HMS/actions/runs/47480732528/artifacts/15915922442).
- Révision vérifiée : `f0288542194197fdbad0e18ff27be724d9589a81`. La révision suivante ne modifie que la documentation et rétablit le déclenchement manuel du workflow.
- Aucun bonus TDD n'est revendiqué. L'alignement des événements et des façades avec la conception UML finale reste à valider par l'équipe.

## Mise à jour UML

Les diagrammes révisés et leurs exports sont répertoriés dans [l'index des diagrammes](uml-index.md). La déclaration d’utilisation de l’IA et la précision concernant les diagrammes UML figurent dans la section 6 du rapport. Les sources Kotlin n'ont pas été modifiées pendant cette étape.

## Révision de conformité du modèle et des réalisations

Références HikerId, création de SignUp par fabrique, agrégat Invitation et événement InvitationConsumed, cohérence des enregistrements d'audit, multiplicités et diagrammes de réalisation révisés. Deux tests de régression ont été ajoutés; les 19 contrats sont conservés. [Exécution GitHub Actions](https://github.com/ThunderX500/CAR-HMS/actions/runs/47493050606) : 77 tests, 0 échec, 0 erreur, 0 ignoré; 29 diagrammes SVG validés. Révision vérifiée : `74f6dd866900f9c958af7f7e816dcf6842b45b79`. Le workflow temporaire a été retiré; le workflow de vérification manuel demeure. Aucun bonus TDD revendiqué.
