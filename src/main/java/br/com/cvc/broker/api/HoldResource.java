package br.com.cvc.broker.api;

import java.time.LocalDate;
import java.util.UUID;

import br.com.cvc.broker.api.dto.HoldRequest;
import br.com.cvc.broker.api.dto.HoldResponse;
import br.com.cvc.broker.api.dto.HoldView;
import br.com.cvc.broker.exceptions.BrokerException;
import br.com.cvc.broker.identity.ApiClientContext;
import br.com.cvc.broker.quoting.HoldService;
import jakarta.validation.Valid;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.QueryParam;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;

/** Hold e confirm de estoque para o bedbank B2B (ADR-005). */
@Path("/v2/holds")
@Consumes(MediaType.APPLICATION_JSON)
@Produces(MediaType.APPLICATION_JSON)
public class HoldResource {

    /** Janela máxima quando o cliente não informa o período. */
    private static final int DEFAULT_WINDOW_DAYS = 30;

    private final HoldService holdService;
    private final ApiClientContext clientContext;

    public HoldResource(final HoldService holdService, final ApiClientContext clientContext) {
        this.holdService = holdService;
        this.clientContext = clientContext;
    }

    /**
     * Holds da agência autenticada no período. Somente leitura.
     *
     * <p>O cliente vem da API key, nunca de parâmetro: um cliente não consulta o outro.</p>
     */
    @GET
    public java.util.List<HoldView> listHolds(@QueryParam("checkIn") final LocalDate checkIn,
                    @QueryParam("checkOut") final LocalDate checkOut) {
        final var client = this.clientContext.require();
        final var from = checkIn != null ? checkIn : LocalDate.now();
        final var to = checkOut != null ? checkOut : from.plusDays(DEFAULT_WINDOW_DAYS);
        if (!to.isAfter(from)) {
            throw new BrokerException("invalid-period", 400, "checkOut must be after checkIn");
        }
        return this.holdService.listByClient(client.id(), from, to);
    }

    /** Bloqueia allotment por noite por um TTL. Retorna holdId e expiracao. */
    @POST
    public Response createHold(@Valid final HoldRequest request) {
        final var result = this.holdService.createHold(request.apiClientId(), request.roomTypeId(),
                        request.ratePlanId(), request.checkIn(), request.checkOut(),
                        request.allotmentPerNight());
        return Response.status(201)
                        .entity(new HoldResponse(result.holdId(), result.expiresAt(), result.nightsCount()))
                        .build();
    }

    /** Converte um hold ativo em reserva firme. */
    @POST
    @Path("{holdId}/confirm")
    public Response confirmHold(@PathParam("holdId") final UUID holdId) {
        this.holdService.confirmHold(holdId);
        return Response.ok().entity("{\"holdId\":\"" + holdId + "\",\"status\":\"CONFIRMED\"}").build();
    }
}
