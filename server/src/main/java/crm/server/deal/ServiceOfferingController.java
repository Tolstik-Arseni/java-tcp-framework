package crm.server.deal;

import annotations.Endpoint;
import annotations.PathVariable;
import annotations.ProcessedBy;
import annotations.RequestBody;
import annotations.RoutePrefix;
import annotations.TcpController;
import crm.common.dto.offering.OfferingRequest;
import crm.common.dto.offering.OfferingView;
import crm.server.network.processor.UuidPathParam;
import enums.RequestMethod;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Component;
import java.util.List;
import java.util.UUID;

@TcpController
@Component
@RoutePrefix(pathPattern = "/offerings")
@PreAuthorize("isAuthenticated()")
public class ServiceOfferingController {
    private final ServiceOfferingService service;

    public ServiceOfferingController(ServiceOfferingService service) { this.service = service; }

    @Endpoint(method = RequestMethod.GET, pathPattern = "/active")
    public List<OfferingView> active() { return service.list(false); }

    @Endpoint(method = RequestMethod.GET, pathPattern = "/all")
    public List<OfferingView> all() { return service.list(true); }

    @Endpoint(method = RequestMethod.POST, pathPattern = "/")
    public OfferingView create(@RequestBody @Valid OfferingRequest request) { return service.create(request); }

    @Endpoint(method = RequestMethod.PUT, pathPattern = "/{id}")
    public void update(@PathVariable("id") @ProcessedBy(UuidPathParam.class) UUID id,
                       @RequestBody @Valid OfferingRequest request) { service.update(id, request); }
}
