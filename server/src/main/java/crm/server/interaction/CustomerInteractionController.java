package crm.server.interaction;

import annotations.Endpoint;
import annotations.PathVariable;
import annotations.ProcessedBy;
import annotations.RequestBody;
import annotations.RoutePrefix;
import annotations.TcpController;
import crm.common.dto.interaction.CreateCustomerInteractionRequest;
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
@RoutePrefix(pathPattern = "/interactions/customers")
@PreAuthorize("isAuthenticated()")
public class CustomerInteractionController {
    private final InteractionService service;

    public CustomerInteractionController(InteractionService service) { this.service = service; }

    @Endpoint(method = RequestMethod.GET, pathPattern = "/{id}")
    public List<InteractionView> history(@PathVariable("id") @ProcessedBy(UuidPathParam.class) UUID id) {
        return service.getCustomerHistory(id);
    }

    @Endpoint(method = RequestMethod.POST, pathPattern = "/{id}")
    public InteractionView record(@PathVariable("id") @ProcessedBy(UuidPathParam.class) UUID id,
                                  @RequestBody @Valid CreateCustomerInteractionRequest request) {
        return service.recordCustomerInteraction(id, request);
    }
}
