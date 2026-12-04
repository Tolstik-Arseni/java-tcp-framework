package crm.server.auth;

import annotations.Endpoint;
import annotations.PublicRoute;
import annotations.RequestBody;
import annotations.RoutePrefix;
import annotations.TcpController;
import crm.common.dto.auth.LoginRequest;
import crm.common.dto.auth.LoginResponse;
import crm.common.dto.auth.CurrentUserView;
import enums.RequestMethod;
import integration.security.Auth;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Component;

@TcpController
@Component
@RoutePrefix(pathPattern = "/auth")
public class AuthController {
    private final AuthService service;

    public AuthController(AuthService service) {
        this.service = service;
    }

    @PublicRoute
    @Endpoint(method = RequestMethod.POST, pathPattern = "/login")
    public LoginResponse login(@RequestBody @Valid LoginRequest request) {
        return service.login(request.login(), request.password());
    }

    @PreAuthorize("isAuthenticated()")
    @Endpoint(method = RequestMethod.GET, pathPattern = "/me")
    public CurrentUserView me() {
        return service.currentProfile();
    }

    @PreAuthorize("isAuthenticated()")
    @Endpoint(method = RequestMethod.POST, pathPattern = "/logout")
    public void logout(@Auth("jti") String sessionId) {
        service.logout(sessionId);
    }
}
