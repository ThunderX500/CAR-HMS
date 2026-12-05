# Diagrammes UML — Livrable 2

Les fichiers sources PlantUML se trouvent dans [diagramme/](../diagramme/). Les cinq diagrammes de classes et les 24 diagrammes de séquence ci-dessous décrivent l'implémentation Kotlin existante. Les trois opérations du catalogue CCN sont détaillées en complément des neuf cas d'utilisation principaux. Les diagrammes sont en anglais pour les noms de classes et de méthodes, en français pour le déroulement des cas d'utilisation.

- [BrowsHikesLevel2.svg](diagrams/BrowsHikesLevel2.svg) · [source PlantUML](../diagramme/BrowsHikesLevel2.puml)
- [BrowseHikesLevel1.svg](diagrams/BrowseHikesLevel1.svg) · [source PlantUML](../diagramme/BrowseHikesLevel1.puml)
- [CancelHikeLevel1.svg](diagrams/CancelHikeLevel1.svg) · [source PlantUML](../diagramme/CancelHikeLevel1.puml)
- [CancelHikeLevel2.svg](diagrams/CancelHikeLevel2.svg) · [source PlantUML](../diagramme/CancelHikeLevel2.puml)
- [CancelSignUpLevel1.svg](diagrams/CancelSignUpLevel1.svg) · [source PlantUML](../diagramme/CancelSignUpLevel1.puml)
- [CancelSignUpLevel2.svg](diagrams/CancelSignUpLevel2.svg) · [source PlantUML](../diagramme/CancelSignUpLevel2.puml)
- [CloseHikeLevel1.svg](diagrams/CloseHikeLevel1.svg) · [source PlantUML](../diagramme/CloseHikeLevel1.puml)
- [CloseHikeLevel2.svg](diagrams/CloseHikeLevel2.svg) · [source PlantUML](../diagramme/CloseHikeLevel2.puml)
- [CreateHikeLevel1.svg](diagrams/CreateHikeLevel1.svg) · [source PlantUML](../diagramme/CreateHikeLevel1.puml)
- [CreateHikeLevel2.svg](diagrams/CreateHikeLevel2.svg) · [source PlantUML](../diagramme/CreateHikeLevel2.puml)
- [GetAllTrailsLevel1.svg](diagrams/GetAllTrailsLevel1.svg) · [source PlantUML](../diagramme/GetAllTrailsLevel1.puml)
- [GetAllTrailsLevel2.svg](diagrams/GetAllTrailsLevel2.svg) · [source PlantUML](../diagramme/GetAllTrailsLevel2.puml)
- [GetTrailByNameLevel1.svg](diagrams/GetTrailByNameLevel1.svg) · [source PlantUML](../diagramme/GetTrailByNameLevel1.puml)
- [GetTrailByNameLevel2.svg](diagrams/GetTrailByNameLevel2.svg) · [source PlantUML](../diagramme/GetTrailByNameLevel2.puml)
- [HikeEventClassDiagramme.svg](diagrams/HikeEventClassDiagramme.svg) · [source PlantUML](../diagramme/HikeEventClassDiagramme.puml)
- [HikerClasseDiagramme.svg](diagrams/HikerClasseDiagramme.svg) · [source PlantUML](../diagramme/HikerClasseDiagramme.puml)
- [NotificationsClassDiagram.svg](diagrams/NotificationsClassDiagram.svg) · [source PlantUML](../diagramme/NotificationsClassDiagram.puml)
- [RegisterHikerLevel1.svg](diagrams/RegisterHikerLevel1.svg) · [source PlantUML](../diagramme/RegisterHikerLevel1.puml)
- [RegisterHikerLevel2.svg](diagrams/RegisterHikerLevel2.svg) · [source PlantUML](../diagramme/RegisterHikerLevel2.puml)
- [SendHikeReminderLevel1.svg](diagrams/SendHikeReminderLevel1.svg) · [source PlantUML](../diagramme/SendHikeReminderLevel1.puml)
- [SendHikeReminderLevel2.svg](diagrams/SendHikeReminderLevel2.svg) · [source PlantUML](../diagramme/SendHikeReminderLevel2.puml)
- [SignUpForHikeLevel1.svg](diagrams/SignUpForHikeLevel1.svg) · [source PlantUML](../diagramme/SignUpForHikeLevel1.puml)
- [SignUpForHikeLevel2.svg](diagrams/SignUpForHikeLevel2.svg) · [source PlantUML](../diagramme/SignUpForHikeLevel2.puml)
- [SnapShotForHikeOnLevel2.svg](diagrams/SnapShotForHikeOnLevel2.svg) · [source PlantUML](../diagramme/SnapShotForHikeOnLevel2.puml)
- [SnapshotForHikeOnLevel1.svg](diagrams/SnapshotForHikeOnLevel1.svg) · [source PlantUML](../diagramme/SnapshotForHikeOnLevel1.puml)
- [TrailClasseDiagram.svg](diagrams/TrailClasseDiagram.svg) · [source PlantUML](../diagramme/TrailClasseDiagram.puml)
- [UpdateHikerLevel1.svg](diagrams/UpdateHikerLevel1.svg) · [source PlantUML](../diagramme/UpdateHikerLevel1.puml)
- [UpdateHikerLevel2.svg](diagrams/UpdateHikerLevel2.svg) · [source PlantUML](../diagramme/UpdateHikerLevel2.puml)
- [WeatherClassDiagram.svg](diagrams/WeatherClassDiagram.svg) · [source PlantUML](../diagramme/WeatherClassDiagram.puml)

## Périmètre du modèle

- Les références interagrégats aux randonneurs et organisateurs utilisent HikerId. Le courriel et le nom affiché sont des instantanés. La fabrique crée les inscriptions après validation des invariants par HikeEvent. L'agrégat Invitation dispose de son propre identifiant et dépôt; sa consommation produit InvitationConsumed.
- Les données du catalogue CCN sont lues via une interface externe; il n'existe pas de dépôt local ni d'agrégat persistant de sentier. Les sous-domaines génériques Notifications et Weather reposent sur les interfaces de services externes de la couche application, sans entités ni agrégats locaux.
- Les événements sont émis par les façades via DomainEventEmitter et représentés par DomainStateChange; les noms d'opérations correspondent au code actuel.
- Les séquences représentent les commandes exécutables existantes. Les déclencheurs planifiés, l'authentification et la persistance de production ne sont pas implémentés à ce stade.
- La vérification technique comprend le rendu des diagrammes et les tests du domaine; elle ne constitue pas une note académique.

## Déclaration d'utilisation de l'IA

L'étudiant a indiqué avoir reçu une autorisation par courriel du professeur pour utiliser l'IA générative dans la correction des diagrammes. Cette autorisation n'a pas été vérifiée indépendamment par l'outil. ChatGPT (GPT-6.2) a été utilisé pour comparer les diagrammes existants avec le code Kotlin et les contrats, compléter les diagrammes manquants et réviser les réalisations de cas d'utilisation. Le groupe doit conserver le courriel et vérifier la portée exacte de l'autorisation, ainsi que la conformité finale des diagrammes.

## Vérification du rendu

[Exécution GitHub Actions](https://github.com/ThunderX500/CAR-HMS/actions/runs/47483334512) : 29 fichiers PlantUML validés et 29 images SVG produites, avec correspondance exacte des noms et vérification XML. Les images générées sont conservées dans `docs/diagrams/`. Les deux premières tentatives ont échoué lors de l'installation du moteur de rendu (version incompatible puis limitation HTTP); la troisième a réussi. Aucune capture d'écran personnelle n'a été utilisée.

## Révision de conformité

[Exécution GitHub Actions](https://github.com/ThunderX500/CAR-HMS/actions/runs/47493050606) : 77 tests réussis, 0 échec, 0 ignoré et 29 SVG rendus et validés. Révision vérifiée : `74f6dd866900f9c958af7f7e816dcf6842b45b79`.
