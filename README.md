# Job Application Tracker

A free web app to keep track of every job you apply to. Create an account, add applications, move them through your pipeline, and get reminded about deadlines and applications that need a follow-up. Each account is private: nobody else can see your list.

**Live app:** `<add your Render URL here>`

## Features
- **Accounts:** sign up with name, email and password. Passwords are hashed with BCrypt; logins use signed JWT tokens.
- **Private data:** every query is scoped to the logged-in user. Another user's application id returns 404, the same as a missing one.
- **Pipeline strip:** count per stage (To apply, Applied, Test, Interview, Offer, Rejected, No reply); click a stage to filter.
- **Needs action:** deadlines within 7 days, and applications with no reply after 14 days.
- **Table:** sortable columns, status dropdown on every row, search by company, role or notes.
- **Import / export:** download all your applications as a JSON file, or import one (all rows are checked first; nothing is saved if any row is invalid).
- **Delete account:** removes the account and all its applications.
- **Abuse limits:** 10 failed logins per email lock that email for 15 minutes; at most 2,000 applications per account.

## Tech stack
- **Backend:** Java 17, Spring Boot 3, Spring Web (REST), Spring Security (OAuth2 resource server, HS256 JWT), Spring Data JPA (Hibernate), Bean Validation, PostgreSQL in production, H2 for local development and tests
- **Frontend:** React 18, Vite, Fetch API
- **Tests:** JUnit 5, Mockito, MockMvc with real security against H2
- **Deployment:** one Docker image (React is built and served by Spring Boot), Render free web service, Neon free PostgreSQL

## Project structure
```
Dockerfile                 builds React, then Spring Boot with React inside, then a small runtime image
render.yaml                Render Blueprint (one free web service)
docker-compose.yml         production setup on your own computer (app + PostgreSQL)
backend/src/main/java/com/vignya/tracker/
  auth/                    register, login, me, delete account; login attempt limiter
  security/                SecurityConfig (JWT, BCrypt, CORS), CurrentUser
  config/                  DatabaseConfig (reads DATABASE_URL), HealthController
  entity/                  AppUser, JobApplication (belongs to a user), ApplicationStatus
  dto/                     request/response records with validation
  repository/              JobApplicationRepository (owner-scoped queries), UserRepository
  service/                 JobApplicationService (business rules, import)
  controller/              JobApplicationController
  exception/               GlobalExceptionHandler, ApiException
backend/src/test/java/...  API tests (auth, isolation between users, import, limits), unit tests
frontend/src/              App.jsx, api.js, components/ (AuthScreen, AccountMenu, table, dialogs)
```

## Run it locally (development)

**Backend** (port 8080, needs Java 17+ and Maven):
```bash
cd backend
mvn spring-boot:run
```
Without `DATABASE_URL` it uses an in-memory H2 database, so no setup is needed (data resets on restart).

**Frontend** (port 5173, needs Node.js 18+):
```bash
cd frontend
npm install
npm run dev
```
Open http://localhost:5173 and create an account.

**Tests:**
```bash
cd backend
mvn test
```
No Maven installed? With Docker Desktop running, from the project folder:
```bash
docker run --rm -v "%cd%\backend:/app" -w /app maven:3.9-eclipse-temurin-17 mvn -q -B test
```
(In PowerShell use `${PWD}\backend` instead of `%cd%\backend`.)

**Production setup on your computer** (app + PostgreSQL in Docker):
```bash
docker compose up --build
```
Open http://localhost:8090

## Deploy for free (Render + Neon)

1. **Database (Neon, free, does not expire):** sign up at neon.com, create a project (region: Asia Pacific, Singapore), and copy the connection string from **Connect**. It looks like
   `postgresql://neondb_owner:...@ep-xxxx.ap-southeast-1.aws.neon.tech/neondb?sslmode=require`
2. **Push this project to GitHub.**
3. **Render:** sign up at render.com with GitHub → **New → Blueprint** → pick the repository. Render reads `render.yaml`, asks for `DATABASE_URL` (paste the Neon string) and generates `JWT_SECRET` itself. Click **Deploy**.
4. The first build takes about 5–10 minutes. Your app is then live at `https://<service-name>.onrender.com`.

Notes on the free plans:
- Render's free web service sleeps after 15 minutes without visitors; the next visit takes about a minute to wake it.
- Neon's free database sleeps after 5 minutes idle and wakes in under a second. It includes 1 GB of storage.
- Every push to `main` redeploys automatically.

## Configuration
| Variable | What it does | Default |
|---|---|---|
| `DATABASE_URL` | PostgreSQL connection string (`postgresql://user:pass@host/db` or `jdbc:postgresql://...`) | in-memory H2 |
| `JWT_SECRET` | secret used to sign login tokens; keep it private | a development value |
| `PORT` | port to listen on | 8080 |
| `CORS_ALLOWED_ORIGINS` | comma-separated origins allowed to call the API from another address | `http://localhost:5173` |

## REST API
All `/api/applications` endpoints need `Authorization: Bearer <token>`.

| Method | Endpoint | Description | Success |
|---|---|---|---|
| POST | `/api/auth/register` | Create account `{name, email, password}` → `{token, user}` | 201 |
| POST | `/api/auth/login` | Log in `{email, password}` → `{token, user}` | 200 |
| GET | `/api/auth/me` | Current user | 200 |
| DELETE | `/api/auth/me` | Delete account and all its applications | 204 |
| GET | `/api/applications?status=&q=` | List your applications | 200 |
| GET | `/api/applications/stats` | Counts per status | 200 |
| GET | `/api/applications/{id}` | One application | 200 |
| POST | `/api/applications` | Create | 201 |
| POST | `/api/applications/import` | Create many from a JSON array | 200 |
| PUT | `/api/applications/{id}` | Update | 200 |
| PATCH | `/api/applications/{id}/status` | Change status `{status}` | 200 |
| DELETE | `/api/applications/{id}` | Delete | 204 |
| GET | `/api/health` | Health check (no login) | 200 |

Errors come back as JSON, e.g. `{"status":400,"message":"Validation failed","fieldErrors":{"company":"Company is required"}}`. Missing or other users' ids return 404; a missing or expired token returns 401.

## Statuses
`TODO`, `APPLIED`, `TEST`, `INTERVIEW`, `OFFER`, `REJECTED`, `NO_REPLY`
