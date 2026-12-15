# Jenkins Order Desk

This workspace contains a Spring Boot REST service in `backend/` and an Angular dashboard in `frontend/`. The dashboard lists orders, filters them by status, creates orders, updates their status, and displays API health. MySQL stores orders across restarts. Order totals use USD.

## Run locally

Install JDK 17 or later, Maven 3.6.3 or later, and Node.js 24 with npm. The backend uses port 8080 and the Angular dev server proxies API requests to it.

Start MySQL from the workspace root with Docker Compose:

```sh
docker compose up -d --wait mysql
```

The development database listens on port 3307. Its named Docker volume keeps orders between container restarts. Flyway creates the table and loads sample orders on first startup, then records the scripts in `flyway_schema_history`. Add future schema changes as new numbered SQL files under `backend/src/main/resources/db/migration/`. Use `ORDER_DB_URL`, `ORDER_DB_USER`, and `ORDER_DB_PASSWORD` to point the backend at a different MySQL instance.

In one terminal:

```sh
cd backend
mvn spring-boot:run
```

In a second terminal:

```sh
cd frontend
npm ci
npm start
```

Open [Order Desk](http://localhost:4200) and [API health](http://localhost:8080/actuator/health).

If Jenkins already uses port 8080, set `SERVER_PORT=8081` in the backend terminal and `ORDER_API_URL=http://localhost:8081` in the frontend terminal before starting the apps. In PowerShell, set these with `$env:SERVER_PORT = '8081'` and `$env:ORDER_API_URL = 'http://localhost:8081'` respectively.

## API

| Method | Path | Behavior |
| --- | --- | --- |
| GET | `/api/orders` | List orders |
| GET | `/api/orders/{id}` | Fetch an order or return 404 |
| POST | `/api/orders` | Create a pending order and return 201 with its Location |
| PATCH | `/api/orders/{id}/status` | Change status or return 409 for a disallowed transition |
| GET | `/actuator/health` | Overall health |
| GET | `/actuator/health/liveness` | Liveness probe |
| GET | `/actuator/health/readiness` | Readiness probe |

A create request takes JSON such as `{"customer":"Sam Lee","item":"Notebook","total":18.50}`. A status request takes JSON such as `{"status":"PROCESSING"}`. Pending orders can move to processing or cancelled. Processing orders can move to shipped or cancelled. Shipped and cancelled orders are final. Repeating the current status succeeds. Invalid request data returns 400.

## Test and build

| Project | Command from its directory | Output |
| --- | --- | --- |
| Backend | `mvn -B -ntp clean verify` | Runnable JAR and JUnit XML under `target/` |
| Frontend | `npm ci`, then `npm run test:ci` | JUnit XML in `test-results/junit.xml` |
| Frontend | `npm run build` | Static files in `dist/order-dashboard/browser/` |

The backend tests run the same Flyway migrations against an isolated H2 database in MySQL compatibility mode, so the Jenkins build does not need a running MySQL server.

## Build in Jenkins

1. Commit the workspace to a Git repository accessible to Jenkins.
2. Use a Jenkins agent with Git, Java, Maven, Node.js 24 and npm on its PATH. Install the Jenkins Pipeline, Git, and JUnit plugins.
3. Create a **Pipeline** job and select **Pipeline script from SCM**. Choose **Git**, enter the repository URL and branch, and leave the script path as `Jenkinsfile`.
4. Click **Build Now**. Open **Test Result** on the build to inspect both test suites and **Artifacts** to download the service JAR and Angular bundle.

The pipeline uses `sh` on Unix and `bat` on Windows. The Angular tests run headlessly in Node.js. The pipeline stops when a build or test command fails and attempts to publish any test report from a stage that ran.

To practice diagnosing a failed build, temporarily change an expected status in either test suite, commit it, and rebuild. Inspect the failing assertion in Jenkins, then restore the expected value and rebuild. The Angular artifact needs a static host that routes `/api/` and `/actuator/` to the backend. The development proxy handles those routes during `npm start`.
