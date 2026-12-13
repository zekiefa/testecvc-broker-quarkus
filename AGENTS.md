# AGENTS.md — Broker de Hotéis (testecvc-broker-quarkus)

## O que é este projeto

API REST **B2B** que publica catálogo, tarifas e disponibilidade de hotéis — e, desde o
ADR-005, é **alocador**: possui o estoque e aceita `hold`/`confirm`. É o fornecedor do
serviço de reservas (`testecvc-quarkus`, na 8080).

Dois contratos:

| Contrato | Uso | Endpoints |
|---|---|---|
| **v1** | catálogo e cotação | `/v1/search`, `/v1/hotels`, `/v1/quotes`, `/v1/availability` |
| **v2** | alocação | `/v2/holds`, `/v2/holds/{id}/confirm`, `/v2/bookings` |

## Stack

Java 25 · Quarkus 4.0.1 · Maven 3.10 · PostgreSQL 16 · Flyway · Panache.

## Comandos

```bash
# Build (sem testes)
mvn clean package -DskipTests

# Testes + cobertura
mvn verify

# Mutação (PIT) — lento, use ao mexer em lógica de preço/estoque
mvn -Pmutation -Djacoco.skip=true test-compile pitest:mutationCoverage

# Só um teste
mvn test -Dtest=NomeDaClasse
```

> **Portas livres antes do `mvn verify`.** Os testes sobem WireMock em porta fixa; com o
> broker rodando em background o build falha com `Failed to bind`.

Se o JDK não for o 25 do ambiente, prefixe com
`JAVA_HOME=/mnt/e/developer/workspace/github/testecvc-quarkus/.tools/jdk25 PATH=$JAVA_HOME/bin:$PATH`.

## Rodar (fora do `quarkus:dev`)

```bash
docker run -d --name pg-broker -e POSTGRES_PASSWORD=postgres \
  -e POSTGRES_DB=broker -p 5433:5432 postgres:16-alpine

QUARKUS_DATASOURCE_JDBC_URL=jdbc:postgresql://localhost:5433/broker \
QUARKUS_DATASOURCE_USERNAME=postgres QUARKUS_DATASOURCE_PASSWORD=postgres \
java -jar target/quarkus-app/quarkus-run.jar
```

Em dev, `mvn quarkus:dev` sobe o Postgres via Dev Services. Health em `/q/health`,
contrato em `/q/openapi`.

**API keys de dev** (seed): `read-key-dev` (escopo `read`) e `admin-key-dev` (`read,admin`).

## Convenções

- **Contrato-first:** os YAMLs em `openapi/` são a fonte da verdade; o scan está desabilitado.
  Ao mudar endpoint, atualize o YAML correspondente.
- **Frescor explícito:** toda tarifa/disponibilidade publica `updatedAt`/`staleAfter`. Nunca
  devolver dado velho sem dizer que está velho — é o defeito que o broker existe para evitar.
- **`dataSource` propagado:** o comprador precisa saber a origem do dado (`SEED`, `ADMIN`, …).
- **API key + escopo por buyer:** filtro no `ApiKeyFilter`; o cliente vem do contexto, nunca de
  query param. Escopo `admin` para ingestão e consulta cruzada; `read` para catálogo.
- **Erros `application/problem+json`** (RFC 7807) com `traceId`.
- **Estoque é real:** `hold` consome allotment por noite; `confirm` converte tudo em reserva
  firme; hold não confirmado expira sozinho (TTL). Cuidado com testes que confirmam sem limpar.
- **Sem `@Valid` em container** (`List<T>`) — o Hibernate Validator 8 deprecou; aplique no tipo.

## Estrutura

```
src/main/java/br/com/cvc/broker/
  api/        recursos REST (Hotel, Quote, Availability, Admin, Hold, Booking)
  catalogue/  hotéis, quartos, planos, tarifas por data
  quoting/    cotação e preço
  search/     busca
  identity/   API keys e escopos
  web/        filtros (API key, traceId)
openapi/broker-v1.yaml   contrato de catálogo
openapi/broker-v2.yaml   contrato de alocação
```

## Qualidade

- `jacoco:check` no `mvn verify` (0.80). PR só é "pronto" com todos os checks verdes.
- Ao mexer em preço, estoque ou hold, rode a mutação (`-Pmutation`): o gate é 80% de mutantes mortos.
- Migrações Flyway são imutáveis depois de aplicadas — crie uma nova versão.

## Convenções de commit

`tipo: frase no imperativo` (ex.: `feat: publicar disponibilidade com staleAfter`).
Corpo explica o **porquê** e o efeito observável.

## Skills deste repositório

O conhecimento de fluxo vive em skills, não neste arquivo:

| Skill | quando carregar |
|---|---|
| `.agents/skills/issue-tracker` | antes de decidir se algo vira tarefa, quem pode fechar e como encerrar a sessão |
| `.agents/skills/beads-task-system` | para os comandos do `bd` (`prime`, `ready`, `create`, `claim`, `close`, dependências) |

Regra prática: **política** → `issue-tracker`; **comando** → `beads-task-system`.
Este `AGENTS.md` cobre o que é do projeto (build, testes, convenções de código).

> Mudança de **contrato** (v1 catálogo, v2 alocação) ou de **estoque** (hold/confirm) exige
> tarefa própria mesmo que pareça pequena: quebra consumidores ou pode gerar overbooking
> silencioso. A skill `issue-tracker` detalha.

