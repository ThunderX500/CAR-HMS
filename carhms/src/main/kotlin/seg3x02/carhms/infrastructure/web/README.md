# infrastructure.web

Adaptateur web commun du CAR-HMS. Le backend expose les commandes de la couche
applicative au frontend par un **repartiteur generique** : un seul controleur et
un catalogue de commandes, plutot qu'une methode par point de terminaison.

## Points de terminaison

| Methode | Chemin                   | Role                                                    |
| ------- | ------------------------ | ------------------------------------------------------- |
| POST    | `/api/command/{nom}`     | Invoque une commande; le corps JSON porte son DTO        |
| GET     | `/api/query/{nom}`       | Invoque une lecture avec les parametres de requete       |
| GET     | `/api/commands`          | Decrit le catalogue (manifeste du client Angular)        |

## Regles respectees

- **Aucun acces direct au domaine ni aux depots.** `CommandCatalog` ne depend
  que d'interfaces de `application.usecases`, et les resultats passent par
  `toResponse`. Aucun fichier du paquet n'importe `seg3x02.carhms.domain`, ce
  qui rend la regle verifiable :

  ```
  grep -r "import seg3x02.carhms.domain" infrastructure/web/   # aucun resultat
  ```

- **L'identite vient du serveur.** Les champs d'acteur declares a
  l'enregistrement d'une commande sont ecrases par le courriel de l'appelant
  authentifie avant la liaison du DTO. Un corps JSON ne peut donc jamais
  usurper un autre utilisateur.

- **Echec ferme.** Toute commande non `PUBLIC` exige un `Principal`.

## Niveaux d'acces

| Niveau          | Regle                                                             |
| --------------- | ----------------------------------------------------------------- |
| `PUBLIC`        | Aucune connexion requise (consultation des randonnees ouvertes)   |
| `AUTHENTICATED` | Connexion requise                                                 |
| `SELF_OR_ADMIN` | Le randonneur lui-meme, ou un administrateur                      |
| `ADMIN`         | Administrateur seulement                                          |

Le controle fin reste dans la couche applicative (`check(...)`), qui demeure la
source de verite; le repartiteur tranche en amont pour produire un 401 ou un 403
plutot qu'un 409.

## Codes de reponse

| Situation                                                   | Code |
| ----------------------------------------------------------- | ---- |
| Commande inconnue, agregat introuvable, resultat absent      | 404  |
| Anonyme sur une commande protegee, identifiants invalides     | 401  |
| Role insuffisant                                             | 403  |
| Donnee invalide, liaison JSON impossible                      | 400  |
| Regle metier refusee (adhesion inactive, echeance passee, ...) | 409  |
| Creation reussie                                             | 201  |

La traduction se fait dans le repartiteur et non dans un `@RestControllerAdvice`,
afin de ne pas entrer en concurrence avec les conseils deja declares sur les
branches `livrable3-API` (`UpstreamFailureHandler`) et
`livrable3-persistence-security` (`ApiErrors`).

## Activation

Le paquet est actif sous le profil Spring `web`, qui suppose la couche
applicative cablee. Sans cablage, le contexte par defaut demarre quand meme,
ce qui garde `CarhmsApplicationTests` vert sur cette branche.

Au moment de fusionner avec `livrable3-persistence-security` :

1. Retirer `@Profile("web")` de `WebController`, `CommandCatalog` et
   `WebCorsConfig`, ou activer le profil.
2. Declarer les beans des commandes (`ContractUseCases` en satisfait neuf).
3. Ajouter les chemins a `AccountSecurity`, dont la chaine se termine par
   `anyRequest().denyAll()` :

   ```kotlin
   rules.requestMatchers("/api/query/**", "/api/commands").permitAll()
   rules.requestMatchers("/api/command/**").permitAll() // le catalogue tranche
   ```

4. Lier `CredentialService` a `JdbcAccountRepository` et `AccountRoles`.
5. Envelopper les invocations dans `CommandTransaction.read/write`.
