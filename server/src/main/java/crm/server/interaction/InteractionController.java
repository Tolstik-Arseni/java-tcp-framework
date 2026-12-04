package crm.server.interaction;

import annotations.Endpoint;
import annotations.PathVariable;
import annotations.ProcessedBy;
import annotations.RequestBody;
import annotations.RoutePrefix;
import annotations.TcpController;
import crm.common.dto.interaction.CreateDealInteractionRequest;
import crm.common.dto.interaction.InteractionView;
import crm.server.network.processor.UuidPathParam;
import enums.RequestMethod;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.UUID;

@TcpController
@Component
@RoutePrefix(pathPattern = "/interactions/deals")
@PreAuthorize("isAuthenticated()")
public class InteractionController {
    private final InteractionService service;

    public InteractionController(InteractionService service) {
        this.service = service;
    }

    @Endpoint(method = RequestMethod.POST, pathPattern = "/{dealId}")
    public InteractionView record(@PathVariable("dealId") @ProcessedBy(UuidPathParam.class) UUID dealId,
                                  @RequestBody @Valid CreateDealInteractionRequest request) {
        return service.recordDealInteraction(dealId, request);
    }

    @Endpoint(method = RequestMethod.GET, pathPattern = "/{dealId}")
    public List<InteractionView> history(@PathVariable("dealId") @ProcessedBy(UuidPathParam.class) UUID dealId) {
        return service.getDealHistory(dealId);
    }
}
