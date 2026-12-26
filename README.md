# API Santé SN — version Spring Boot

Backend de la plateforme de télémédecine **Santé SN**, réécrit en **Java 21 / Spring Boot 3.5**
à partir de l'API Node.js/Express/Prisma d'origine.

Le **contrat d'API est identique** : mêmes 137 routes (`/api/v1/...`), mêmes formats de réponse
(`{ success, message, data }`), mêmes noms de champs JSON. Le frontend React existant fonctionne
sans modification : seule l'URL de l'API change si le port change (par défaut **5000**, comme avant).

---

## 1. Pile technique

| Rôle | Ancienne API (Node) | Nouvelle API (Spring Boot) |
|---|---|---|
| Langage / exécution | TypeScript, Node.js 20 | Java 21 (LTS) |
| Framework web | Express | Spring Web MVC (`@RestController`) |
| Accès aux données | Prisma ORM | Spring Data JPA / Hibernate 6 |
| Migrations | `prisma migrate` | **Flyway** (`src/main/resources/db/migration`) |
| Validation des entrées | Zod | Bean Validation (`@Valid`, `@NotBlank`, `@Pattern`…) |
| Authentification | jsonwebtoken + middleware | Spring Security + filtre JWT (java-jwt, HS256) |
| Autorisations par rôle | `httpKernel.allow(...)` | annotation `@RequireAuth(roles = …)` + intercepteur |
| Mots de passe | bcryptjs (coût 12) | `BCryptPasswordEncoder(12)` — hachages existants compatibles |
| Gestion des erreurs | `AppError` + `errorMiddleware` | `AppException` + `@RestControllerAdvice` |
| Documentation | swagger-jsdoc | springdoc-openapi (`/api-docs`) |
| Emails | Nodemailer | Spring Mail (`JavaMailSender`) |
| Appels externes (PayDunya, OpenAI) | `fetch` | `RestClient` |
| Santé / supervision | `/health` | `/health` + Spring Boot Actuator (`/actuator/health`, `/actuator/metrics`) |
| Tests | ts-node + scripts Bash | JUnit 5 + scripts Bash E2E (inchangés) |

## 2. Organisation du code

```
src/main/java/sn/santesn/api/
├── SanteSnApplication.java      Point d'entrée
├── config/                      Sécurité, CORS, base de données, Swagger
├── security/                    JWT, filtre, @RequireAuth, intercepteur, utilisateur courant
├── common/                      Réponses, erreurs, vues JSON, dates, PDF, emails
├── domain/
│   ├── entity/                  20 entités JPA (mêmes tables que Prisma)
│   ├── enums/                   6 énumérations (Role, StatutRendezVous…)
│   └── repository/              Dépôts Spring Data JPA
├── modules/                     15 modules métier (contrôleur + service)
│   auth, rendezvous, creneau, medecin, paiement, consultation, ordonnance,
│   patient (dont triage IA), secretaire, admin, prestation, notification,
│   chat, settings, stats
└── seed/                        Données de démonstration (optionnelles)
```

## 3. Démarrage

### Prérequis
- JDK 21 et Maven 3.9 (ou Docker)
- PostgreSQL 16 (local ou Neon)

### Option A — tout en local avec Docker
```bash
cp .env.example .env          # puis renseigner JWT_SECRET et JWT_REFRESH_SECRET
docker compose up --build     # PostgreSQL + API sur http://localhost:5000
```

### Option B — avec Maven
```bash
cp .env.example .env          # renseigner DATABASE_URL, JWT_SECRET, JWT_REFRESH_SECRET
mvn spring-boot:run
```
Le fichier `.env` est lu automatiquement (même format que celui de l'API Node).

### Réutiliser la base Neon existante
Il suffit de reprendre `DATABASE_URL` / `DIRECT_URL` de l'ancien `.env`.
- Les tables créées par Prisma sont reprises telles quelles (mêmes noms de tables et de colonnes).
- Au premier démarrage, Flyway constate que la base existe déjà et la marque comme « version 1 »
  **sans rien recréer ni supprimer** (`baseline-on-migrate`).
- Les mots de passe et les jetons JWT existants restent valides (mêmes algorithmes, mêmes secrets).

> Conseil : testez d'abord sur une **branche Neon** (copie de la base) avant de pointer sur la production.

### Données de démonstration
`APP_SEED_DEMO=true` crée (si absents) un admin, 5 médecins avec leurs créneaux, 4 secrétaires,
5 patients et 6 médicaments. Mot de passe de tous ces comptes fictifs : `password123`.
Exemples : `admin.santesn@gmail.com`, `dr.maley@gmail.com`, `fatou@gmail.com`, `patient1@gmail.com`.

## 4. Points d'accès utiles

| URL | Description |
|---|---|
| `/` | Accueil JSON de l'API avec les liens de santé et de documentation |
| `GET /health` | Disponibilité (même réponse que l'API Node) |
| `GET /actuator/health` | Contrôle de santé (Docker, CI/CD, supervision) |
| `/api-docs` | Swagger UI |
| `/api-docs.json` | Spécification OpenAPI |

## 5. Tests

```bash
mvn test                                   # tests unitaires JUnit 5
API_ROOT=http://localhost:5000 bash scripts/test-e2e-patient.sh   # parcours complet patient
bash scripts/test-mobile-money-flow.sh     # flux de paiement mobile (mode simulation)
```

Tests unitaires fournis (`src/test/java`) :
- `RendezVousTransitionsTest` — machine d'état du rendez-vous (12 assertions, reprises de l'API Node)
- `SlotAvailabilityTest` — calcul des créneaux libres et des conflits
- `TriageFallbackTest` — triage de secours sans IA (urgence, cas bénin, patient à risque…)
- `JwtServiceTest` — génération / vérification / falsification des jetons
- `PhonesTest`, `DatesTest`, `DataSourceConfigTest`, `AdminArchiveNamingTest`, `AuthServicePathologiesTest`

Le script E2E a été mis à jour : il réalise maintenant la **pré-évaluation IA**, devenue obligatoire
avant toute prise de rendez-vous, et choisit un jour ouvré.

## 6. CI/CD (GitHub Actions)

- **CI (`ci.yml`)** se lance sur les push et pull requests vers `main` ou `develop`, ainsi qu'à la
  demande. Il exécute `mvn -B verify`, démarre l'API avec un PostgreSQL 16 temporaire pour le parcours
  E2E, puis construit l'image Docker. Les rapports JUnit et E2E sont disponibles dans les artefacts
  de l'exécution GitHub Actions. Les clés du CI sont des valeurs de test, séparées de Neon et des
  secrets de production.
- **CD (`cd.yml`)** attend la fin du workflow CI. Il agit seulement si le CI a réussi pour un push
  sur `main` provenant de ce dépôt. Il publie l'image dans GHCR avec un tag correspondant au commit
  et le tag `latest`, puis appelle le hook Render avec le SHA du commit validé.
- **Source Render** : le service est relié au dépôt GitHub. Render déploie donc le commit du dépôt
  et construit l'application avec le `Dockerfile`. L'image GHCR est aussi publiée, mais le service
  Render actuel ne la consomme pas. Pour garder le CI comme barrière de déploiement, désactiver
  l'auto-déploiement Render et laisser le hook GitHub Actions déclencher le déploiement.

Secrets et configuration : `RENDER_DEPLOY_HOOK_URL` est un secret du dépôt GitHub, dans **Settings →
Secrets and variables → Actions**. Les variables utilisées par l'application (`DATABASE_URL`, clés
JWT et services activés) se configurent dans l'environnement du service Render. Le fichier local
`.env` reste ignoré par Git ; `.env.example` ne doit contenir que des exemples.

Pour suivre le pipeline, ouvrir l'onglet **Actions** du dépôt : un push sur `main` lance d'abord le
CI, puis le CD si tous les contrôles réussissent. Les journaux de chaque job indiquent l'étape à
corriger en cas d'échec.

### Revue agentique des pull requests

Le workflow `agent-review.yml` envoie le diff à l'API OpenAI Responses et publie une revue avec des
suggestions de correctifs dans un commentaire de PR. L'agent ne pousse aucun commit et n'exécute pas
le code de la PR. Les PR ouvertes depuis une branche du dépôt sont analysées automatiquement ; pour
une PR provenant d'un fork, lancer **Revue agentique des pull requests** manuellement depuis l'onglet
Actions et saisir son numéro.

Configurer `OPENAI_API_KEY` comme secret GitHub dans **Settings → Secrets and variables → Actions**.
La variable `OPENAI_MODEL` est facultative ; sa valeur par défaut est `gpt-6.2-sol`. Le diff transmis
à OpenAI est limité à 100 000 caractères et les chemins de fichiers de secrets courants sont masqués.

## 7. Différences volontaires avec l'API Node (corrections de sécurité)

Le contrat d'API est conservé, mais quelques failles de l'ancienne version ont été corrigées :

1. **Mots de passe jamais renvoyés** : plusieurs routes secrétaire/admin renvoyaient le compte
   utilisateur complet (`include: { user: true }`), donc le hachage du mot de passe. Toutes les
   réponses passent désormais par des « vues » qui excluent `password` et `rememberToken`.
2. **Un médecin ne peut modifier que son propre profil** (`PUT /medecins/:id`) ; avant, n'importe
   quel médecin pouvait modifier n'importe quel profil.
3. **Chacun ne voit que ses propres consultations** : un patient n'accède qu'à ses consultations et
   prestations (`/consultations/:id`, `/consultations/patient/:id`, `/prestations/...`), et la liste
   `GET /consultations` est limitée aux consultations du médecin concerné pour un médecin ou une
   secrétaire ; avant, aucun contrôle de propriétaire.
4. **Mise à jour d'un patient par l'admin** : seuls les champs envoyés sont modifiés ; avant, la date
   de naissance était effacée si elle n'était pas renvoyée.
5. **Statuts validés** : un statut de consultation ou de prestation inconnu renvoie une erreur 400
   au lieu d'une erreur 500.
6. **Traçabilité** : les changements de statut dus aux paiements sont aussi inscrits dans le journal
   des transitions de rendez-vous.
7. **Webhook PayDunya** : la signature est comparée en temps constant.

## 8. État des vérifications

La présence de tests, de scripts et de workflows décrit les contrôles prévus par le dépôt ; elle ne
prouve pas à elle seule qu'ils ont été exécutés avec succès sur un commit donné. Avant de qualifier
une fonctionnalité de « vérifiée » dans le mémoire, archivez la sortie de `mvn verify`, les rapports
JUnit, le résultat E2E et l'identifiant du commit. Le déploiement, les mesures de performance, la
restauration, l'accessibilité et l'intégration réelle des fournisseurs demandent également leurs
propres preuves.

État détaillé et limites documentaires : voir [CONFORMITE_MEMOIRE.md](CONFORMITE_MEMOIRE.md).
# Sante-SN221
# Sante-SN221
# Sante-SN221
