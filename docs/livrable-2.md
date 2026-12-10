# Walky — Livrable 2 : Domaine

**Université d’Ottawa — Faculté de génie**

**Groupe 22 | CAR-HMS | SEG 3502 | Automne 2026**

**Professeur :** Kalonji Kalala
**Date du document :** 5 décembre 2026

| Membre | Numéro étudiant | Compte GitHub |
|---|---|---|
| Gregory | 3004123 | [ThunderX500](https://github.com/ThunderX500) |
| Richard | 30042321 | [AndSolofo](https://github.com/AndSolofo) |

## Sommaire exécutif

Ce document présente la conception tactique et l’implémentation du domaine de Walky à l’intention du professeur et de l’équipe de développement. Il expose les décisions de conception, les cinq sous-domaines et les réalisations des cas d’utilisation, puis documente la vérification des contrats Cucumber et l’utilisation de l’IA générative.

## 1. Description de l’équipe et des rôles

La réalisation du livrable s’est organisée autour de deux ensembles de travaux complémentaires : l’élaboration initiale du domaine et des contrats exécutables, puis leur intégration, leur enrichissement et leur vérification finale.

| Membre | Compte GitHub | Contributions au livrable 2 |
|---|---|---|
| Gregory | ThunderX500 | Implémentation des commandes d’application Kotlin et raccordement aux façades du domaine; conversion des fabriques en interfaces et développement des stubs; raccordement et renforcement des contrats Cucumber; intégration des événements de domaine et vérification des transitions; correction de la date météorologique, des validations et de la liste d’attente; configuration et exécution des vérifications GitHub Actions; intégration des diagrammes UML, export SVG et préparation du rapport. |
| Richard | AndSolofo | Mise en place du projet Kotlin et des premiers contrats; développement initial des sous-domaines des randonneurs, des événements de randonnée et des sentiers; implémentation des objets-valeurs, entités, façades et logique métier initiales; développement des définitions d’étapes Cucumber et des contrats et tests du catalogue CCN; réalisation des premières versions des diagrammes de classes et des diagrammes de séquence de niveaux 1 et 2, y compris les scénarios alternatifs et d’erreur. |

La répartition des travaux repose sur la complémentarité entre la construction initiale du modèle de domaine et la finalisation des commandes, de l’intégration, des tests et de la documentation. Les contributions sont documentées dans [l’historique des commits du dépôt](https://github.com/ThunderX500/CAR-HMS/commits/main/).

## 2. Hypothèses et décisions de conception

### 2.1 Hypothèses reprises du livrable 1

- Les invitations sont émises hors du système; le code est utilisable une seule fois et associé au courriel. Il est consommé après la création réussie.
- Le système conserve le statut d’adhésion, sans gérer le paiement ni le renouvellement.
- La décharge est obligatoire; le nom d’un tuteur légal est requis pour un mineur de moins de 18 ans.
- Les données de sentiers viennent de la CCN. Le sentier doit permettre la randonnée et être ouvert à la date prévue.
- Les notifications passent par un service externe; un rappel reste possible sans données météo.
- La randonnée terminée est un état dérivé d’une date passée et d’un statut non annulé.

### 2.2 Choix tactiques

| Décision | Justification et impact |
|---|---|
| Agrégat HikeEvent | Racine HikeEvent, entité SignUp, contrôle conjoint du cycle de vie, de la capacité, de l’historique et de la liste d’attente. |
| Agrégat Hiker | Racine Hiker, informations personnelles, décharge, adhésion et certification. |
| Agrégat Invitation | Identité InvitationId distincte du code secret; courriel et état de consommation; InvitationRepository assure le stockage. L’émission initiale du code est hors périmètre. |
| Identifiants et instantané | HikeEventId, SignUpId et HikerId typés; références interagrégats par HikerId; courriel et nom affiché conservés comme instantanés de contact et d’affichage; TrailSnapshot immuable. |
| Catalogue CCN | Trail identifié par le nom dans un catalogue externe en lecture seule; aucune persistance locale des données CCN. |
| Façades et services | HikerFacade, HikeEventsFacade et TrailApplicationService; services externes sous forme d’interfaces. |
| Fabriques et dépôts | Interfaces de domaine et stubs en mémoire; HikeEventsFactory crée HikeEvent et SignUp. La racine HikeEvent valide les invariants et détermine le statut avant de déléguer la création de SignUp. |
| Temps et transitions | Clock injecté; date limite au plus deux semaines avant la randonnée, sans dépasser la date de la randonnée; fermeture automatique par ActorRef.process. |
| Inscription et priorité | Capacité positive, une inscription active par randonneur et par randonnée, attente chronologique, promotion du premier après libération d’une place confirmée. |
| Événements | DomainEventEmitter reçoit DomainStateChange après sauvegarde; création et changements d’état effectifs des randonnées, inscriptions, profils, adhésions, certifications et invitations. Les commandes sans changement n’ajoutent pas d’enregistrement d’audit. Le code secret d’invitation n’est pas publié dans les événements. |
| Autorisations | Propriétaire ou administrateur pour les informations personnelles; administration pour adhésion et certification. Les commandes refusées ne produisent pas de changement métier. |
| Rappels | La veille, inscrits confirmés seulement; pluie ou neige ajoutent un avertissement. Prévision demandée pour le jour de la randonnée. |

### 2.3 Périmètre et limites de l’implémentation

Les références aux randonneurs et organisateurs dans HikeEvent utilisent HikerId, sans association directe à une entité d’un autre agrégat. Les instantanés de courriel et de nom servent aux notifications et à l’affichage. Les sous-domaines génériques et le catalogue externe ne possèdent pas d’agrégat persistant local. Le planificateur, l’authentification et la persistance de production sont hors du périmètre de l’implémentation vérifiée à ce stade. La consommation d’invitation est un changement du domaine Hikers et produit InvitationConsumed après les sauvegardes. Les dépôts de test sont en mémoire; une transaction de persistance et une stratégie de livraison fiable des événements et des notifications relèvent de l’intégration de production.

## 3. Modèle du domaine

Les diagrammes présentent les concepts, classifications, agrégats lorsque présents, relations, multiplicités et interfaces correspondantes. Les SVG sont zoomables.

### 3.1 Gestion des événements de randonnée

Cœur : agrégat HikeEvent, inscriptions SignUp, objets-valeurs et interfaces.

![Gestion des événements de randonnée](diagrams/HikeEventClassDiagramme.svg)

[SVG original](diagrams/HikeEventClassDiagramme.svg) · [Source PlantUML](../diagramme/HikeEventClassDiagramme.puml)

### 3.2 Gestion des randonneurs

Support : agrégat Hiker, adhésion, décharge et certification.

![Gestion des randonneurs](diagrams/HikerClasseDiagramme.svg)

[SVG original](diagrams/HikerClasseDiagramme.svg) · [Source PlantUML](../diagramme/HikerClasseDiagramme.puml)

### 3.3 Acquisition des données des sentiers de la CCN

Support : catalogue externe en lecture seule et instantanés des sentiers.

![Acquisition des données des sentiers de la CCN](diagrams/TrailClasseDiagram.svg)

[SVG original](diagrams/TrailClasseDiagram.svg) · [Source PlantUML](../diagramme/TrailClasseDiagram.puml)

### 3.4 Gestion des notifications

Générique : port de livraison des notifications.

![Gestion des notifications](diagrams/NotificationsClassDiagram.svg)

[SVG original](diagrams/NotificationsClassDiagram.svg) · [Source PlantUML](../diagramme/NotificationsClassDiagram.puml)

### 3.5 Prévisions météorologiques

Générique : service externe et Forecast.

![Prévisions météorologiques](diagrams/WeatherClassDiagram.svg)

[SVG original](diagrams/WeatherClassDiagram.svg) · [Source PlantUML](../diagramme/WeatherClassDiagram.puml)

## 4. Réalisations de cas d’utilisation

Le niveau 1 décrit la coordination de la commande par les façades; le niveau 2 détaille les collaborations, dépôts, fabriques, événements et chemins alternatifs applicables. Se connecter, se déconnecter et générer le rapport d’utilisation des sentiers sont exclus selon la consigne. Les trois opérations du catalogue CCN sont ajoutées en complément des neuf cas principaux.

### 4.1 Parcourir les randonnées

#### Niveau 1

![Parcourir les randonnées — niveau 1](diagrams/BrowseHikesLevel1.svg)

[SVG original](diagrams/BrowseHikesLevel1.svg) · [Source PlantUML](../diagramme/BrowseHikesLevel1.puml)

#### Niveau 2

![Parcourir les randonnées — niveau 2](diagrams/BrowsHikesLevel2.svg)

[SVG original](diagrams/BrowsHikesLevel2.svg) · [Source PlantUML](../diagramme/BrowsHikesLevel2.puml)

### 4.2 Enregistrer un randonneur

#### Niveau 1

![Enregistrer un randonneur — niveau 1](diagrams/RegisterHikerLevel1.svg)

[SVG original](diagrams/RegisterHikerLevel1.svg) · [Source PlantUML](../diagramme/RegisterHikerLevel1.puml)

#### Niveau 2

![Enregistrer un randonneur — niveau 2](diagrams/RegisterHikerLevel2.svg)

[SVG original](diagrams/RegisterHikerLevel2.svg) · [Source PlantUML](../diagramme/RegisterHikerLevel2.puml)

### 4.3 S’inscrire à une randonnée

#### Niveau 1

![S’inscrire à une randonnée — niveau 1](diagrams/SignUpForHikeLevel1.svg)

[SVG original](diagrams/SignUpForHikeLevel1.svg) · [Source PlantUML](../diagramme/SignUpForHikeLevel1.puml)

#### Niveau 2

![S’inscrire à une randonnée — niveau 2](diagrams/SignUpForHikeLevel2.svg)

[SVG original](diagrams/SignUpForHikeLevel2.svg) · [Source PlantUML](../diagramme/SignUpForHikeLevel2.puml)

### 4.4 Annuler une inscription

#### Niveau 1

![Annuler une inscription — niveau 1](diagrams/CancelSignUpLevel1.svg)

[SVG original](diagrams/CancelSignUpLevel1.svg) · [Source PlantUML](../diagramme/CancelSignUpLevel1.puml)

#### Niveau 2

![Annuler une inscription — niveau 2](diagrams/CancelSignUpLevel2.svg)

[SVG original](diagrams/CancelSignUpLevel2.svg) · [Source PlantUML](../diagramme/CancelSignUpLevel2.puml)

### 4.5 Mettre à jour un randonneur

#### Niveau 1

![Mettre à jour un randonneur — niveau 1](diagrams/UpdateHikerLevel1.svg)

[SVG original](diagrams/UpdateHikerLevel1.svg) · [Source PlantUML](../diagramme/UpdateHikerLevel1.puml)

#### Niveau 2

![Mettre à jour un randonneur — niveau 2](diagrams/UpdateHikerLevel2.svg)

[SVG original](diagrams/UpdateHikerLevel2.svg) · [Source PlantUML](../diagramme/UpdateHikerLevel2.puml)

### 4.6 Fermer une randonnée

#### Niveau 1

![Fermer une randonnée — niveau 1](diagrams/CloseHikeLevel1.svg)

[SVG original](diagrams/CloseHikeLevel1.svg) · [Source PlantUML](../diagramme/CloseHikeLevel1.puml)

#### Niveau 2

![Fermer une randonnée — niveau 2](diagrams/CloseHikeLevel2.svg)

[SVG original](diagrams/CloseHikeLevel2.svg) · [Source PlantUML](../diagramme/CloseHikeLevel2.puml)

### 4.7 Envoyer un rappel de randonnée

#### Niveau 1

![Envoyer un rappel de randonnée — niveau 1](diagrams/SendHikeReminderLevel1.svg)

[SVG original](diagrams/SendHikeReminderLevel1.svg) · [Source PlantUML](../diagramme/SendHikeReminderLevel1.puml)

#### Niveau 2

![Envoyer un rappel de randonnée — niveau 2](diagrams/SendHikeReminderLevel2.svg)

[SVG original](diagrams/SendHikeReminderLevel2.svg) · [Source PlantUML](../diagramme/SendHikeReminderLevel2.puml)

### 4.8 Créer une randonnée

#### Niveau 1

![Créer une randonnée — niveau 1](diagrams/CreateHikeLevel1.svg)

[SVG original](diagrams/CreateHikeLevel1.svg) · [Source PlantUML](../diagramme/CreateHikeLevel1.puml)

#### Niveau 2

![Créer une randonnée — niveau 2](diagrams/CreateHikeLevel2.svg)

[SVG original](diagrams/CreateHikeLevel2.svg) · [Source PlantUML](../diagramme/CreateHikeLevel2.puml)

### 4.9 Annuler une randonnée

#### Niveau 1

![Annuler une randonnée — niveau 1](diagrams/CancelHikeLevel1.svg)

[SVG original](diagrams/CancelHikeLevel1.svg) · [Source PlantUML](../diagramme/CancelHikeLevel1.puml)

#### Niveau 2

![Annuler une randonnée — niveau 2](diagrams/CancelHikeLevel2.svg)

[SVG original](diagrams/CancelHikeLevel2.svg) · [Source PlantUML](../diagramme/CancelHikeLevel2.puml)

### 4.10 Consulter les sentiers CCN

#### Niveau 1

![Consulter les sentiers CCN — niveau 1](diagrams/GetAllTrailsLevel1.svg)

[SVG original](diagrams/GetAllTrailsLevel1.svg) · [Source PlantUML](../diagramme/GetAllTrailsLevel1.puml)

#### Niveau 2

![Consulter les sentiers CCN — niveau 2](diagrams/GetAllTrailsLevel2.svg)

[SVG original](diagrams/GetAllTrailsLevel2.svg) · [Source PlantUML](../diagramme/GetAllTrailsLevel2.puml)

### 4.11 Consulter un sentier par nom

#### Niveau 1

![Consulter un sentier par nom — niveau 1](diagrams/GetTrailByNameLevel1.svg)

[SVG original](diagrams/GetTrailByNameLevel1.svg) · [Source PlantUML](../diagramme/GetTrailByNameLevel1.puml)

#### Niveau 2

![Consulter un sentier par nom — niveau 2](diagrams/GetTrailByNameLevel2.svg)

[SVG original](diagrams/GetTrailByNameLevel2.svg) · [Source PlantUML](../diagramme/GetTrailByNameLevel2.puml)

### 4.12 Obtenir un instantané de sentier

#### Niveau 1

![Obtenir un instantané de sentier — niveau 1](diagrams/SnapshotForHikeOnLevel1.svg)

[SVG original](diagrams/SnapshotForHikeOnLevel1.svg) · [Source PlantUML](../diagramme/SnapshotForHikeOnLevel1.puml)

#### Niveau 2

![Obtenir un instantané de sentier — niveau 2](diagrams/SnapShotForHikeOnLevel2.svg)

[SVG original](diagrams/SnapShotForHikeOnLevel2.svg) · [Source PlantUML](../diagramme/SnapShotForHikeOnLevel2.puml)

## 5. Vérification de l’implémentation

- Vérification historique : 75 tests exécutés, 0 échec, 0 ignoré, 19 fichiers de contrats Cucumber.
- Résultats de la révision de conformité : 77 tests exécutés, 0 échec, 0 erreur, 0 ignoré (exécution GitHub Actions avec `gradlew clean test`).
- 9 interfaces de commandes principales et 15 opérations, plus 3 opérations du catalogue.
- Révision de conformité : 29 fichiers PlantUML rendus, 29 SVG valides générés à partir des sources révisées.
- Depuis carhms : `./gradlew test` (Windows : `gradlew.bat test`).
- [Vérification de la révision finale : 77 tests et 29 SVG](https://github.com/ThunderX500/CAR-HMS/actions/runs/47493050606).
- [Exécution Gradle historique](https://github.com/ThunderX500/CAR-HMS/actions/runs/47480732528) · [Rapport de tests](https://github.com/ThunderX500/CAR-HMS/actions/runs/47480732528/artifacts/15915922442).
- [Validation du rendu UML](https://github.com/ThunderX500/CAR-HMS/actions/runs/47483334512).

Le code Kotlin et les diagrammes ont été alignés lors de la révision de conformité; les vérifications antérieures restent des preuves historiques de la version précédente. Le workflow Gradle a été créé après le début de l’implémentation; aucun bonus TDD n’est revendiqué.

## 6. Déclaration d’utilisation de l’IA générative

Nous avons utilisé ChatGPT (GPT-6.2, OpenAI) pour l’implémentation Kotlin, les contrats Cucumber, les stubs, les événements de domaine, les corrections techniques et la rédaction du rapport. Les versions initiales des diagrammes UML ont été réalisées par les membres du groupe. Des révisions ultérieures ont bénéficié de l’assistance de ChatGPT, notamment pour les références par identifiant, les fabriques, les invitations, les multiplicités et les réalisations de cas d’utilisation. Ces révisions sont distinctes de la conception initiale de l’équipe et figurent dans l’historique du dépôt.

Nous avons vérifié les résultats par l’examen du code, la compilation, l’exécution des 77 tests automatisés et le rendu des 29 diagrammes PlantUML.

## 7. Références

- Kalonji Kalala, SEG 3502, Projet de l’automne 2026 — Livrable 2 : Domaine (consignes et barème).
- Groupe 22, Livrable 1 — CAR-HMS / Walky, 15 octobre 2026.
- [Dépôt CAR-HMS](https://github.com/ThunderX500/CAR-HMS).
- [Exemples auction-system-tutorials](https://github.com/SEG3102-Fall2026/auction-system-tutorials).
- [Commission de la capitale nationale](https://ncc-ccn.gc.ca/).
- [PlantUML](https://plantuml.com/).
- [Cucumber](https://cucumber.io/docs/).
- [LLM Guidelines](https://llm-guidelines.org/guidelines/declare-usage/).
