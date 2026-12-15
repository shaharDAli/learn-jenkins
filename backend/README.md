# Order Service Backend

The backend is a Spring Boot 3 REST service for the Jenkins Order Desk application. It stores orders in MySQL and exposes JSON APIs for listing, creating, and updating orders.

## Technology

- Java 17
- Spring Boot 3.5
- Spring Web and Bean Validation
- Spring JDBC
- Flyway
- MySQL 8 for local/deployment use
- H2 in MySQL compatibility mode for tests
- Maven

## Prerequisites

- JDK 17 or later
- Maven 3.6.3 or later
- MySQL, or Docker with Docker Compose

## Configuration

The application uses these environment variables:

| Variable | Default | Purpose |
| --- | --- | --- |
| `ORDER_DB_URL` | `jdbc:mysql://127.0.0.1:3307/order_desk` | MySQL JDBC URL |
| `ORDER_DB_USER` | `order_desk` | Database user |
| `ORDER_DB_PASSWORD` | `order_desk_dev` | Database password |
| `SERVER_PORT` | `8080` | HTTP port |

The standard workspace MySQL configuration is available from the repository root:

```sh
docker compose up -d --wait mysql
```

From the `backend` directory, start the service:

```sh
mvn spring-boot:run
```

The API is then available at `http://localhost:8080`.

To use another port:

```sh
# Windows PowerShell
$env:SERVER_PORT = "8081"
mvn spring-boot:run
```

Flyway automatically applies migrations in `src/main/resources/db/migration` at startup.

## API

| Method | Path | Success response | Description |
| --- | --- | --- | --- |
| `GET` | `/api/orders` | `200 OK` | List all orders |
| `GET` | `/api/orders/{id}` | `200 OK` | Get one order |
| `POST` | `/api/orders` | `201 Created` | Create a pending order |
| `PATCH` | `/api/orders/{id}/status` | `200 OK` | Update an order status |
| `GET` | `/actuator/health` | `200 OK` | Overall application health |
| `GET` | `/actuator/health/liveness` | `200 OK` | Liveness probe |
| `GET` | `/actuator/health/readiness` | `200 OK` | Readiness probe |

Create an order:

```sh
curl -X POST http://localhost:8080/api/orders ^
  -H "Content-Type: application/json" ^
  -d "{\"customer\":\"Sam Lee\",\"item\":\"Notebook\",\"total\":18.50}"
```

The create response includes a `Location` header such as `/api/orders/1005`.

Update its status:

```sh
curl -X PATCH http://localhost:8080/api/orders/1005/status ^
  -H "Content-Type: application/json" ^
  -d "{\"status\":\"PROCESSING\"}"
```

Customer names and items are required. Customer names have a maximum length of 100 characters, and items have a maximum length of 120 characters. Totals must be greater than zero, with at most eight integer digits and two fractional digits.

## Status transitions

Valid transitions are:

- `PENDING` -> `PROCESSING` or `CANCELLED`
- `PROCESSING` -> `SHIPPED` or `CANCELLED`
- `SHIPPED` -> no further transitions
- `CANCELLED` -> no further transitions

Repeating the current status is successful. An invalid transition returns `409 Conflict`.

Other response behavior:

- Invalid request data: `400 Bad Request`
- Unknown order: `404 Not Found`

## Database migrations

Migration files use Flyway's numbered naming convention:

```text
src/main/resources/db/migration/V1__create_orders.sql
src/main/resources/db/migration/V2__seed_sample_orders.sql
```

Add later schema changes as new `Vn__description.sql` files. Do not modify migrations that may already have run in a deployed database.

## Testing

The backend has four test layers:

- **Unit tests** (`*Test.java`) use JUnit 5 and Mockito. `OrderServiceTest` tests the order status rules and service behavior with a mocked JDBC repository. It does not start Spring or connect to a database.
- **Controller tests** (`*Test.java`) use `@WebMvcTest` and MockMvc with a mocked service. They check the HTTP contract and request validation without connecting to a database.
- **H2 API regression test** (`OrderApiTest.java`) retains the existing Spring Boot test against an isolated in-memory H2 database and applies the Flyway migrations.
- **MySQL integration tests** (`*IT.java`) run the complete Spring Boot application against a disposable MySQL 8 Testcontainers database. They verify Flyway migrations, seeded rows, persistence, retrieval, and status updates against MySQL itself. Dynamic properties point Spring at the container; these tests do not use the development database.

The MySQL integration tests require Docker Desktop or another Docker-compatible runtime to be installed and running. They fail the build if Docker or the container is unavailable; they are not silently skipped.

Run unit and controller tests (and the H2 regression test) without Docker:

```sh
mvn clean test
```

Run a specific unit or controller class:

```sh
mvn -Dtest=OrderServiceTest test
mvn -Dtest=OrderControllerTest test
```

Run only the MySQL integration class by name through the verification lifecycle (the unit-test phase also runs):

```sh
mvn -Dit.test=OrderApiIT verify
```

Run all tests, including the MySQL integration tests:

```sh
mvn clean verify
```

Surefire JUnit XML reports are written to `target/surefire-reports/`; Failsafe integration-test reports are written to `target/failsafe-reports/`.

Coverage includes every supported status transition and terminal-state rejection, repeated statuses, unknown orders, service input trimming, valid and invalid request bodies, required and blank fields, customer/item length boundaries, order total minimum/maximum and precision boundaries, creation response status and `Location`, health probes, and database persistence/retrieval/status updates.

## Build and run the JAR

Build the executable JAR:

```sh
mvn -B -ntp clean package
```

The output is:

```text
target/order-service-0.0.1-SNAPSHOT.jar
```

Run it after setting database variables if needed:

```sh
java -jar target/order-service-0.0.1-SNAPSHOT.jar
```
