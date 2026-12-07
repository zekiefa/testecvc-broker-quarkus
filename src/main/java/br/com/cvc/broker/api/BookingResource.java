package br.com.cvc.broker.api;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import br.com.cvc.broker.api.dto.BookingView;
import br.com.cvc.broker.exceptions.BrokerException;
import br.com.cvc.broker.identity.ApiClientContext;
import br.com.cvc.broker.quoting.HoldService;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.QueryParam;
import jakarta.ws.rs.core.MediaType;

/**
 * Reservas firmes do cliente (contrato v2). Somente leitura.
 *
 * <p>O broker não guarda preço nem comissão: a reserva aqui é o hold confirmado,
 * agrupado por {@code holdId}.</p>
 */
@Path("/v2/bookings")
@Produces(MediaType.APPLICATION_JSON)
public class BookingResource {

    private static final int DEFAULT_WINDOW_DAYS = 30;

    private final HoldService holdService;
    private final ApiClientContext clientContext;

    public BookingResource(final HoldService holdService, final ApiClientContext clientContext) {
        this.holdService = holdService;
        this.clientContext = clientContext;
    }

    @GET
    public List<BookingView> listBookings(@QueryParam("checkIn") final LocalDate checkIn,
                    @QueryParam("checkOut") final LocalDate checkOut,
                    @QueryParam("apiClientId") final UUID apiClientId) {
        final var client = this.clientContext.require();
        final var target = apiClientId != null ? requireAdmin(client, apiClientId) : client.id();
        final var from = checkIn != null ? checkIn : LocalDate.now();
        final var to = checkOut != null ? checkOut : from.plusDays(DEFAULT_WINDOW_DAYS);
        if (!to.isAfter(from)) {
            throw new BrokerException("invalid-period", 400, "checkOut must be after checkIn");
        }
        return this.holdService.listBookings(target, from, to);
    }

    private static UUID requireAdmin(final br.com.cvc.broker.identity.AuthenticatedClient client,
                    final UUID apiClientId) {
        if (!client.scopes().contains("admin")) {
            throw new BrokerException("forbidden", 403,
                            "admin scope required to query another client");
        }
        return apiClientId;
    }
}
