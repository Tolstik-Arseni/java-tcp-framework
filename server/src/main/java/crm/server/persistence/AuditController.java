package crm.server.persistence;

import annotations.Endpoint;
import annotations.PathVariable;
import annotations.ProcessedBy;
import annotations.RoutePrefix;
import annotations.TcpController;
import crm.common.dto.audit.AuditView;
import crm.server.network.processor.UuidPathParam;
import enums.RequestMethod;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Component;
import java.util.List;
import java.util.UUID;

@TcpController
@Component
@RoutePrefix(pathPattern = "/audit")
@PreAuthorize("isAuthenticated()")
public class AuditController {
    private final AuditService service;

    public AuditController(AuditService service) { this.service = service; }

    @Endpoint(method = RequestMethod.GET, pathPattern = "/{type}/{id}")
    public List<AuditView> history(@PathVariable("type") String type,
                                   @PathVariable("id") @ProcessedBy(UuidPathParam.class) UUID id) {
        return service.history(type, id);
    }
}
