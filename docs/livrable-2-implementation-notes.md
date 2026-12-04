# Notes d'implémentation — Livrable 2

Ce document de travail ne remplace pas le rapport de conception du groupe.

## Déclaration d'utilisation de l'IA générative

ChatGPT (GPT-6.2) a été utilisé pour transposer les comportements déjà présents dans les contrats et les définitions d'étapes du groupe vers l'implémentation Kotlin des interfaces du livrable 1, extraire les interfaces des services externes existants et adapter les définitions d'étapes Cucumber pour appeler les commandes d'application. Les fabriques existantes ont également été converties en interfaces et leurs implémentations ont été déplacées vers les stubs de test conformément aux consignes. Les fichiers ont été examinés statiquement. La compilation et les tests Gradle restent à exécuter et à vérifier par l'équipe; aucune réussite de test n'est revendiquée.

Les diagrammes UML, les agrégats, les réalisations de cas d'utilisation de niveaux 1 et 2 et les décisions de conception doivent être réalisés et validés par le groupe, sans IA générative.

## Vérification à effectuer

Depuis le dossier carhms : `./gradlew test` (Windows : `gradlew.bat test`). Vérifier les contrats Cucumber et les résultats de compilation. Vérifier aussi le modèle et le code avec les diagrammes du groupe. La gestion des identifiants d'authentification n'est pas implémentée ici; les événements de domaine restent à aligner sur la conception du groupe.
