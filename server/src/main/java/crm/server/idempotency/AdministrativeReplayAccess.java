package crm.server.idempotency;

import crm.common.protocol.Response;
import crm.server.auth.AuthController;
import crm.server.auth.User;
import crm.server.auth.UserController;
import crm.server.auth.UserRole;
import crm.server.deal.ServiceOfferingController;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Component;
import protocol.RequestContext;

@Component
public class AdministrativeReplayAccess implements ReplayAccessVerifier {
    public boolean supports(Class<?> controller) {
        return controller == UserController.class || controller == ServiceOfferingController.class || controller == AuthController.class;
    }
    public void verify(RequestContext context, Response response, User actor) {
        if (context.getMatchResult().handlerMethod().sourceMethod().getDeclaringClass() != AuthController.class
                && actor.getRole() != UserRole.ADMIN)
            throw new AccessDeniedException("Доступно только администратору");
    }
}
