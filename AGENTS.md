# AGENTS.md — Hotel Broker (testecvc-broker-quarkus)

## What this project is

A **B2B** REST API that publishes hotel catalog, rates and availability — and, since ADR-005, is
the **allocator**: it owns the inventory and accepts `hold`/`confirm`. It is the supplier for the
reservations service (`testecvc-quarkus`, on port 8080).

Two contracts:

| Contract | Purpose | Endpoints |
|---|---|---|
| **v1** | catalog and quoting | `/v1/search`, `/v1/hotels`, `/v1/quotes`, `/v1/availability` |
| **v2** | allocation | `/v2/holds`, `/v2/holds/{id}/confirm`, `/v2/bookings` |

## Stack

Java 25 · Quarkus 4.0.1 · Maven 3.10 · PostgreSQL 16 · Flyway · Panache.

## Commands

```bash
# Build (no tests)
mvn clean package -DskipTests

# Tests + coverage
mvn verify

# Mutation (PIT) — slow, use when touching pricing/inventory logic
mvn -Pmutation -Djacoco.skip=true test-compile pitest:mutationCoverage

# Single test
mvn test -Dtest=ClassName
```

> **Free the ports before `mvn verify`.** The tests start WireMock on a fixed port; with the
> broker running in the background the build fails with `Failed to bind`.

If the JDK is not the environment's 25, prefix with
`JAVA_HOME=/mnt/e/developer/workspace/github/testecvc-quarkus/.tools/jdk25 PATH=$JAVA_HOME/bin:$PATH`.

## Running (outside `quarkus:dev`)

```bash
docker run -d --name pg-broker -e POSTGRES_PASSWORD=postgres \
  -e POSTGRES_DB=broker -p 5433:5432 postgres:16-alpine

QUARKUS_DATASOURCE_JDBC_URL=jdbc:postgresql://localhost:5433/broker \
QUARKUS_DATASOURCE_USERNAME=postgres QUARKUS_DATASOURCE_PASSWORD=postgres \
java -jar target/quarkus-app/quarkus-run.jar
```

In dev, `mvn quarkus:dev` starts Postgres via Dev Services. Health at `/q/health`,
contract at `/q/openapi`.

**Dev API keys** (seed): `read-key-dev` (`read` scope) and `admin-key-dev` (`read,admin`).

## Conventions

- **Contract-first:** the YAMLs in `openapi/` are the source of truth; scanning is disabled.
  When you change an endpoint, update the matching YAML.
- **Explicit freshness:** every rate/availability publishes `updatedAt`/`staleAfter`. Never return
  stale data without saying it is stale — that is the defect this broker exists to prevent.
- **Propagated `dataSource`:** the buyer must know where the data came from (`SEED`, `ADMIN`, …).
- **API key + scope per buyer:** enforced in `ApiKeyFilter`; the client comes from the context,
  never from a query param. `admin` scope for ingestion and cross-client queries; `read` for catalog.
- **Errors are `application/problem+json`** (RFC 7807) with `traceId`.
- **Inventory is real:** `hold` consumes allotment per night; `confirm` turns all of it into a firm
  booking; an unconfirmed hold expires on its own (TTL). Be careful with tests that confirm without cleaning up.
- **No `@Valid` on containers** (`List<T>`) — Hibernate Validator 8 deprecated it; apply it to the type.

## Structure

```
src/main/java/br/com/cvc/broker/
  api/        REST resources (Hotel, Quote, Availability, Admin, Hold, Booking)
  catalogue/  hotels, rooms, plans, rates per date
  quoting/    quoting and pricing
  search/     search
  identity/   API keys and scopes
  web/        filters (API key, traceId)
openapi/broker-v1.yaml   catalog contract
openapi/broker-v2.yaml   allocation contract
```

## Quality

- `jacoco:check` runs in `mvn verify` (0.80). A PR is only "ready" with all checks green.
- When touching price, inventory or hold, run mutation testing (`-Pmutation`): the gate is 80% killed mutants.
- Flyway migrations are immutable once applied — create a new version.

## General Rules

### Commit conventions

`type: imperative sentence` (e.g. `feat: publish availability with staleAfter`).
The body explains the **why** and the observable effect.

### Context7 MCP

Always use Context7 MCP when I need library/API documentation, code generation, setup or
configuration steps without me having to explicitly ask.

---

## Skills in this repository

Process knowledge lives in skills, not in this file:

| Skill | When to load |
|---|---|
| `.agents/skills/issue-tracker` | before deciding whether something becomes a task, who may close it, and how a session ends |
| `.agents/skills/beads-task-system` | for the `bd` commands (`prime`, `ready`, `create`, `claim`, `close`, dependencies) |

Rule of thumb: **policy** → `issue-tracker`; **command** → `beads-task-system`.
This `AGENTS.md` covers what belongs to the project (build, tests, code conventions).

> A change to the **contract** (v1 catalog, v2 allocation) or to **inventory** (hold/confirm)
> requires its own task even when it looks small: it breaks consumers or can cause silent
> overbooking. The `issue-tracker` skill covers this.
