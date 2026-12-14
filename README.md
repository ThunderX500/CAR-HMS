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


## Livrable 3 — infrastructure : persistance et sécurité

Cette étape conserve les règles métier et les contrats Cucumber du livrable 2. Les dépôts JDBC stockent les randonneurs, invitations, certifications, historiques d'adhésion, randonnées, inscriptions et événements du domaine. Les comptes d'authentification sont séparés des profils. Le fichier H2 local persiste entre les redémarrages; PostgreSQL est configurable par les variables de connexion (la vérification automatisée utilise H2). Ne pas publier les fichiers de données ni les mots de passe.

### Démarrage du backend

Depuis `carhms/`, avec Java 21 :

```bash
export WALKY_ADMIN_EMAIL=admin@example.test
# Définir WALKY_ADMIN_PASSWORD dans l'environnement avec un secret local unique (12 caractères minimum).
./gradlew bootRun
```

Le compte administrateur est créé une seule fois si les deux variables sont fournies. Aucun compte privilégié ni mot de passe par défaut n'est activé. La base locale se trouve sous `carhms/data/`. Pour PostgreSQL, fournir `WALKY_DB_URL`, `WALKY_DB_USER` et `WALKY_DB_PASSWORD`. Activer `WALKY_SECURE_COOKIE=true` en production HTTPS.

### API disponible pour cette étape

| Méthode et chemin | Accès |
|---|---|
| GET /api/auth/csrf | Public; retourne le jeton CSRF |
| POST /api/auth/login | Public; formulaire email/password + CSRF, session HTTP |
| POST /api/auth/register | Public; JSON RegisterHikerQuery et invitation valide + CSRF |
| POST /api/auth/logout | Session + CSRF |
| GET /api/auth/me | Connecté; rôles courants |
| GET /api/hikes/open | Public; filtres trail, date ISO et difficulty |
| GET /api/hikes/open/{id} | Public; uniquement randonnée ouverte, données non privées |
| POST /api/admin/invitations | Administrateur; JSON avec email, code retourné une seule fois |
| GET /api/hikers/{email} | Propriétaire ou administrateur |
| PATCH /api/hikers/{email} | Propriétaire ou administrateur |
| PUT /api/admin/hikers/{email}/membership | Administrateur; JSON status |
| PUT /api/admin/hikers/{email}/certification | Administrateur; JSON certificateNumber, issueDate, expiryDate, organizerLevel |

Conserver le cookie de session et transmettre le jeton CSRF via l'en-tête indiqué par /api/auth/csrf pour chaque mutation; récupérer un nouveau jeton après connexion/déconnexion. Les mots de passe sont hachés avec BCrypt. Les codes d'invitation sont liés au courriel, à usage unique, générés aléatoirement et stockés sous forme de condensat SHA-256. L'identité de l'auteur provient du principal authentifié et non du corps JSON. Le rôle organisateur découle de l'adhésion et de la certification valides; la vérification dynamique doit être appelée par les futurs adaptateurs de création de randonnée. Les routes non explicitement autorisées sont refusées.

Les commandes de mutation doivent utiliser CommandTransaction pour englober lecture, modification, stockage et émission d'événements, avec verrou transactionnel en base. La vérification de la sécurité et de la persistance ne remplace pas les contrats métier existants.

### Périmètre restant

L'interface Angular, les autres contrôleurs de randonnée, le rapport d'utilisation, les services externes réels, le planificateur et Docker Compose seront intégrés séparément. Cette étape ne constitue pas encore le système complet. Les tests existants sont conservés; les nouveaux tests d'infrastructure peuvent être exécutés avec `./gradlew clean test`.

Assistance IA : ChatGPT (GPT-6.2) a aidé à implémenter les adaptateurs JDBC, les mécanismes de sécurité et les tests d'infrastructure du livrable 3. La vérification doit s'appuyer sur les résultats Gradle et l'examen des sources.


## Livrable 3 — démarrage du système complet

### Exécution locale (mode démonstration)

Prérequis : Docker Desktop / Docker Engine avec Compose v2. Depuis la racine :

```bash
docker compose up --build
```

- Application Angular : http://localhost:8080
- Boîte de réception SMTP locale Mailpit : http://localhost:8025
- API : http://localhost:8080/api
- PostgreSQL : volume Docker `db-data` (les données survivent à un redémarrage).

Les ports publiés sont liés à l'interface locale. Ne pas exposer ce mode de démonstration sur Internet. Ne jamais utiliser les secrets d'exemple en production.

| Rôle | Courriel de démonstration | Mot de passe local |
|---|---|---|
| Administrateur | admin@example.test | WalkyAdminDemo2026! |
| Organisateur | organizer@example.test | WalkyDemo2026! |
| Randonneur | hiker@example.test | WalkyDemo2026! |
| Deuxième randonneur | hiker2@example.test | WalkyDemo2026! |

Le code `WALKY-DEMO-INVITE` est réservé à `newmember@example.test` et ne fonctionne qu'une fois. L'administrateur peut générer de nouvelles invitations. Le mode démonstration préconfigure ces profils et la certification de l'organisateur. Si nécessaire, `docker compose down -v` réinitialise **et efface** la base locale.

### Vérifier les fermetures et rappels sans attendre

1. Connectez-vous comme organisateur. Créez une randonnée pour demain avec une échéance aujourd'hui et une capacité de 1 ou 2. Choisissez un segment CCN autorisé pendant la saison.
2. Connectez-vous comme randonneur et inscrivez-vous. Pour une liste d'attente, utilisez le second randonneur après avoir rempli les places.
3. Connectez-vous comme administrateur et sélectionnez **Exécuter les tâches échues**. Les fermetures et rappels respectent les règles du domaine; le bouton lance immédiatement la même routine que le planificateur.
4. Pour la panne météo, créez une autre randonnée pour demain et une inscription, choisissez **Simuler panne météo**, puis lancez les tâches. Vérifiez le rappel sans avertissement dans Mailpit. Un rappel par randonnée et par date est mis en file; les messages SMTP échoués restent en attente. Le planificateur automatique se déclenche toutes les 60 secondes.
5. Pour éviter que le planificateur ne ferme la randonnée pendant la préparation, lancez Compose avec `WALKY_JOBS_ENABLED=false` (voir configuration); les actions manuelles restent disponibles.

### Services externes et configuration

- Catalogue : [CCN — Paths and Trails](https://services2.arcgis.com/WLyMuW006nKOfa5Z/arcgis/rest/services/NCC_Paths_and_Trails/FeatureServer/1). Les segments géographiques admissibles sont regroupés par nom de sentier via le mappage de la branche livrable3-API; l'accès, la saison et la difficulté doivent être connus. Les anciens identifiants de segment restent consultables. Si l'appel échoue, le dernier catalogue disponible est conservé en base; sans données déjà reçues, la création est indisponible, mais les randonnées stockées restent consultables.
- Météo : client Open-Meteo de la branche livrable3-API (codes WMO et précipitations), configurable par `WALKY_WEATHER_URL`. Les échecs n'empêchent pas un rappel.
- Courriel : SMTP avec Mailpit dans la configuration locale; pour envoyer à un fournisseur réel, configurer l'hôte, le port, l'identifiant, le mot de passe, TLS et l'adresse d'expédition. Les domaines example.test sont réservés aux tests.
- Pour un déploiement réel, désactiver `WALKY_DEMO_ENABLED`, choisir des secrets uniques, utiliser HTTPS et `WALKY_SECURE_COOKIE=true`; configurer un vrai fournisseur SMTP. Les comptes et invitations de démo ne doivent pas être réutilisés.

### Vérification

```bash
cd carhms && bash gradlew clean test
cd ../frontend && npm install && npm run build
```

Le workflow GitHub Actions vérifie les contrats Cucumber, les tests de persistance/sécurité, un scénario complet de randonnée avec panne météo, la compilation Angular et le démarrage Docker avec PostgreSQL. Les tests de catalogue utilisent une fixture explicitement réservée aux tests et ne dépendent pas de la disponibilité de la CCN.

Rapport : [Livrable 3](docs/livrable-3.md).

### Carte (bonus)

À la création, sélectionner un segment CCN puis cliquer sur la carte pour choisir le rendez-vous. Les détails affichent le tracé CCN et le rendez-vous stocké. Leaflet utilise les tuiles OpenStreetMap; un accès Internet est nécessaire pour le fond cartographique.

### API intégrées de la branche livrable3-API

Les routes authentifiées `GET /api/trails?name=...` et `GET /api/weather?name=...&date=AAAA-MM-JJ` complètent le catalogue et les rappels. Le client CCN, le mappage de sentiers et le client Open-Meteo de l'équipe sont utilisés par les adaptateurs de production, sans perdre le cache persistant, la carte et la file SMTP. Les tests HTTP sont déterministes et n'appellent pas les fournisseurs publics.

### État de vérification du livrable 3

L'intégration des API de la branche `livrable3-API` est fusionnée dans `main`. La [vérification GitHub Actions](https://github.com/ThunderX500/CAR-HMS/actions/runs/49064694266) a réussi (87 tests, aucun échec ni test ignoré; compilation Angular et démarrage Docker/PostgreSQL réussis). La [description des contributions individuelles](docs/livrable-3.md#2-équipe-et-rôles) identifie les travaux de chaque membre et le prototype web distinct. La vidéo de démonstration reste à enregistrer et à ajouter au rapport.
