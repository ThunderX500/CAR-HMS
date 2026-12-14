# Walky — CAR-HMS
## Livrable 3 : Infrastructure et système complet

**Université d'Ottawa — SEG 3502, automne 2026**  
Professeur : Kalonji Kalala  
Groupe 22 — Darcy-Joël Kabura (ThunderX500, 3004123) et Andrianina Rakotobe (AndSolofo, 3004321)  
Date : 13 décembre 2026

## 1. Résumé

Ce document présente aux évaluateurs l'intégration de Walky, de l'interface Angular jusqu'aux données persistantes et aux services externes, ainsi que les choix d'architecture, les scénarios utilisateur et les moyens de vérification.

## 2. Équipe et rôles

| Membre | Contributions au livrable 3 |
|---|---|
| Darcy-Joël Kabura — ThunderX500 (3004123) | Intégration du système complet avec assistance de ChatGPT : persistance JDBC (dépôts, fabriques, schéma, transactions et événements), authentification et autorisation Spring Security, contrôleurs REST et orchestration des cas d'utilisation, interface Angular, planificateur de fermeture et de rappels, rapport d'utilisation, file de notifications persistante, Docker Compose et comptes de démonstration. Intégration de la fonctionnalité bonus (carte, tracés et point de rencontre), adaptation et intégration des API de Richard, tests d'intégration et GitHub Actions, rapport et README. |
| Andrianina Rakotobe — AndSolofo (3004321) | Développement initial des ports météo et notification et adaptation des commandes et tests associés; développement du client CCN, des modèles de réponse ArcGIS, du mappage et des DTO des sentiers; développement du client Open-Meteo, du mappage des codes WMO, du service de prévisions et du contrôleur météo; développement du service SMTP et des sujets de notification. Réalisation complémentaire d'un prototype de contrôleur web générique et de son catalogue de commandes, des DTO de réponse, des commandes de session et de rapport, et de tests web sur la branche `livrable3-WebController`. |

La répartition constatée dans le dépôt est organisée par spécialités : Richard a développé principalement les services externes et un prototype d'adaptateur web; Gregory a assuré, avec l'assistance déclarée de ChatGPT, la persistance, la sécurité, l'interface utilisateur, le déploiement et l'intégration finale. Les clients CCN et Open-Meteo de Richard et les sujets de notification sont utilisés dans la version intégrée. Son service SMTP synchrone est remplacé par la file persistante afin de préserver la résilience du système. Son prototype de contrôleur générique reste dans sa branche : la version livrée conserve les contrôleurs REST et les sessions Spring Security déjà intégrés et testés, sans exposer de seconde API concurrente.

Les heures travaillées et les pourcentages individuels ne sont pas mesurés; le nombre de commits ne permet pas de les déduire de manière fiable. Les contributions ci-dessus reposent sur les travaux identifiables dans le dépôt, sans attribuer à un membre des tâches effectuées par l'autre ni assimiler l'assistance de l'IA à du travail manuel.

**Principales traces de contribution**

| Membre | Travaux et références |
|---|---|
| Andrianina Rakotobe | [Ports météo/notification](https://github.com/ThunderX500/CAR-HMS/commit/6420aacba8fb79f326eec2d981337eabc0ad5127), [client CCN](https://github.com/ThunderX500/CAR-HMS/commit/1052065ef65bb9184d0c20785315271574face1f), [Open-Meteo](https://github.com/ThunderX500/CAR-HMS/commit/c99e17078b2f8509620b91af23b3c7fc0df4bb47), [notifications](https://github.com/ThunderX500/CAR-HMS/commit/e99b21ec0d54413a6c933c5472e13ef279559871), [prototype WebController et tests](https://github.com/ThunderX500/CAR-HMS/commit/f5273d8ae272059da9b55a19c7a106b6161459ad). |
| Darcy-Joël Kabura | [Persistance et sécurité — PR 8](https://github.com/ThunderX500/CAR-HMS/pull/8), [système complet — PR 9](https://github.com/ThunderX500/CAR-HMS/pull/9), [bonus carte — PR 10](https://github.com/ThunderX500/CAR-HMS/pull/10), [intégration des API — PR 11](https://github.com/ThunderX500/CAR-HMS/pull/11). |

## 3. Hypothèses et modifications

- Les règles métier du livrable 2 et les scénarios Cucumber existants sont conservés. L'accès à l'état persistant et la réhydratation permettent de restaurer l'historique, les inscriptions annulées et les certifications sans rejouer les commandes.
- Les comptes sont distincts des profils de randonneur. L'adresse courriel authentifiée est normalisée; le rôle organisateur est dérivé d'une certification valide et de l'adhésion active.
- Le processus automatique est fondé sur le fuseau America/Toronto. Les dates d'échéance et la veille de la randonnée restent les conditions du domaine.
- La consultation publique exclut les informations personnelles des participants. L'administrateur peut consulter les profils autorisés; les autres utilisateurs ne peuvent consulter ou modifier que leur propre profil.
- Le rapport regroupe par sentier les randonnées dans une période inclusive, leur nombre terminé/annulé et le nombre d'inscriptions confirmées aux randonnées terminées. Cela mesure les inscriptions, pas la présence physique.
- Le catalogue CCN utilise le client et le mappage de la branche `livrable3-API`. Les segments admissibles sont regroupés par nom de sentier, avec la difficulté maximale du groupe; les anciens identifiants de segment restent consultables. Seuls les segments publics publiés par la couche CCN, avec HIKING=Y, dans le parc de la Gatineau et avec saison et difficulté connues sont retenus. Le champ NCC_PRIVATE n'existe pas dans cette couche; aucune garantie supplémentaire de statut foncier ou d'ouverture en temps réel n'est déduite du catalogue. Les saisons estivale (mai à octobre) et hivernale (décembre à mars) sont des hypothèses; les restrictions opérationnelles publiées par la CCN priment. Le modèle de données existant impose certaines valeurs de surface, stationnement, dénivelé et date de publication qui ne sont pas toutes présentes dans la couche GIS : les valeurs par défaut ne doivent pas être interprétées comme des mesures vérifiées.
- Les utilisateurs de démonstration et les codes de test ne sont pas des comptes réels. Mailpit reçoit les courriels localement; le fournisseur SMTP réel doit être configuré séparément.

## 4. Justification architecturale

### 4.1 Architecture propre

Le domaine ne dépend pas de Spring, JDBC, Angular ou des fournisseurs. Les interfaces de dépôts, fabriques et services sont implémentées par les adaptateurs. L'application orchestre les règles du domaine; les contrôleurs web transmettent les commandes à la frontière applicative sécurisée. Les stubs Cucumber restent dans les sources de test.

```mermaid
flowchart LR
  UI[Angular SPA] -->|JSON / HTTP| WEB[Contrôleurs REST]
  WEB --> APP[Services applicatifs et commandes]
  APP --> DOMAIN[Façades et agrégats Kotlin]
  DOMAIN --> PORTS[Interfaces de domaine]
  JDBC[Adaptateurs JDBC] -. implémente .-> PORTS
  JDBC --> DB[(PostgreSQL)]
  EXT[Adaptateurs CCN / météo / SMTP] -. implémente .-> PORTS
  APP --> PORTS
  JOB[Planificateur] --> APP
```

### 4.2 Attributs de qualité

| Attribut | Mécanisme et vérification |
|---|---|
| Authentification | Spring Security, BCrypt, sessions expirables, CSRF, invalidation à la déconnexion. |
| Autorisation | Routes fermées par défaut; contrôles d'identité et de rôles côté serveur; vérification de la certification et de l'appartenance des inscriptions. |
| Confidentialité | DTO publics sans identité des participants, contrôle propriétaire/administrateur, aucune donnée personnelle dans les réponses publiques. TLS requis en production. |
| Persistance et intégrité | PostgreSQL en Compose, contraintes uniques, transactions et verrou de commande; H2 fichier pour développement. |
| Indisponibilité des services | Catalogue en cache persistant, météo facultative, outbox SMTP persistante et reprise des livraisons. Sans cache initial, impossible de créer une randonnée sur un sentier non vérifié. |
| Maintenabilité | Interfaces de domaine indépendantes; injection Spring; adaptateurs remplaçables; tests de contrats et d'infrastructure. |
| Concurrence | SPA avec requêtes asynchrones; les commandes d'écriture sont sérialisées par verrou SQL, ce qui protège les places, les promotions et les invitations. Le débit de mutation est volontairement limité par ce verrou global. |
| Déploiement | Docker Compose reproduit les dépendances; base sur volume nommé; accès local pour la démonstration. |

### 4.3 Diagramme de déploiement

```mermaid
flowchart LR
  browser[Navigateur] -->|localhost:8080| nginx["frontend : Nginx + Angular"]
  nginx -->|/api : HTTP 8080| backend["backend : Kotlin / Spring Boot"]
  backend -->|JDBC 5432| db[("db : PostgreSQL")]
  db --- volume[(Volume db-data)]
  backend -->|SMTP 1025| mail[Mailpit]
  browser -->|localhost:8025| mail
  backend -->|HTTPS| ncc[CCN ArcGIS]
  backend -->|HTTPS| meteo[Open-Meteo]
```

La SPA est un client riche : les composants et formulaires s'exécutent dans le navigateur; le serveur demeure l'autorité pour les données et autorisations. Le proxy Nginx maintient une même origine pour le frontend et les cookies de session.

## 5. Expérience utilisateur

### 5.1 Maquette filaire

```
+------------------------------------------------------------------+
| Walky / Club Cairn       Explorer | Mes inscriptions | Connexion |
+------------------------------------------------------------------+
| EXPLOREZ LE PARC                                                 |
| Un sentier. De nouvelles rencontres.                             |
+------------------------------------------------------------------+
| Sentier [____________] Date [_____] Difficulté [v] [Rechercher]  |
+---------------------+---------------------+----------------------+
| Randonnée A         | Randonnée B         | Randonnée C          |
| Date · Niveau       | Date · Niveau       | Date · Niveau        |
| Places restantes    | Places restantes    | Places restantes     |
| [Détails]           | [Détails]           | [Détails]            |
+---------------------+---------------------+----------------------+
| Détail : description, organisateur, départ, échéance, capacité  |
| [S'inscrire]                                                     |
+------------------------------------------------------------------+
```

Les formulaires s'affichent dans des panneaux avec messages de réussite ou d'erreur. Les options visibles sont adaptées au rôle; cette adaptation n'est pas un remplacement des contrôles serveur.

### 5.2 Storyboards

```mermaid
flowchart LR
  A[Accueil public] --> B[Connexion : courriel et mot de passe]
  B --> C{Identifiants valides ?}
  C -->|Oui| D[Accueil connecté + menus de rôle]
  C -->|Non| E[Erreur, formulaire conservé]
  E --> B
```

```mermaid
flowchart LR
  A[Accueil connecté] --> B[Déconnexion]
  B --> C[Session invalidée]
  C --> D[Accueil public, menus privés masqués]
```

```mermaid
flowchart LR
  A[Organisateur connecté] --> B[Créer une randonnée]
  B --> C[Catalogue CCN, date, durée, échéance, capacité]
  C --> D{Validation métier}
  D -->|Acceptée| E[Randonnée créée, gestion des randonnées]
  D -->|Refusée| F[Erreur, formulaire conservé]
  F --> C
```

```mermaid
flowchart LR
  A[Randonneur connecté] --> B[Explorer / Détails]
  B --> C[S'inscrire]
  C --> D{Validation et places}
  D -->|Place disponible| E[Inscription confirmée]
  D -->|Complet| F[Liste d'attente et position]
  D -->|Refus| G[Message d'erreur]
  E --> H[Mes inscriptions]
  F --> H
```

## 6. Déclaration relative à l'IA générative

ChatGPT (GPT-6.2, OpenAI) a été utilisé pour mettre en œuvre les adaptateurs JDBC, la sécurité, l'intégration des API (y compris la réconciliation de la contribution de la branche `livrable3-API`), l'interface Angular, les services externes, le planificateur, Docker Compose, les tests et le brouillon de documentation, y compris les maquettes et storyboards du livrable 3. Il lui a été demandé de respecter les règles métier et les contrats existants, de séparer l'infrastructure des règles du domaine et de vérifier les résultats. La vérification repose sur la compilation Kotlin/Angular, les contrats Cucumber, les tests d'intégration et le test de démarrage Docker. La dernière vérification du code intégré est détaillée ci-dessous. L'aide apportée par ChatGPT est déclarée pour les travaux concernés; l'utilisation éventuelle d'autres outils par un membre n'est pas déduite de l'historique Git.

## 7. Démonstration

La procédure de démarrage et les comptes sont dans le [README](../README.md). Le [plan de démonstration](demo-livrable-3.md) couvre les opérations obligatoires. **La vidéo finale reste à enregistrer et à téléverser; aucun lien de vidéo n'est revendiqué ici.**

## 8. Références

- Consignes SEG 3502 — Livrable 3 : Infrastructure et système complet.
- [Domaine et contrats du livrable 2](livrable-2.md)
- [Exemple Spring MVC du cours](https://github.com/SEG3102-Fall2026/auction-system-spring-mvc)
- [CCN, données officielles des sentiers](https://services2.arcgis.com/WLyMuW006nKOfa5Z/arcgis/rest/services/NCC_Paths_and_Trails/FeatureServer/1)
- [Angular](https://angular.dev/), [Spring Boot](https://spring.io/projects/spring-boot), [Spring Security](https://spring.io/projects/spring-security)
- [Open-Meteo](https://open-meteo.com/), [Mailpit](https://mailpit.axllent.org/), [Docker Compose](https://docs.docker.com/compose/)

## 9. Fonctionnalité bonus : Carte de randonnée

- Les géométries proviennent des lignes publiées par la CCN. Le port applicatif `TrailGeometryService` renvoie des polylignes en coordonnées géographiques; l'adaptateur NCC et le cache persistant sont indépendants de la carte.
- La création accepte les deux coordonnées facultatives du rendez-vous. L'objet-valeur `MeetingPoint` valide leur domaine numérique; en l'absence de sélection, le départ du segment est utilisé.
- `HikeEvent` conserve le rendez-vous, le dépôt JDBC ajoute deux colonnes compatibles avec les anciennes données et les DTO le transmettent à l'interface. Le rappel indique également le rendez-vous.
- L'adaptateur d'affichage Angular `TrailMap` utilise Leaflet et les tuiles OpenStreetMap avec attribution. Remplacer le fournisseur de fond de carte ne modifie pas les couches domaine/application.
- Un scénario Cucumber additionnel contrôle les coordonnées de création; le test d'intégration contrôle leur retour après persistance. Les contrats existants ne sont pas supprimés.
- La sélection et la consultation doivent être montrées dans la vidéo finale. Le tracé dépend des données CCN et les tuiles de fond du service cartographique.
- [Leaflet](https://leafletjs.com/) et [OpenStreetMap](https://www.openstreetmap.org/copyright).

## 10. Intégration des API de la branche livrable3-API

La contribution existante de l'équipe est utilisée directement : `CcnQueryResponse`, `CcnTrailRestClient`, `CcnTrailFeatureMapper`, `OpenMeteoForecastResponse`, `OpenMeteoWeatherService`, `WmoWeatherCodeMapper`, `TrailForecastService` et les libellés `NotificationSubjects`. Les clients sont bornés par des délais réseau. Le client CCN récupère toutes les pages et le cache JDBC conserve les données typées. Le service météo combine les codes WMO et les précipitations, et conserve la simulation de panne du système existant. Les notifications utilisent toujours la file transactionnelle persistante, avec les sujets fournis par la branche API. Les contrôleurs ne créent pas de second service concurrent; les routes de catalogue et prévisions sont protégées par la session. La signature du contrat de création, la sélection de rendez-vous et le modèle de persistance restent inchangés. Les tests HTTP simulés vérifient le comportement des adaptateurs; ils ne garantissent pas la disponibilité des fournisseurs en direct.

## 11. Vérification du système intégré

La [vérification GitHub Actions de l'intégration des API](https://github.com/ThunderX500/CAR-HMS/actions/runs/49064694266) a réussi : **87 tests exécutés, 0 échec, 0 ignoré**, compilation Angular réussie, configuration Docker Compose valide et démarrage du système avec PostgreSQL réussi. La version de code vérifiée a été fusionnée dans `main` par la [PR 11](https://github.com/ThunderX500/CAR-HMS/pull/11). Les tests couvrent les contrats existants, les coordonnées de rendez-vous, la persistance, la sécurité, l'inscription et la promotion de la liste d'attente, les rappels malgré une panne météo et les réponses HTTP simulées des fournisseurs.

La [vérification complémentaire du correctif CCN](https://github.com/ThunderX500/CAR-HMS/actions/runs/49207699955) a réussi : **88 tests exécutés, 0 échec, 0 ignoré**, compilation Angular et vérification Docker Compose réussies. Lors de la répétition locale, le catalogue CCN, le tracé Lauriault, le point de rencontre enregistré, les inscriptions, la liste d'attente, la promotion et les notifications Mailpit ont également été vérifiés manuellement.

Cette vérification automatisée n'est pas la vidéo de démonstration et ne constitue pas une vérification indépendante de la disponibilité actuelle des services publics CCN, Open-Meteo et OpenStreetMap. Le lien de la vidéo réelle doit être ajouté à la section 7 avant la remise.
