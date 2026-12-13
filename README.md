# Walky — CAR-HMS

**Système de gestion des événements de randonnée du Cairn**

Université d’Ottawa · Faculté de génie · SEG 3502 · Automne 2026 · Groupe 22

![Kotlin](https://img.shields.io/badge/Kotlin-2.3.21-7F52FF?logo=kotlin&logoColor=white)
![Java](https://img.shields.io/badge/Java-21-007396)
![Tests](https://img.shields.io/badge/Tests%20validés-77%2F77-brightgreen)
![UML](https://img.shields.io/badge/Diagrammes%20UML-29-blue)

## Présentation

Walky est un système de gestion des activités de randonnée du Cairn. Le projet met en œuvre le domaine métier et les commandes d’application selon les principes de la conception pilotée par le domaine (DDD). Ce dépôt rassemble l’implémentation Kotlin, les contrats exécutables Cucumber et la documentation du livrable 2.

## Documentation du livrable 2

| Document | Accès |
|---|---|
| Rapport de conception et d’implémentation | [Livrable 2 — Domaine](docs/livrable-2.md) |
| Diagrammes de classes et de séquence | [Index des 29 diagrammes UML](docs/uml-index.md) |
| Sources PlantUML | [diagramme/](diagramme/) |
| Images SVG | [docs/diagrams/](docs/diagrams/) |
| Vérification de l’implémentation | [Notes techniques](docs/livrable-2-implementation-notes.md) |
| Contrats exécutables | [Scénarios Cucumber](carhms/src/test/resources/contracts/) |

## Fonctionnalités

- Gestion des profils, des invitations, des adhésions et des certifications des randonneurs.
- Création, consultation, fermeture et annulation des randonnées.
- Inscriptions, annulations, gestion de la capacité et promotion de la liste d’attente.
- Consultation du catalogue des sentiers de la Commission de la capitale nationale (CCN).
- Rappels de randonnée et intégration des services de notification et de météo.

## Architecture

| Sous-domaine | Type | Responsabilité |
|---|---|---|
| HikeEvents | Cœur | Cycle de vie des randonnées, inscriptions et capacité |
| Hikers | Support | Profils, invitations, adhésions et certifications |
| Trails | Support | Catalogue externe et instantanés des sentiers |
| Notifications | Générique | Transmission des notifications |
| Weather | Générique | Prévisions météorologiques |

L’architecture distingue la couche domaine et la couche application. Les agrégats, objets-valeurs, façades, fabriques et dépôts structurent la logique métier. Les interfaces de services externes et les stubs en mémoire permettent de vérifier les comportements indépendamment de l’infrastructure de production.

```text
CAR-HMS/
├── carhms/
│   ├── src/main/kotlin/seg3x02/carhms/
│   │   ├── domain/
│   │   └── application/
│   ├── src/test/kotlin/
│   └── src/test/resources/contracts/
├── diagramme/                 # Sources PlantUML
├── docs/
│   ├── diagrams/              # Exports SVG
│   ├── livrable-2.md
│   ├── uml-index.md
│   └── livrable-2-implementation-notes.md
└── .github/workflows/
```

## Exécuter les tests

**Prérequis :** Git et JDK 21. Le Gradle Wrapper est fourni avec le projet.

```bash
git clone https://github.com/ThunderX500/CAR-HMS.git
cd CAR-HMS/carhms
./gradlew clean test
```

Sous Windows (PowerShell) :

```powershell
cd CAR-HMS\carhms
.\gradlew.bat clean test
```

Le rapport HTML des tests est généré dans `carhms/build/reports/tests/test/index.html`.

## Résultats de validation

| Indicateur | Résultat |
|---|---:|
| Tests exécutés | 100 |
| Échecs et erreurs | 0 |
| Tests ignorés | 0 |
| Scénarios de contrats Cucumber | 76 |
| Contrats de l'adaptateur web | 23 |
| Fichiers de contrats Cucumber | 19 |
| Diagrammes de classes | 5 |
| Diagrammes de séquence | 24 |
| Exports SVG validés | 29 |

[Consulter l’exécution GitHub Actions réussie](https://github.com/ThunderX500/CAR-HMS/actions/runs/47493050606).

Le périmètre vérifié couvre la logique métier, les contrats exécutables et l’adaptateur web. La persistance de production, le mécanisme d’authentification et le planificateur arrivent par la fusion des branches `livrable3-persistence-security` et `livrable3-API`.

## Adaptateur web (livrable 3)

Le backend expose les commandes de la couche applicative par un **répartiteur
générique** : un seul contrôleur, `infrastructure/web/WebController.kt`, et un
catalogue de 21 commandes, plutôt qu’une méthode par point de terminaison.

| Méthode | Chemin | Rôle |
|---|---|---|
| POST | `/api/command/{nom}` | Invoque une commande; le corps JSON porte son DTO de requête |
| GET | `/api/query/{nom}` | Invoque une lecture avec les paramètres de requête |
| GET | `/api/commands` | Décrit le catalogue, qui sert de manifeste au client Angular |

Les contrôleurs n’accèdent jamais aux dépôts ni au domaine : le catalogue ne
dépend que d’interfaces de `application.usecases`, et les résultats passent par
la fonction polymorphe `toResponse`. La règle est vérifiable :

```bash
cd carhms/src/main/kotlin/seg3x02/carhms
grep -r "import seg3x02.carhms.domain" infrastructure/web/   # aucun résultat
```

L’identité de l’appelant est toujours fournie par le serveur. Les champs
`hikerEmail`, `requestedBy`, `updatedBy`, `registeredBy`, `cancelledBy` et
`organizerEmail` sont écrasés avec le courriel authentifié avant la liaison du
DTO : un client ne peut pas se déclarer quelqu’un d’autre.

### Déclencher manuellement le planificateur

« Fermer une randonnée » et « Envoyer un rappel de randonnée » sont déclenchés
par un planificateur. Pour les exécuter sans attendre une échéance réelle, le
répartiteur les expose comme commandes d’administrateur :

```bash
curl -X POST localhost:8080/api/command/closeHike   -H 'Content-Type: application/json' -d '{"hikeId":"<id>"}'

curl -X POST localhost:8080/api/command/sendHikeReminder   -H 'Content-Type: application/json' -d '{"hikeId":"<id>"}'
```

### Activation

Le paquet est actif sous le profil Spring `web`, qui suppose la couche
applicative câblée. Sur cette branche, aucun dépôt de production n’est encore
implémenté : le contexte Spring par défaut démarre donc sans l’adaptateur, et
l’exactitude de celui-ci est établie par `WebControllerTests`. Les étapes de
fusion sont décrites dans
[`infrastructure/web/README.md`](carhms/src/main/kotlin/seg3x02/carhms/infrastructure/web/README.md).

## Équipe

| Membre | GitHub |
|---|---|
| Gregory | [ThunderX500](https://github.com/ThunderX500) |
| Richard | [AndSolofo](https://github.com/AndSolofo) |

**Professeur :** Kalonji Kalala

## Déclaration d’utilisation de l’IA

ChatGPT a contribué à l’implémentation, aux tests et à la rédaction du rapport. Aucune IA générative n’a été utilisée pour la conception ou la révision des diagrammes UML. La déclaration détaillée figure dans le [rapport de conception](docs/livrable-2.md#6-déclaration-dutilisation-de-lia-générative).

---

Projet universitaire — SEG 3502, Automne 2026.
