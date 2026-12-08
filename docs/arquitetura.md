# Arquitetura — Broker de Hotéis (v1.0)

| Campo | Valor |
|---|---|
| Versão | **v1.0 (as-built)** |
| Data | 2026-12-08 |
| Status | **Implementado e integrado.** Contratos v1 e v2 no ar; 61 testes |
| Projeto | repositório próprio: `testecvc-broker-quarkus` |
| Consumidor inicial | [testecvc-quarkus](https://github.com/zekiefa/testecvc-quarkus) (serviço de reservas), no papel de *buyer* |
| Épico | `tcq-ptp` |

---

## 1. Posicionamento do sistema

> **Uma frase:** API REST **B2B** que publica catálogo, tarifas e disponibilidade de hotéis de uma cidade — com **frescor explícito** — para que um comprador consiga cotar uma estadia sem inventar preço.

| Dimensão | Definição |
|---|---|
| Quem usa | Um **buyer** autenticado por API key. No v1, exatamente um: o serviço de reservas |
| Como é acionado | HTTP REST/JSON síncrono. Sem filas, sem jobs assíncronos no v1 |
| Natureza dos dados | **Durável e nosso:** hotéis, quartos, regimes, tarifas por data, disponibilidade publicada. **Nenhum dado pessoal** |
| Fronteira do sistema | Publicar catálogo, cotar estadia e informar disponibilidade. **Não** vende, não cobra, não reserva (v1) |
| **Fora de escopo (v1)** | Pagamento, PMS real, GDS, multi-moeda, precificação dinâmica, multi-tenant, scraping, reserva/hold |

**Ações essenciais** (sem elas a proposta não se sustenta): **publicar tarifa por data** e **cotar**.
Disponibilidade é obrigatória, mas informativa no v1 — ver R5.

### 1.1 Por que este projeto existe

O serviço de reservas depende de um broker que hoje é uma fixture com uma cidade fictícia. Isso
tem duas consequências medidas:

1. **Preço não é validável** — a tentativa de validação de mercado ([VAL-0001](https://github.com/zekiefa/testecvc-quarkus/blob/main/.super-pm/decisions.pt-BR.md)) foi inconclusiva porque não existe comparável no broker;
2. **Nada prova o caminho de integração** — contrato, frescor, falha de fornecedor e mapeamento de conteúdo nunca foram exercitados com dado realista.

O broker existe para fechar esse buraco sem exigir um fornecedor comercial.

---

## 2. Restrições e atributos de qualidade

### 2.1 Restrições

| # | Restrição | Origem |
|---|---|---|
| C1 | **1 pessoa**, projeto de estudo, custo ~zero | contexto |
| C2 | Reaproveitar a stack já dominada: Quarkus + PostgreSQL + Flyway + CI | decisão de reaproveitamento |
| C3 | **Sem PMS real** ⇒ a ingestão é por **push/admin + seed**; *scraping* está proibido | ausência de fornecedor |
| C4 | Um único *buyer* no v1 — mas **API key desde o primeiro dia** | evitar retrofit de identidade |
| C5 | Catálogo de **1 cidade × ~10 hotéis** no v1 | escopo aprovado |

### 2.2 Atributos de qualidade

| Atributo | Alvo | Como é garantido |
|---|---|---|
| **Frescor honesto** ⬅ restrição mais forte | toda tarifa devolve `updatedAt` e `staleAfter` | a resposta diz **quando** o dado foi atualizado; o comprador decide se confia |
| Consistência | tarifa e disponibilidade da mesma origem, no mesmo commit | transação única na ingestão |
| Contrato | estável, versionado `/v1`, apenas adição compatível | OpenAPI-first; contrato publicado antes do código |
| Latência | p99 < 100 ms para catálogo/quote (1 região) | read model pré-calculado, sem fan-out no v1 |
| Custo | 1 processo + 1 Postgres | nenhum serviço auxiliar |
| Segurança | API key obrigatória; sem dado pessoal; sem segredo no repositório | filtro de auth + chave por env |
| Observabilidade | `traceId`, health, métricas, erros RFC 7807 | mesmo padrão do serviço de reservas |

> **Onde este sistema morre primeiro:** vendendo **tarifa velha como se fosse atual**. Não é carga — é confiança. Por isso `staleAfter` é atributo de qualidade, não detalhe.

---

## 3. Arquitetura geral

### 3.1 Containers

```
   Operador (você)            Buyer (serviço de reservas)
        │                              │
        │ PUT /admin/...               │ GET /v1/... · POST /v1/quotes
        ▼                              ▼
   ┌──────────────────────────────────────────────────────────┐
   │  broker (1 processo Quarkus, porta 8081)                 │
   │                                                          │
   │  ┌────────────┐   ┌──────────────────┐   ┌────────────┐  │
   │  │ ingestion  │──▶│ catálogo/tarifas │──▶│  API v1    │  │
   │  │ (admin)    │   │  (read model)    │   │ (buyer)    │  │
   │  └────────────┘   └──────────────────┘   └────────────┘  │
   │         │                  │                    │        │
   │         └──────────┬───────┘                    │        │
   │                    ▼                            ▼        │
   │            PostgreSQL (Flyway)        api key · traceId  │
   │                                      problem+json        │
   └──────────────────────────────────────────────────────────┘
```

Um processo, um banco. Sem cache distribuído: o *read model* **é** a tabela.

### 3.2 Módulos

| Módulo | Responsabilidade | Regra |
|---|---|---|
| `catalog` | `Hotel`, `RoomType`, `RatePlan` | conteúdo; não conhece preço |
| `rates` | `Rate` por data/regime/pax, moeda | única fonte de tarifa |
| `availability` | `Availability` por data — allotment e stop-sell publicados | não bloqueia nada no v1 (R5) |
| `ingestion` | endpoints de admin (push) + seed declarado | só escreve; não lê para fora |
| `quoting` | soma de diárias, arredondamento `HALF_UP`, frescor | **puro**, sem I/O |
| `api` | filtros de API key, `traceId`, mapeamento de erro | borda |
| `mapping` | IDs externos (`provider`, `externalId`) | preparado para o agregador futuro |

### 3.3 Modelo de dados

| Tabela | Colunas principais | Constraints |
|---|---|---|
| `hotel` | `id`, `name`, `city_code`, `city_name`, `latitude`, `longitude`, `data_source` (`SEED`/`PUSH`), `updated_at` | `(city_code)` |
| `room_type` | `id`, `hotel_id FK`, `name`, `max_adults`, `max_children`, `capacity` | `FK hotel` |
| `rate_plan` | `id`, `room_type_id FK`, `name`, `board` (`RO`/`BB`/`HB`/`FB`), `cancellation_policy` | `FK room_type` |
| `rate` | `hotel_id`, `room_type_id`, `rate_plan_id`, `stay_date`, `adult_amount`, `child_amount`, `currency char(3)`, `updated_at` — valores **líquidos de atacado** (ver R9) | `PK(room_type_id, rate_plan_id, stay_date)`; `CHECK (adult_amount >= 0)` |
| `availability` | `room_type_id`, `stay_date`, `allotment`, `stop_sell` | `PK(room_type_id, stay_date)`; `CHECK (allotment >= 0)` |
| `api_client` | `id`, `name`, `key_hash`, `enabled`, `rate_limit_per_min` | `UNIQUE(key_hash)` |
| `mapping` *(vazio no v1)* | `entity_type`, `entity_id`, `provider`, `external_id` | `UNIQUE(provider, external_id)` |

Decisões embutidas: dinheiro em `numeric` + `BigDecimal`; **`data_source` é parte do contrato** —
dado sintético nunca se disfarça de real (é a armadilha que o *fixture* atual criou); tarifa é por
**data de estadia** (`stay_date`), não por período — o `quote` soma as noites.

### 3.4 Contrato de API (v1)

**Buyer** (API key no header `X-Api-Key`):

| Método | Caminho | Devolve |
|---|---|---|
| `GET` | `/v1/hotels?cityCode=&limit=&offset=` | lista paginada |
| `GET` | `/v1/hotels/{id}` | hotel + quartos + regimes |
| `POST` | `/v1/quotes` | preço por diária e total, com `breakdown` e `staleAfter` |
| `GET` | `/v1/availability?roomTypeId=&checkIn=&checkOut=` | por noite + mínimo do período |

**Admin** (API key com papel `admin`):

| Método | Caminho | Efeito |
|---|---|---|
| `PUT` | `/admin/hotels/{id}` | cria/atualiza catálogo |
| `PUT` | `/admin/rooms/{roomTypeId}/rates` | publica tarifas por intervalo de datas |
| `PUT` | `/admin/rooms/{roomTypeId}/availability` | publica allotment/stop-sell |

**Sempre**: `/q/openapi`, `/q/health`, `/q/metrics`; erros `application/problem+json` com
`type` estável e `traceId`.

`POST /v1/quotes` — corpo e forma da resposta:

```json
{ "hotelId": 1, "roomTypeId": 1, "ratePlanId": 1,
  "checkIn": "2027-04-10", "checkOut": "2027-04-13", "adults": 1, "children": 1 }
```

```json
{ "totalAmount": 4050.00, "currency": "BRL",
  "nights": [ { "date": "2027-04-10", "adult": 900.00, "child": 450.00 },
              { "date": "2027-04-11", "adult": 900.00, "child": 450.00 },
              { "date": "2027-04-12", "adult": 900.00, "child": 450.00 } ],
  "updatedAt": "2026-11-03T12:00:00Z", "staleAfter": "2026-11-03T12:15:00Z",
  "dataSource": "SEED" }
```

Valores **líquidos**: a taxa do comprador (hoje 5%) não faz parte deste número — `1350,00 × 3 = 4050,00` aqui, e o comprador publica `4.252,50`.

O comprador vê tarifa **e** validade. Sem `staleAfter`, o campo `staleAfter` seria decorativo —
por isso ele é obrigatório e o serviço de reservas pode (deve) recusar dado vencido.

### 3.5 Fluxo crítico — publicar tarifa e cotar

1. Operador envia `PUT /admin/rooms/{id}/rates` com um intervalo e preços por pax.
2. Validação: datas em ordem, preço ≥ 0, moeda ISO, regime existente.
3. Transação única: upsert de `rate` por `stay_date`; `updated_at = now()`; recalcula o *read model*.
4. Buyer chama `POST /v1/quotes`; o serviço lê as diárias **todas** do período.
5. Faltou alguma noite → **409** `incomplete-rate-period` (nunca cotar período com buraco).
6. Resposta com `breakdown`, `totalAmount`, `updatedAt`, `staleAfter`, `dataSource`.

### 3.6 Alocador (v2) — implementado

O que era "caminho aditivo" virou o contrato v2, sem quebrar o v1 (ADR-005 do serviço):

```
POST /v2/holds                  → segura allotment por noite por um TTL
POST /v2/holds/{holdId}/confirm → converte o hold inteiro em reserva firme
GET  /v2/holds                  → holds do cliente (admin consulta outro api_client)
GET  /v2/bookings               → reservas firmes (holds confirmados agrupados)
```

O v1 continua publicando catálogo/tarifas/disponibilidade; o serviço de reservas usa os dois:
v1 para cotar, v2 para alocar. O inventário agora tem dono no broker — o
[ADR-002](https://github.com/zekiefa/testecvc-quarkus/blob/main/docs/adr/ADR-002-fonte-da-verdade.md)
do serviço foi revisado para refletir isso.

## 4. Decisões (ADRs candidatos)

Estas decisões nascem aqui e viram ADRs numerados quando o código começar.

| # | Decisão | Adotado | Alternativa descartada (e o custo dela) |
|---|---|---|---|
| B1 | **Feed no v1, alocador no v2** (decisão exercida) | o v1 publica catálogo/tarifas/disponibilidade; o v2 (ADR-005) adiciona hold/confirm, o broker vira dono do estoque | **Alocador**: resolve reserva real, mas move o inventário, exige hold/expiração e invalida o ADR-002 — fazer depois, com sinal |
| B2 | **REST/JSON + OpenAPI-first** | simples, estável, debugável | **GraphQL** (modelo da Travelgate): poderoso para agregação, mas exige governança de query e cache que não temos; **gRPC**: ótimo interno, ruim como API externa |
| B3 | **Frescor explícito** (`updatedAt`/`staleAfter`) | o comprador decide com informação | **Cache silencioso**: engana o comprador e é exatamente o defeito que queremos evitar |
| B4 | **API key + rate limit por cliente** | B2B simples, sem OAuth | **OAuth2 client credentials**: correto em escala, cerimônia desnecessária para 1 buyer; **mTLS**: forte, operacionalmente caro |
| B5 | **Ingestão por push/admin + seed declarado** | funciona sem PMS | **Pull de PMS**: impossível sem PMS; **scraping**: proibido (legal e tecnicamente frágil) |
| B6 | **Tarifa por `stay_date`** | soma de noites é trivial e auditável | **Tarifa por faixa/período**: menos linhas, mais regra de interseção e mais bug |

**Pontos de travamento (lock-in):** o formato das respostas de `/v1` e o esquema da API key. Depois
de publicados, mudam só por adição.

---

## 5. Marcos

| Marco | Conteúdo | Aceite |
|---|---|---|
| **MB0 — Contrato e esqueleto** | OpenAPI v1 publicado, filtro de API key, RFC 7807, `traceId`, health/métricas, CI | `/q/openapi` lista os 4 endpoints; sem chave → 401 problem+json |
| **MB1 — Catálogo e cotação** | `hotel`/`room_type`/`rate_plan`/`rate`, seed de Serra Negra (~10 hotéis), `POST /v1/quotes` | cotação de 3 noites fecha com a soma das diárias; noite faltando → 409 |
| **MB2 — Ingestão e disponibilidade** | `PUT /admin/...`, `availability`, `staleAfter` real | publicar tarifa reflete na cotação; `staleAfter` avança com o TTL |
| **MB3 — Integração com o serviço de reservas** | trocar a fixture do `BrokerCatalog` pelo broker real | serviço de reservas cota e reserva contra o broker; validação de preço (VAL-0001) refeita com comparável real |
| **MB4 — Alocador (v2)** | `hold`/`confirm`/`bookings` | ✅ implementado: só a primeira noite era confirmada — corrigido no #18 |

### 5.1 Não faremos até haver sinal

| Item | Sinal que autoriza |
|---|---|
| Agregador de fornecedores (fan-out, mapeamento) | existir o **segundo** fornecedor real |
| Multi-moeda | houver venda fora do BRL |
| Precificação dinâmica | existir regra comercial que mude preço por demanda |
| Multi-tenant / B2B ≠ B2C | existir o segundo buyer com portfólio distinto |
| Integração com PMS | houver hotel disposto a conectar |

---

## 5.2 As-built (verificado na `main`)

| Capacidade | Estado | Onde |
|---|---|---|
| Contrato-first v1 e v2 | ✅ `/q/openapi` serve YAML estático em `openapi/`, scan desabilitado | [broker-v1.yaml](../openapi/broker-v1.yaml) · [broker-v2.yaml](../openapi/broker-v2.yaml) |
| API key por buyer + escopos `read`/`admin` | ✅ hash SHA-256, 401 genérico | [ApiKeyFilter.java](../src/main/java/br/com/cvc/broker/web/ApiKeyFilter.java) |
| Catálogo e cotação | ✅ `/v1/hotels`, `/v1/search`, `/v1/quotes` | [HotelResource.java](../src/main/java/br/com/cvc/broker/api/HotelResource.java) · [QuoteResource.java](../src/main/java/br/com/cvc/broker/api/QuoteResource.java) |
| Ingestão admin + disponibilidade publicada | ✅ `/admin/*`, `/v1/availability`, `staleAfter` | [AdminResource.java](../src/main/java/br/com/cvc/broker/api/AdminResource.java) |
| Alocador | ✅ `/v2/holds`, `confirm`, `/v2/bookings` | [HoldResource.java](../src/main/java/br/com/cvc/broker/api/HoldResource.java) · [BookingResource.java](../src/main/java/br/com/cvc/broker/api/BookingResource.java) |
| Frescor no consumo + `dataSource` | ✅ | [AvailabilityResource.java](../src/main/java/br/com/cvc/broker/api/AvailabilityResource.java) |
| Erros RFC 7807 + `traceId` | ✅ | [ProblemDetails.java](../src/main/java/br/com/cvc/broker/exceptions/) |
| CI | ✅ build, Sonar, CodeQL, Dependabot | [.github/workflows/ci.yml](../.github/workflows/ci.yml) |

**Suíte:** 61 testes em 10 classes; `jacoco:check` (0.80) no `mvn verify`.

---

## 6. Riscos

| # | Risco | Sev. | Mitigação |
|---|---|---|---|
| R1 | Vender tarifa velha como atual | **Alta** | `staleAfter` obrigatório + `updatedAt`; o comprador pode recusar |
| R2 | Divergência de mapeamento (quarto/regime) entre broker e comprador | Alta | IDs próprios no v1 + contrato explícito; `mapping` já modelado |
| R3 | **Seed virar "verdade"** e ninguém notar que é sintético | Alta | `data_source` no contrato — a resposta grita quando o dado é semeado |
| R4 | Disponibilidade publicada ≠ estoque real | Média | declarado informativo no v1; o comprador não deve vender com base nela |
| R5 | Premissa de buyer único | Média | API key desde o início; `rate_limit_per_min` já no modelo |
| R6 | `hold` com expiração traz deadlock/corrida | Média | só em MB4, com teste de concorrência como no serviço de reservas |
| R7 | Contrato publicado sem disciplina de versão | Média | `/v1` + apenas adição compatível; congelar em `docs/broker/` |
| R8 | Ingestão manual não escala além de ~10 hotéis | Baixa | aceitável no escopo; vira sinal para pull/PMS |
| R9 | **Tarifa de balcão publicada como atacado** | **Alta** | o contrato diz *net* e o broker não distingue: publicar o preço que o hóspede pagaria no site do hotel faz o comprador vender acima do mercado **sem erro nenhum aparecer** — mesmo `dataSource: PUSH`, mesma cotação válida. Mitigação: exigir líquido de atacado no cadastro e usar a validação do comprador (desvio **positivo** contra o preço público) como detector |

**Já coberto por decisão:** frescor explícito, erro tipado, idempotência de leitura, fronteira de segurança por API key, origem do dado declarada.

**Não coberto (consciente):** autenticação de usuário final, pagamento, cancelamento, SLA, backup/DR, notificação ao hotel.

---

## 7. Referências

- **Modelo de agregação e conectividade** — Travelgate `HotelX`: conexão única, códigos unificados de hotel/quarto/regime, divisão automática da busca conforme o limite de cada fornecedor, segmentação B2B/B2C e plugins de regra de negócio — [docs.travelgate.com](https://docs.travelgate.com/kb/connectivity-products/for-buyers/hotel-x/why-develop-hotel-x-explained/)
- **tutorial:30 — Seleção de API e comunicação entre serviços.** A fronteira vem antes do protocolo (síncrono/assíncrono, interno/externo); o contrato importa mais que o protocolo (entrada/saída, semântica de erro, idempotência, versionamento, limites, segurança); API externa pede estabilidade, não elegância. Base das decisões B2, B3 e B4.
- **ADR-002** do serviço de reservas — é o que a opção B (alocador) obriga a revisar.
- **[VAL-0001](https://github.com/zekiefa/testecvc-quarkus/blob/main/.super-pm/decisions.pt-BR.md)** — a validação inconclusiva que motivou este projeto.
