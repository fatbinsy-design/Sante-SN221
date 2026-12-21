# Guide de compréhension du projet Santé SN API

Ce document explique le fonctionnement du backend, les responsabilités de ses dossiers et le chemin suivi par une requête. Il complète le `README.md`, qui reste la référence pour les commandes de démarrage et les informations de livraison.

## 1. À quoi sert ce projet ?

C'est l'API REST de la plateforme Santé SN, une application de télémédecine. Elle gère les comptes et profils, les médecins et leurs disponibilités, les rendez-vous, les consultations, les ordonnances, les paiements, les prestations, les notifications, la messagerie et les statistiques.

Le projet est une réécriture Java de l'API Node.js précédente. Le contrat JSON et les routes `/api/v1/...` ont été conservés pour que le frontend puisse continuer à communiquer avec l'API. Le port par défaut est `5000`.

## 2. Les technologies en termes simples

- **Java 21 et Spring Boot 3** : démarrent l'application et relient ses composants.
- **Spring MVC** : reçoit les requêtes HTTP et les dirige vers les contrôleurs.
- **Spring Data JPA / Hibernate** : lit et écrit les objets dans PostgreSQL.
- **Flyway** : suit l'évolution du schéma SQL.
- **Spring Security et JWT** : authentifient les requêtes sans session serveur.
- **Bean Validation** : vérifie les données reçues avant d'exécuter les opérations métier.
- **springdoc / Swagger UI** : affiche et permet d'explorer la documentation des routes.
- **Docker Compose** : permet de lancer l'API et PostgreSQL ensemble.

## 3. Comment le code est organisé

Tout le code Java se trouve sous `src/main/java/sn/santesn/api/`.

| Dossier | Rôle |
|---|---|
| `SanteSnApplication.java` | Point de démarrage Spring Boot. |
| `config/` | Configuration de la sécurité, des connexions PostgreSQL, du web et de Swagger. |
| `security/` | Lecture et vérification des JWT, utilisateur courant, annotation `@RequireAuth` et contrôle des rôles. |
| `common/` | Format commun des réponses et erreurs, dates, vues JSON, PDF et services transversaux. |
| `domain/entity/` | Objets JPA qui correspondent aux tables PostgreSQL. |
| `domain/enums/` | Valeurs métier fermées, comme les rôles et statuts. |
| `domain/repository/` | Interfaces d'accès aux données ; Spring Data génère les opérations courantes. |
| `modules/` | Fonctionnalités métier, généralement organisées en contrôleur et service. |
| `seed/` | Données de démonstration activables par configuration. |

Les migrations SQL sont dans `src/main/resources/db/migration/`. Les tests unitaires sont sous `src/test/java/`; les scénarios d'intégration de l'API sont dans `scripts/`.

## 4. Le trajet d'une requête

Une requête suit généralement ce chemin :

```text
Frontend
  → Controller (route HTTP, lecture et validation de la demande)
  → Service (règles métier, transactions)
  → Repository (requêtes vers PostgreSQL)
  → Entity (représentation d'une ligne SQL)
  → Views / ApiResponse (construction du JSON renvoyé)
```

Exemple : `POST /api/v1/rendez-vous` arrive dans `RendezVousController`. Spring valide le corps JSON. Le contrôleur vérifie le profil patient et l'évaluation de triage, puis appelle `RendezVousService`. Le service vérifie la disponibilité et enregistre le rendez-vous avec le dépôt JPA. Enfin, une vue est enveloppée dans le format de réponse attendu par le frontend.

Les responsabilités sont séparées ainsi :

- **Controller** : URL, paramètres, corps JSON, statut HTTP et accès au contexte utilisateur.
- **Service** : règles métier et orchestration des dépôts ou services externes.
- **Repository** : lecture et écriture en base.
- **Entity** : correspondance avec une table.
- **DTO / record de requête** : structure attendue du JSON reçu, souvent avec des annotations de validation.
- **View** : sélection des champs exposés dans le JSON, utile notamment pour ne pas renvoyer les mots de passe.

## 5. Principaux domaines métier

| Module | Fonction |
|---|---|
| `auth` | Inscription patient, connexion, renouvellement de jeton, profil et mots de passe oubliés. |
| `patient` | Profil, dossier médical, consultations, paiements et pré-évaluation des symptômes. |
| `medecin` | Catalogue, spécialités et profil médecin. |
| `creneau` | Configuration des disponibilités des médecins. |
| `rendezvous` | Création, lecture, disponibilités et transitions de statut des rendez-vous. |
| `secretaire` | Tableaux de bord et traitement des demandes/rendez-vous du médecin lié. |
| `consultation` | Suivi des consultations et présence dans les sessions vidéo. |
| `ordonnance` | Création, consultation et téléchargement des ordonnances. |
| `paiement` | Paiements, factures, simulation et intégration PayDunya. |
| `prestation` | Prestations associées aux rendez-vous/consultations. |
| `chat`, `notification` | Messagerie et notifications des utilisateurs. |
| `admin`, `stats`, `settings` | Administration, indicateurs et paramètres. |

## 6. Authentification et rôles

À la connexion, l'API remet un jeton d'accès et un jeton de renouvellement. Pour appeler une route protégée, le client transmet le jeton d'accès dans l'en-tête :

```http
Authorization: Bearer <accessToken>
```

Le `JwtAuthFilter` vérifie le jeton et place l'identité dans le contexte de la requête. L'intercepteur `AuthInterceptor` examine ensuite `@RequireAuth` sur la méthode du contrôleur :

- sans identité valide : erreur **401** ;
- identité valide mais rôle non autorisé : erreur **403** ;
- rôle autorisé : le contrôleur peut continuer.

Les rôles principaux sont `patient`, `medecin`, `secretaire` et `admin`. Certains contrôleurs font aussi un contrôle de propriété : par exemple, un patient ne doit accéder qu'à ses propres rendez-vous.

Les mots de passe sont encodés avec BCrypt. L'application est sans session serveur (`STATELESS`). Les secrets JWT viennent des variables d'environnement `JWT_SECRET` et `JWT_REFRESH_SECRET`.

## 7. Règles notables du parcours de rendez-vous

Le flux patient comprend généralement ces étapes :

1. Le patient consulte le catalogue des médecins et les créneaux disponibles.
2. Il soumet une pré-évaluation de ses symptômes (`/api/v1/patient/triage-evaluations`).
3. Il crée le rendez-vous en transmettant l'identifiant de cette évaluation. Dans le code actuel, cette évaluation est obligatoire et appartient au patient connecté.
4. L'API vérifie le médecin, la spécialité conseillée et le créneau, puis crée un rendez-vous au statut `en_attente`.
5. Une secrétaire peut confirmer, rejeter ou annuler selon les règles de transition. Le paiement peut aussi faire évoluer le rendez-vous.
6. Les changements de statut sont contrôlés par `RendezVousTransitions` et inscrits dans `RendezVousTransitionLog`.

Les créneaux actifs viennent de la configuration du médecin. Le service vérifie les conflits avec les rendez-vous existants. S'il n'y a pas de créneau configuré, une plage par défaut en semaine est prévue par le code.

## 8. Pré-évaluation des symptômes

`TriageAiService` tente d'appeler l'API OpenAI et valide la structure de sa réponse avant de l'enregistrer. Si la clé n'est pas configurée ou si le service distant échoue, le triage local par règles (`TriageFallback`) est utilisé par défaut. Ce résultat sert à orienter le parcours et ne remplace pas un diagnostic médical. La bascule est contrôlée par `OPENAI_TRIAGE_FALLBACK`.

## 9. Données et migrations

Les entités JPA correspondent aux tables PostgreSQL, y compris les noms hérités du schéma Prisma (`User`, `RendezVous`, colonnes `createdAt`, etc.). La stratégie de nommage Hibernate est configurée pour les conserver. `ddl-auto: none` signifie qu'Hibernate ne crée ni ne modifie le schéma automatiquement.

Flyway gère les migrations placées dans `db/migration`, par exemple `V1__schema_initial.sql`. La configuration utilise `baseline-on-migrate` pour les bases existantes. Sur une base créée antérieurement par Prisma, vérifiez la procédure indiquée dans le README et utilisez une copie avant tout essai de migration.

## 10. Configuration et lancement

Le fichier `.env.example` répertorie les paramètres. Copiez-le en `.env`, puis adaptez au minimum :

- `DATABASE_URL` (connexion PostgreSQL) ;
- `JWT_SECRET` et `JWT_REFRESH_SECRET` (secrets longs et aléatoires) ;
- `FRONTEND_URL` (origine autorisée par CORS).

Pour les fonctions concernées, ajoutez aussi les réglages SMTP, PayDunya et OpenAI. Ne partagez pas le fichier `.env` : il contient des secrets.

Avec Docker :

```bash
cp .env.example .env
# Modifier .env, puis lancer :
docker compose up --build
```

Avec Maven et une base disponible :

```bash
mvn spring-boot:run
```

L'API écoute par défaut sur `http://localhost:5000`. Les routes pratiques sont `/health`, `/actuator/health`, l'interface `/api-docs` et le schéma `/api-docs.json`.

## 11. Format des réponses et erreurs

Les réponses de succès suivent en général ce contrat :

```json
{
  "success": true,
  "message": "Connexion réussie",
  "data": { }
}
```

Les erreurs sont converties de manière centralisée par `GlobalExceptionHandler`, souvent sous cette forme :

```json
{
  "success": false,
  "message": "Validation échouée",
  "errors": []
}
```

Les listes paginées renvoient les données et un objet `pagination` avec le total, la page, la limite et les indicateurs de page suivante/précédente.

## 12. Comment explorer le projet soi-même

Pour comprendre une fonctionnalité, suivez cet ordre :

1. Ouvrez son contrôleur dans `modules/<fonction>/` et repérez `@RequestMapping` et les annotations HTTP.
2. Lisez le DTO ou le `record` associé pour voir le JSON attendu.
3. Suivez l'appel vers la méthode du service pour comprendre les règles.
4. Regardez les repositories utilisés, puis les entités correspondantes.
5. Examinez `Views` et `ApiResponse` pour voir ce qui est renvoyé au frontend.
6. Cherchez le test associé sous `src/test/java` et lisez le scénario.

Pour les rendez-vous, commencez par `RendezVousController`, `RendezVousService`, `RendezVousTransitions` et `SlotAvailability`. Pour l'authentification, suivez `AuthController`, `AuthService`, `JwtService`, `JwtAuthFilter` et `AuthInterceptor`.

## 13. Tests et documentation interactive

Le README décrit les tests disponibles et leurs commandes (`mvn test` et scripts E2E). Vous pouvez aussi démarrer l'application puis ouvrir `/api-docs` pour parcourir les routes déclarées avec OpenAPI. Cette interface aide à voir les opérations, mais les annotations de rôle et les règles de propriété dans le code restent la source de vérité pour comprendre les autorisations.
