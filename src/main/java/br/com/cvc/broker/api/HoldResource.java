package br.com.cvc.broker.api;

import java.time.LocalDate;
import java.util.UUID;

import br.com.cvc.broker.api.dto.HoldRequest;
import br.com.cvc.broker.api.dto.HoldResponse;
import br.com.cvc.broker.quoting.HoldService;
import jakarta.validation.Valid;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.POST;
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

    private final HoldService holdService;

    public HoldResource(final HoldService holdService) {
        this.holdService = holdService;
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
