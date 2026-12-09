package crm.server.idempotency;

import crm.common.protocol.Response;
import crm.server.auth.User;
import crm.server.auth.UserRole;
import crm.server.deal.Deal;
import crm.server.deal.DealController;
import crm.server.deal.DealRepository;
import crm.server.interaction.InteractionController;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Component;
import protocol.RequestContext;

@Component
public class DealReplayAccess implements ReplayAccessVerifier {
    private final DealRepository deals;
    public DealReplayAccess(DealRepository deals) { this.deals = deals; }

    public boolean supports(Class<?> controller) { return controller == DealController.class || controller == InteractionController.class; }

    public void verify(RequestContext context, Response response, User actor) {
        String parameter = context.getMatchResult().handlerMethod().sourceMethod().getDeclaringClass() == DealController.class ? "id" : "dealId";
        Deal deal = deals.findById(ReplayResources.pathId(context, parameter))
                .orElseThrow(() -> new AccessDeniedException("Сделка недоступна"));

        if (actor.getRole() != UserRole.TEAM_LEAD && !(actor.getRole() == UserRole.MANAGER
                && actor.getId().equals(deal.getOwner().getId())))
            throw new AccessDeniedException("Сделка недоступна");
    }
}
