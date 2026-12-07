package br.com.cvc.broker;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.notNullValue;

import java.time.LocalDate;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import br.com.cvc.broker.identity.ApiKeyRegistry;
import br.com.cvc.broker.quoting.HoldRepository;
import io.quarkus.test.junit.QuarkusTest;
import io.restassured.http.ContentType;
import jakarta.inject.Inject;

/**
 * GET /v2/bookings — reservas firmes (holds confirmados) por api_client.
 */
@QuarkusTest
class BookingQueryTest {

    private static final String READ_KEY = "read-key-dev";
    private static final String ADMIN_KEY = "admin-key-dev";
    private static final LocalDate CHECK_IN = LocalDate.of(2027, 4, 10);
    private static final LocalDate CHECK_OUT = LocalDate.of(2027, 4, 13);

    @Inject
    ApiKeyRegistry registry;

    @Inject
    HoldRepository holds;

    @BeforeEach
    void clean() {
        io.quarkus.narayana.jta.QuarkusTransaction.requiringNew().run(holds::deleteAll);
    }

    private java.util.UUID clientId(final String key) {
        return registry.findClient(key).orElseThrow().id();
    }

    /** Cria e confirma um hold, devolvendo o holdId. */
    private java.util.UUID confirmedHold(final long roomTypeId) {
        final var clientId = clientId(READ_KEY);
        final var holdId = given().header("X-Api-Key", READ_KEY)
                        .contentType(ContentType.JSON)
                        .body("{\"apiClientId\":\"" + clientId + "\",\"roomTypeId\":" + roomTypeId
                                        + ",\"ratePlanId\":1,\"checkIn\":\"" + CHECK_IN
                                        + "\",\"checkOut\":\"" + CHECK_OUT + "\",\"allotmentPerNight\":1}")
                        .when().post("/v2/holds")
                        .then().statusCode(201)
                        .extract().path("holdId");

        given().header("X-Api-Key", READ_KEY)
                        .contentType(ContentType.JSON)
                        .when().post("/v2/holds/" + holdId + "/confirm")
                        .then().statusCode(200);
        return java.util.UUID.fromString(holdId.toString());
    }

    @Test
    void shouldListConfirmedBookings() {
        confirmedHold(1L);

        given().header("X-Api-Key", READ_KEY)
                        .queryParam("checkIn", CHECK_IN.toString())
                        .queryParam("checkOut", CHECK_OUT.toString())
                        .when().get("/v2/bookings")
                        .then().statusCode(200)
                        .body("size()", is(1))
                        .body("[0].holdId", notNullValue())
                        .body("[0].nights", is(3))
                        .body("[0].checkIn", is(CHECK_IN.toString()))
                        .body("[0].checkOut", is(CHECK_OUT.toString()));
    }

    @Test
    void shouldNotListActiveHoldsAsBookings() {
        // hold criado mas não confirmado
        given().header("X-Api-Key", READ_KEY)
                        .contentType(ContentType.JSON)
                        .body("{\"apiClientId\":\"" + clientId(READ_KEY) + "\",\"roomTypeId\":2,"
                                        + "\"ratePlanId\":1,\"checkIn\":\"" + CHECK_IN
                                        + "\",\"checkOut\":\"" + CHECK_OUT + "\",\"allotmentPerNight\":1}")
                        .when().post("/v2/holds")
                        .then().statusCode(201);

        given().header("X-Api-Key", READ_KEY)
                        .queryParam("checkIn", CHECK_IN.toString())
                        .queryParam("checkOut", CHECK_OUT.toString())
                        .when().get("/v2/bookings")
                        .then().statusCode(200)
                        .body("size()", is(0));
    }

    @Test
    void shouldLetAdminQueryAnotherClient() {
        confirmedHold(3L);
        final var readerId = clientId(READ_KEY);

        given().header("X-Api-Key", ADMIN_KEY)
                        .queryParam("apiClientId", readerId.toString())
                        .queryParam("checkIn", CHECK_IN.toString())
                        .queryParam("checkOut", CHECK_OUT.toString())
                        .when().get("/v2/bookings")
                        .then().statusCode(200)
                        .body("size()", is(1));
    }

    @Test
    void shouldRequireApiKey() {
        given().queryParam("checkIn", CHECK_IN.toString())
                        .queryParam("checkOut", CHECK_OUT.toString())
                        .when().get("/v2/bookings")
                        .then().statusCode(401);
    }
}
