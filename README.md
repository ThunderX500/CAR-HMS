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
| Tests exécutés | 77 |
| Échecs et erreurs | 0 |
| Tests ignorés | 0 |
| Fichiers de contrats Cucumber | 19 |
| Diagrammes de classes | 5 |
| Diagrammes de séquence | 24 |
| Exports SVG validés | 29 |

[Consulter l’exécution GitHub Actions réussie](https://github.com/ThunderX500/CAR-HMS/actions/runs/47493050606).

Le périmètre vérifié couvre la logique métier et les contrats exécutables. L’authentification, le planificateur et la persistance de production ne sont pas implémentés à ce stade.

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
