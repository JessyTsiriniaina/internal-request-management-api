# Internal Request Management API

API REST Spring Boot pour la gestion des demandes internes d'une organisation : employés,
départements, demandes (congé, matériel, achat, support IT, autre), commentaires et workflow
d'approbation, avec authentification JWT et permissions par rôle.

## 1. Project overview

Le système applique une machine à états stricte aux demandes et des règles métier explicites :
un employé ne modifie que ses demandes `PENDING`, seuls les managers/admins peuvent approuver
ou rejeter, une demande rejetée ne peut pas être approuvée directement, la consultation est
limitée par rôle et département, et une demande `URGENT` exige une justification.

Le projet est un backend seul (pas de frontend, pas de microservices), pensé pour rester
maîtrisable tout en démontrant une architecture d'application d'entreprise.

## 2. Features

- Inscription / connexion, mots de passe hashés avec BCrypt, JWT signé et expirable.
- Rôles `EMPLOYEE`, `MANAGER`, `ADMIN` appliqués côté serveur (`@PreAuthorize` + contrôles métier).
- CRUD des départements, utilisateurs, demandes et commentaires (soft delete).
- Workflow : `PENDING → IN_PROGRESS → APPROVED | REJECTED`, et `PENDING | IN_PROGRESS → CANCELLED`.
- Recherche, filtrage dynamique et pagination via specifications JPA.
- Validation Bean Validation sur les DTO + validation métier dans les services.
- Format d'erreur unique `{timestamp, status, error, message, path}`, sans stack trace client.
- Documentation OpenAPI / Swagger UI.
- Migrations Flyway reproductibles sur PostgreSQL.

## 3. Architecture

```
HTTP client
   ↓
controller/   → DTO validés, @PreAuthorize, aucun calcul métier
   ↓
service/      → règles métier, transactions, droits de propriété/département
   ↓
repository/   → Spring Data JPA + specifications
   ↓
PostgreSQL
```

Autres paquets : `entity/` (JPA, jamais exposée), `dto/<feature>/` (records), `mapper/` (à la main),
`security/` (JWT, `UserPrincipal`, gestionnaires 401/403), `exception/`, `config/`, `enums/`,
`specification/`. Toutes les routes sont préfixées par `/api` via `ApiPrefixConfig`.

## 4. Technologies

| Composant | Version |
| --- | --- |
| Java / Spring Boot | 25 / 4.1.1 |
| Spring Security / Spring Framework | 7.1.1 / 7.0.9 |
| PostgreSQL / Hibernate / Flyway | 18 (recommandé) / 7.4.5.Final / 12.4.0 |
| jjwt / springdoc-openapi | 0.13.0 / 3.1.1 |
| JUnit 5 / Mockito / Maven Wrapper | fournis par Spring Boot 4.1.1 |

Les tests d'intégration utilisent un PostgreSQL local ; Testcontainers n'est pas utilisé.

## 5. Database schema

Flyway migre automatiquement `V1` à `V7` au démarrage (SQL PostgreSQL, `ddl-auto: validate`) :

| Migration | Rôle |
| --- | --- |
| V1 | Création de `departments`, `request_types`, `users`, `requests`, `request_comments` et index |
| V2 | Soft delete des demandes |
| V3 | Unicité des noms de département insensible à la casse |
| V4 | Colonnes de workflow (`started_at`, `approved_at`, `rejected_at`, raisons, `cancelled_at`) |
| V5 | Soft delete des commentaires |
| V6 | Séparation de `users.name` en `first_name` / `last_name` |
| V7 | Données de référence : 5 départements et 5 types de demande (aucun utilisateur) |

Tables principales : `users(id, first_name, last_name, email, password, role, department_id, …)`,
`departments(id, name, description)`, `request_types(id, name, description, active, created_at)`,
`requests(id, title, description, status, priority, type_id, created_by_id, assigned_to_id, …)` et
`request_comments(id, content, request_id, author_id, created_at, deleted_at)`.

Enums : rôles `EMPLOYEE|MANAGER|ADMIN`, statuts `PENDING|IN_PROGRESS|APPROVED|REJECTED|CANCELLED`,
priorités `LOW|MEDIUM|HIGH|URGENT`.

Le premier compte `ADMIN` n'est **jamais** créé par une migration : il est inséré hors bande
(voir `BOOTSTRAP_ADMIN.local.md`, fichier local gitignoré). Ensuite, l'admin peut créer des
managers via `POST /api/users`.

## 6. API endpoints

Toutes les routes sont sous `/api`. La colonne « Accès » indique le rôle minimal ; les routes
publiques n'exigent pas de JWT.

| Méthode | Endpoint | Accès |
| --- | --- | --- |
| `POST` | `/api/auth/register` | public |
| `POST` | `/api/auth/login` | public |
| `GET` | `/api/users/me` | authentifié |
| `GET` | `/api/users` | MANAGER, ADMIN |
| `GET` | `/api/users/{id}` | soi-même, MANAGER, ADMIN |
| `POST` | `/api/users` | ADMIN |
| `PUT` | `/api/users/{id}` | ADMIN |
| `DELETE` | `/api/users/{id}` | ADMIN |
| `GET` | `/api/departments` | public |
| `GET` | `/api/departments/{id}` | public |
| `POST`, `PUT` | `/api/departments`, `/api/departments/{id}` | MANAGER, ADMIN |
| `DELETE` | `/api/departments/{id}` | ADMIN |
| `GET` | `/api/request-types`, `/api/request-types/{id}` | public |
| `POST`, `GET` | `/api/requests` | authentifié |
| `GET`, `PUT`, `DELETE` | `/api/requests/{id}` | authentifié (propriétaire/manager/admin selon la règle) |
| `PATCH` | `/api/requests/{id}/start-progress`, `/approve`, `/reject`, `/assign` | MANAGER, ADMIN |
| `PATCH` | `/api/requests/{id}/cancel` | propriétaire, MANAGER, ADMIN |
| `POST`, `GET` | `/api/requests/{requestId}/comments` | authentifié |
| `DELETE` | `/api/requests/{requestId}/comments/{commentId}` | auteur, MANAGER, ADMIN |

`GET /api/requests` accepte `status`, `priority`, `typeId`, `createdById`, `assignedToId`,
`department` (id **ou** nom), `includeDeleted`, `page`, `size` et `sort`. Exemple :

```
GET /api/requests?status=PENDING&priority=HIGH&department=IT&page=0&size=20
```

Les erreurs suivent toujours le même envelope :

```json
{
  "timestamp": "2026-11-30T12:00:00Z",
  "status": 404,
  "error": "NOT_FOUND",
  "message": "Request not found: 12",
  "path": "/api/requests/12"
}
```

Documentation interactive : `/swagger-ui.html` (schéma JSON : `/v3/api-docs`). Les captures
d'écran Swagger peuvent être prises depuis cette UI ; elles ne sont pas générées automatiquement
dans ce dépôt.

## 7. Authentication

`register` crée systématiquement un compte `EMPLOYEE` :

```bash
curl -X POST http://localhost:8080/api/auth/register \
  -H 'Content-Type: application/json' \
  -d '{"firstName":"Ada","lastName":"Lovelace","email":"ada@example.com","password":"password123","departmentId":3}'
```

**Contrat cassant volontaire : le champ `role` n'existe pas.** L'envoi de `"role":"ADMIN"` est
rejeté avec un `400` (unknown property), jamais ignoré silencieusement. Utilisez `POST
/api/users` avec un token ADMIN pour créer des managers/admins.

`login` renvoie `{ "token", "tokenType": "Bearer", "expiresInMs", "user" }`. Ensuite :

```bash
curl -H 'Authorization: Bearer <token>' http://localhost:8080/api/users/me
```

Le secret JWT est obligatoire : l'application refuse de démarrer sans `JWT_SECRET` (≥ 32 bytes,
64 recommandés pour HS512). `JWT_EXPIRATION_MS` vaut 1 heure par défaut.

## 8. How to run

Prérequis : JDK 25, PostgreSQL accessible, variables d'environnement `DB_URL`, `DB_USERNAME`,
`DB_PASSWORD`, `JWT_SECRET` (voir `.env.example` ; copier vers `.env` pour un usage local, ce
fichier est gitignoré).

```bash
cp .env.example .env      # puis renseigner les valeurs locales
./mvnw spring-boot:run    # http://localhost:8080
```

Pour une production, générer un secret dédié avec `openssl rand -base64 48` et l'injecter
comme variable d'environnement, jamais dans Git.

## 9. Docker setup

```bash
docker compose up --build
```

Le compose démarre `postgres:18-alpine` (volume persistant `postgres_data`, healthcheck) puis
l'API (build multi-stage Maven/Temurin 25, utilisateur non-root), uniquement lorsque la base est
`healthy`. Les variables `DB_NAME`, `DB_USERNAME`, `DB_PASSWORD`, `JWT_SECRET`,
`JWT_EXPIRATION_MS` et `API_PORT` sont lues depuis `.env` ou l'environnement ; `DB_PASSWORD` et
`JWT_SECRET` sont obligatoires. L'API répond sur `http://localhost:8080` et Swagger sur
`http://localhost:8080/swagger-ui.html`. Arrêt avec `docker compose down` (ajouter `-v` pour
supprimer le volume de données).

## 10. Tests

```bash
./mvnw test
```

La suite compte **51 tests** : unitaires (services, JUnit 5 + Mockito) et d'intégration
(`MockMvc` + JWT réels, transactions annulées après chaque test). Elle nécessite une base
PostgreSQL locale dédiée, créée une fois :

```sql
CREATE DATABASE internal_request_management_test;
```

Le profil `test` (`src/test/resources/application-test.yaml`) utilise `TEST_DB_URL`,
`TEST_DB_USERNAME` / `TEST_DB_PASSWORD` (avec repli sur `DB_*`) et un secret JWT fictif. Aucun
secret réel n'est versionné. La CI GitHub Actions fournit un service PostgreSQL équivalent et
exécute `./mvnw verify` à chaque push et pull request sur `main`.

## License

MIT — voir `LICENSE`.
