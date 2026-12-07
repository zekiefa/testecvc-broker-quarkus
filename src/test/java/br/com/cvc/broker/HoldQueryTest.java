package br.com.cvc.broker;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.notNullValue;

import java.time.LocalDate;

import org.junit.jupiter.api.Test;

import br.com.cvc.broker.identity.ApiClientRepository;
import br.com.cvc.broker.identity.ApiKeyRegistry;
import io.quarkus.test.junit.QuarkusTest;
import io.restassured.http.ContentType;
import jakarta.inject.Inject;

/**
 * Consulta de holds por api_client autenticado (reconciliação por agência).
 */
@QuarkusTest
class HoldQueryTest {

    private static final String READ_KEY = "read-key-dev";
    private static final LocalDate CHECK_IN = LocalDate.of(2027, 4, 10);
    private static final LocalDate CHECK_OUT = LocalDate.of(2027, 4, 13);

    @Inject
    ApiClientRepository apiClients;

    @Inject
    ApiKeyRegistry registry;

    @Inject
    br.com.cvc.broker.quoting.HoldRepository holds;

    @org.junit.jupiter.api.BeforeEach
    void clean() {
        io.quarkus.narayana.jta.QuarkusTransaction.requiringNew().run(holds::deleteAll);
    }

    private java.util.UUID clientId(final String key) {
        return registry.findClient(key).orElseThrow().id();
    }

    private void createHold(final java.util.UUID clientId, final long roomTypeId) {
        given().header("X-Api-Key", READ_KEY)
                        .contentType(ContentType.JSON)
                        .body("{\"apiClientId\":\"" + clientId + "\",\"roomTypeId\":" + roomTypeId
                                        + ",\"ratePlanId\":1,\"checkIn\":\"" + CHECK_IN
                                        + "\",\"checkOut\":\"" + CHECK_OUT + "\",\"allotmentPerNight\":1}")
                        .when().post("/v2/holds")
                        .then().statusCode(201);
    }

    @Test
    void shouldListHoldsOfAuthenticatedClient() {
        final var clientId = clientId(READ_KEY);
        createHold(clientId, 1L);

        given().header("X-Api-Key", READ_KEY)
                        .queryParam("checkIn", CHECK_IN.toString())
                        .queryParam("checkOut", CHECK_OUT.toString())
                        .when().get("/v2/holds")
                        .then().statusCode(200)
                        .body("size()", is(3))
                        .body("[0].holdId", notNullValue())
                        .body("[0].status", notNullValue());
    }

    @Test
    void shouldRequireApiKey() {
        given().queryParam("checkIn", CHECK_IN.toString())
                        .queryParam("checkOut", CHECK_OUT.toString())
                        .when().get("/v2/holds")
                        .then().statusCode(401);
    }

    @Test
    void shouldRejectInvalidPeriod() {
        given().header("X-Api-Key", READ_KEY)
                        .queryParam("checkIn", CHECK_OUT.toString())
                        .queryParam("checkOut", CHECK_IN.toString())
                        .when().get("/v2/holds")
                        .then().statusCode(400);
    }

    @Test
    void shouldNotListHoldsOfAnotherClient() {
        final var clientId = clientId(READ_KEY);
        createHold(clientId, 2L);

        // dev-admin é outro cliente: não enxerga os holds do dev-reader
        given().header("X-Api-Key", "admin-key-dev")
                        .queryParam("checkIn", CHECK_IN.toString())
                        .queryParam("checkOut", CHECK_OUT.toString())
                        .when().get("/v2/holds")
                        .then().statusCode(200)
                        .body("size()", is(0));
    }

    @Test
    void shouldLetAdminQueryAnotherClient() {
        final var readerId = clientId(READ_KEY);
        createHold(readerId, 3L);

        given().header("X-Api-Key", "admin-key-dev")
                        .queryParam("apiClientId", readerId.toString())
                        .queryParam("checkIn", CHECK_IN.toString())
                        .queryParam("checkOut", CHECK_OUT.toString())
                        .when().get("/v2/holds")
                        .then().statusCode(200)
                        .body("size()", is(3));
    }

    @Test
    void shouldForbidReadClientFromQueryingAnotherClient() {
        final var adminId = clientId("admin-key-dev");

        given().header("X-Api-Key", READ_KEY)
                        .queryParam("apiClientId", adminId.toString())
                        .queryParam("checkIn", CHECK_IN.toString())
                        .queryParam("checkOut", CHECK_OUT.toString())
                        .when().get("/v2/holds")
                        .then().statusCode(403);
    }
}
