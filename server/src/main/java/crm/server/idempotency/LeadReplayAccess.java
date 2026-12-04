package crm.server.idempotency;

import crm.common.protocol.Response;
import crm.server.auth.User;
import crm.server.auth.UserRole;
import crm.server.lead.Lead;
import crm.server.lead.LeadController;
import crm.server.lead.LeadRepository;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Component;
import protocol.RequestContext;

@Component
public class LeadReplayAccess implements ReplayAccessVerifier {
    private final LeadRepository leads;
    public LeadReplayAccess(LeadRepository leads) { this.leads = leads; }
    public boolean supports(Class<?> controller) { return controller == LeadController.class; }
    public void verify(RequestContext context, Response response, User actor) {
        Lead lead = leads.findById(ReplayResources.pathOrResponseId(context, response, "id"))
                .orElseThrow(() -> new AccessDeniedException("Обращение недоступно"));
        if (actor.getRole() != UserRole.TEAM_LEAD && !(actor.getRole() == UserRole.MANAGER
                && lead.getOwner() != null && actor.getId().equals(lead.getOwner().getId())))
            throw new AccessDeniedException("Обращение недоступно");
    }
}
