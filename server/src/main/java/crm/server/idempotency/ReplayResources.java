package crm.server.idempotency;

import crm.common.protocol.Response;
import org.springframework.security.access.AccessDeniedException;
import protocol.RequestContext;
import java.util.Map;
import java.util.UUID;

final class ReplayResources {
    private ReplayResources() { }

    static UUID pathId(RequestContext context, String name) {
        try { return UUID.fromString(context.getMatchResult().params().get(name)); }
        catch (RuntimeException e) { throw new AccessDeniedException("Невозможно проверить доступ к результату", e); }
    }

    static UUID pathOrResponseId(RequestContext context, Response response, String name) {
        String id = context.getMatchResult().params().get(name);
        if (id == null && response.getBody() instanceof Map<?, ?> body && body.get("id") instanceof String value) id = value;
        try { return UUID.fromString(id); }
        catch (RuntimeException e) { throw new AccessDeniedException("Невозможно проверить доступ к результату", e); }
    }
}
