package crm.server.auth;

import annotations.Endpoint;
import annotations.RoutePrefix;
import annotations.TcpController;
import crm.common.dto.user.StaffView;
import enums.RequestMethod;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Component;

import java.util.List;

@TcpController
@Component
@RoutePrefix(pathPattern = "/staff")
@PreAuthorize("isAuthenticated()")
public class StaffController {
    private final StaffService service;

    public StaffController(StaffService service) {
        this.service = service;
    }

    @PreAuthorize("hasRole('TEAM_LEAD')")
    @Endpoint(method = RequestMethod.GET, pathPattern = "/managers")
    public List<StaffView> managers() {
        return service.managers();
    }

    @PreAuthorize("hasAnyRole('MANAGER', 'TEAM_LEAD')")
    @Endpoint(method = RequestMethod.GET, pathPattern = "/task-assignees")
    public List<StaffView> taskAssignees() {
        return service.taskAssignees();
    }
}
