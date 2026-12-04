package crm.server.notification;

import annotations.Endpoint;
import annotations.PathVariable;
import annotations.ProcessedBy;
import annotations.RoutePrefix;
import annotations.TcpController;
import crm.common.dto.notification.NotificationView;
import crm.server.network.processor.UuidPathParam;
import enums.RequestMethod;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.UUID;

@TcpController
@Component
@RoutePrefix(pathPattern = "/notifications")
@PreAuthorize("isAuthenticated()")
public class NotificationController {
    private final NotificationService service;

    public NotificationController(NotificationService service) {
        this.service = service;
    }

    @Endpoint(method = RequestMethod.GET, pathPattern = "/mine")
    public List<NotificationView> getMyNotifications() {
        return service.getMyNotifications();
    }

    @Endpoint(method = RequestMethod.PATCH, pathPattern = "/{id}/read")
    public void markRead(@PathVariable("id") @ProcessedBy(UuidPathParam.class) UUID id) {
        service.markRead(id);
    }
}
