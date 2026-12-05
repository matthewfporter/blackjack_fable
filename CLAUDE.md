# Blackjack Fable

Single-user Blackjack game, organized as a monorepo.

## Layout

- `backend/` — Java 25, Spring Boot 4, Maven, Spring Web, Spring Data JPA, PostgreSQL
- `frontend/` — Angular 22.3.0, standalone components (no NgModules)

## Architecture

- The backend owns all game logic: deck shuffling, dealing, hit/stand, and score persistence. The frontend only renders state and sends player actions.
- Keep REST endpoints clean under `/api/game/**` (history is `GET /api/game/history`).
- The backend serves on port 8083 and the frontend dev server on port 4202; backend CORS allows only `http://localhost:4202`, and the frontend calls `http://localhost:8083/api/game`.

## Database

Local PostgreSQL:

| Setting  | Value             |
|----------|-------------------|
| Host     | `localhost`       |
| Port     | `5432`            |
| Database | `blackjack_fable` |
| Username | `blackjack_admin` |
| Password | `postgres`        |

JDBC URL: `jdbc:postgresql://localhost:5432/blackjack_fable`

Connect with psql: `psql -h localhost -p 5432 -U blackjack_admin blackjack_fable`

These credentials are for local development only.

## Commands

### Backend (run from `backend/`)

Use `./mvnw` instead of `mvn` if the Maven wrapper is present.

- Build: `mvn clean package`
- Build without tests: `mvn clean package -DskipTests`
- Test: `mvn test`
- Single test class: `mvn test -Dtest=ClassName`
- Single test method: `mvn test -Dtest=ClassName#methodName`
- Run: `mvn spring-boot:run` (serves on http://localhost:8083)

### Frontend (run from `frontend/`)

- Install dependencies: `npm install`
- Build: `npm run build` (runs `ng build`)
- Test: `npm test` (runs `ng test`)
- Test once, no watch: `npm test -- --watch=false`
- Dev server: `npm start` (runs `ng serve`, http://localhost:4202; port set in `angular.json`)
