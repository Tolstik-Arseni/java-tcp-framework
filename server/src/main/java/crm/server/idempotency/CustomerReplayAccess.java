package crm.server.idempotency;

import crm.common.protocol.Response;
import crm.server.auth.User;
import crm.server.auth.UserRole;
import crm.server.customer.Customer;
import crm.server.customer.CustomerController;
import crm.server.customer.CustomerRepository;
import crm.server.interaction.CustomerInteractionController;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Component;
import protocol.RequestContext;

@Component
public class CustomerReplayAccess implements ReplayAccessVerifier {
    private final CustomerRepository customers;
    public CustomerReplayAccess(CustomerRepository customers) { this.customers = customers; }

    public boolean supports(Class<?> controller) { return controller == CustomerController.class || controller == CustomerInteractionController.class; }

    public void verify(RequestContext context, Response response, User actor) {
        Customer customer = customers.findById(ReplayResources.pathId(context, "id"))
                .orElseThrow(() -> new AccessDeniedException("Клиент недоступен"));

        if (actor.getRole() != UserRole.TEAM_LEAD && !(actor.getRole() == UserRole.MANAGER
                && actor.getId().equals(customer.getOwner().getId())))
            throw new AccessDeniedException("Клиент недоступен");
    }
}
