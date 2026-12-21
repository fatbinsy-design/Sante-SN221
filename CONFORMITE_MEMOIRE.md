# État du dépôt au regard des réserves de prélecture

Ce document décrit ce que les fichiers du dépôt montrent. La présence de code ou d'un workflow ne
prouve pas son exécution, son déploiement ni la réussite d'un test. Les résultats doivent être
rattachés à un commit et à des traces réelles avant d'être repris comme « vérifiés » dans le mémoire.

## Éléments visibles dans le dépôt

| Sujet | Éléments présents | Formulation prudente pour le mémoire |
|---|---|---|
| Pile technique | Java 21 et Spring Boot 3.5.7 dans `pom.xml`, PostgreSQL, JPA et Flyway | « Implémenté dans le dépôt » ; confirmer la construction Maven sur l'environnement retenu. |
| Authentification | JWT HS256, jetons d'accès et de renouvellement, dates d'expiration (`security/JwtService.java`) | Décrire la signature et l'expiration configurée ; ne pas revendiquer une révocation si elle n'est pas implémentée. |
| Autorisations | Rôles `@RequireAuth` et contrôles de propriété sur plusieurs services | Joindre des scénarios d'accès refusé exécutés avec des comptes distincts. |
| Rendez-vous | Disponibilité, transitions, chevauchements et verrou pessimiste par médecin à la création | Joindre les résultats des tests ; ajouter un essai concurrent sur PostgreSQL avant de déclarer le cas validé. |
| Paiement | Flux PayDunya et mode de simulation | Identifier clairement le mode utilisé dans chaque essai ; le mode simulation n'est pas une validation fournisseur. |
| Triage IA | Appel externe, validation de forme et solution de secours par règles | Présenter comme aide technique non validée cliniquement ; documenter les essais et limites. |
| CI/CD | Workflows GitHub Actions de build, tests, E2E, image et déploiement | Fournir l'URL ou l'artefact des exécutions réussies et la preuve du déploiement réel. |
| Pipeline agentique de revue | Aucun orchestrateur d'agent de revue n'est visible dans ce dépôt | Le qualifier de conception seulement, sauf preuve complémentaire extérieure au dépôt. |
| Vidéo | URL Jitsi construite à partir d'un identifiant de consultation (`ConsultationService`) | L'accès à l'API est contrôlé ; cela ne restreint pas à lui seul l'entrée dans la salle Jitsi. Une configuration Jitsi avec authentification des participants et jetons doit être mise en place et testée avant toute revendication de salle privée. |
| Performance, sauvegarde, accessibilité | Pas de rapport de mesure ou de restauration fourni avec le dépôt | Ne pas déclarer les seuils satisfaits sans relevés et conditions reproductibles. |

## Correction effectuée sur l'accès aux consultations

Les listes filtrées par patient ou médecin appliquent désormais aussi le contrôle de propriété de
chaque consultation. Un patient ne peut donc pas demander la liste d'un autre patient ; un médecin
ou une secrétaire ne reçoit pas les consultations d'un autre médecin par ces routes. L'administrateur
garde l'accès global. Le changement porte sur `ConsultationService.findByPatientId`,
`ConsultationService.findByMedecinId` et leur appel dans `ConsultationController`.

La création de rendez-vous verrouille maintenant la ligne du médecin en base pendant la vérification
de disponibilité et l'insertion. Cela sérialise les créations concurrentes pour un médecin dans la
transaction. Le résultat doit encore être confirmé par un essai d'intégration concurrent sur PostgreSQL.

## Preuves à joindre pour clôturer les réserves

1. Commit/version du dépôt et sortie complète de `mvn verify`.
2. Rapports JUnit et exécution E2E sur PostgreSQL, avec environnement décrit et données fictives.
3. Essais d'autorisation patient A/patient B, médecin concerné/non concerné et secrétaire assignée/non assignée.
4. Mesures séparées pour charge, restauration, couverture JaCoCo et accessibilité si ces critères restent dans le périmètre.
5. Capture ou journal d'un déploiement et de son contrôle de santé, ou statut « conçu/non exécuté ».
6. Preuve de sandbox fournisseur pour PayDunya si l'intégration réelle est revendiquée ; sinon garder « simulation ».

Les coûts, la bibliographie, les entretiens, les signatures et les usages personnels de l'IA ne peuvent
pas être établis par le code seul. Ils doivent être complétés par l'étudiante à partir de ses pièces
et de ses usages réels.
