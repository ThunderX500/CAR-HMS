# Notes d'implémentation — Livrable 2

Ce document de travail ne remplace pas le rapport de conception du groupe.

## Déclaration d'utilisation de l'IA générative

ChatGPT (GPT-6.2) a été utilisé pour transposer les comportements déjà présents dans les contrats et les définitions d'étapes du groupe vers l'implémentation Kotlin des interfaces du livrable 1, extraire les interfaces des services externes existants et adapter les définitions d'étapes Cucumber pour appeler les commandes d'application. Les fabriques existantes ont également été converties en interfaces et leurs implémentations ont été déplacées vers les stubs de test conformément aux consignes. Les fichiers ont été examinés statiquement. La compilation Kotlin et les tests Gradle ont ensuite été vérifiés par GitHub Actions : le job a terminé avec succès (`BUILD SUCCESSFUL`). Les 19 fichiers de contrats ont aussi fait l'objet d'une vérification statique de correspondance des étapes. Le groupe doit vérifier la conformité de l'implémentation à sa conception.

Les diagrammes UML, les agrégats, les réalisations de cas d'utilisation de niveaux 1 et 2 et les décisions de conception doivent être réalisés et validés par le groupe, sans IA générative.

## Vérification à effectuer

Depuis le dossier carhms : `./gradlew test` (Windows : `gradlew.bat test`). Vérifier les contrats Cucumber et les résultats de compilation. Vérifier aussi le modèle et le code avec les diagrammes du groupe. La gestion des identifiants d'authentification n'est pas implémentée ici; le vocabulaire et les signatures des événements de domaine doivent être validés avec la conception du groupe.

## Mise à jour de l'intégration

L'IA a également ajouté le mécanisme technique d'émission des changements d'état déjà décrits dans les postconditions du livrable 1 et un stub d'enregistrement. Les diagrammes du groupe ont été copiés sans modification. Le contrat de rappel est conservé tant que la solution de référence ne justifie pas sa suppression. Le workflow de vérification a été créé après le début de l'implémentation; il ne constitue pas une preuve du bonus TDD.

## Preuve d'exécution

- [Exécution GitHub Actions réussie](https://github.com/ThunderX500/CAR-HMS/actions/runs/47460904525) : compilation Kotlin, compilation des tests et `./gradlew test`, avec rapport de tests archivé.
- [Rapport des tests (artefact)](https://github.com/ThunderX500/CAR-HMS/actions/runs/47460904525/artifacts/15906404468).
- Le workflow initial a servi à la vérification unique de la demande de fusion; le workflow final est uniquement manuel (`workflow_dispatch`). Aucun bonus TDD n'est revendiqué : le workflow a été ajouté après l'implémentation.
- Le rapport d'exécution vérifie le code à la révision `43bc70ea6de0041ef80894919e3f89634f10dca6`; les changements suivants concernent seulement cette note et le déclencheur du workflow.

## Vérification finale du code

L'IA a corrigé la transmission de la date de randonnée au service météorologique et ajouté la validation de la description. Les contrats vérifient désormais les émissions d'événements pour les transitions principales, l'absence d'événements lors des commandes refusées et la position annoncée dans le courriel de liste d'attente. Le workflow vérifie également le nombre de tests réellement exécutés. Aucun diagramme UML n'a été modifié.

### Résultat final de vérification

- [Exécution finale GitHub Actions](https://github.com/ThunderX500/CAR-HMS/actions/runs/47480732528) : `BUILD SUCCESSFUL` en 44 secondes; 75 tests exécutés, 0 échec, 0 ignoré. Les 19 fichiers de contrats ont été conservés.
- [Artefact du rapport de tests](https://github.com/ThunderX500/CAR-HMS/actions/runs/47480732528/artifacts/15915922442).
- Révision vérifiée : `f0288542194197fdbad0e18ff27be724d9589a81`. La révision suivante ne modifie que la documentation et rétablit le déclenchement manuel du workflow.
- Aucun bonus TDD n'est revendiqué. L'alignement des événements et des façades avec la conception UML finale reste à valider par l'équipe.

## Mise à jour UML

Voir [l'index des diagrammes et la déclaration complémentaire](uml-index.md). Les diagrammes ont été corrigés avec l'assistance de ChatGPT selon l'autorisation rapportée par l'étudiant; les sources Kotlin n'ont pas été modifiées pendant cette étape.

## Révision de conformité du modèle et des réalisations

Références HikerId, création de SignUp par fabrique, agrégat Invitation et événement InvitationConsumed, cohérence des enregistrements d'audit, multiplicités et diagrammes de réalisation révisés avec assistance IA. Deux tests de régression ont été ajoutés; les 19 contrats sont conservés. [Exécution GitHub Actions](https://github.com/ThunderX500/CAR-HMS/actions/runs/47493050606) : 77 tests, 0 échec, 0 erreur, 0 ignoré; 29 diagrammes SVG validés. Révision vérifiée : `74f6dd866900f9c958af7f7e816dcf6842b45b79`. Le workflow temporaire a été retiré; le workflow de vérification manuel demeure. Aucun bonus TDD revendiqué.
