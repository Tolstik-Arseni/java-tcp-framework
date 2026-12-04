package crm.server.auth;

import annotations.Endpoint;
import annotations.PathVariable;
import annotations.ProcessedBy;
import annotations.RequestBody;
import annotations.RoutePrefix;
import annotations.TcpController;
import crm.common.dto.user.ChangeUserRequest;
import crm.common.dto.user.CreateUserRequest;
import crm.common.dto.user.UserView;
import crm.server.network.processor.UuidPathParam;
import enums.RequestMethod;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Component;
import java.util.List;
import java.util.UUID;

@TcpController
@Component
@RoutePrefix(pathPattern = "/users")
@PreAuthorize("hasRole('ADMIN')")
public class UserController {
    private final UserService service;

    public UserController(UserService service) { this.service = service; }

    @Endpoint(method = RequestMethod.GET, pathPattern = "/")
    public List<UserView> list() { return service.list(); }

    @Endpoint(method = RequestMethod.POST, pathPattern = "/")
    public UserView create(@RequestBody @Valid CreateUserRequest request) { return service.create(request); }

    @Endpoint(method = RequestMethod.PATCH, pathPattern = "/{id}")
    public void change(@PathVariable("id") @ProcessedBy(UuidPathParam.class) UUID id,
                       @RequestBody @Valid ChangeUserRequest request) {
        service.change(id, request.expectedVersion(), request.role(), request.active());
    }
}
