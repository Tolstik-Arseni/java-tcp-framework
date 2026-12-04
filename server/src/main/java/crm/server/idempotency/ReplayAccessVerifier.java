package crm.server.idempotency;

import crm.common.protocol.Response;
import crm.server.auth.User;
import protocol.RequestContext;

public interface ReplayAccessVerifier {
    boolean supports(Class<?> controller);
    void verify(RequestContext context, Response response, User actor);
}
