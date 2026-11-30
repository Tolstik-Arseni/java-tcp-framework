package core.interfaces;

import crm.common.protocol.Response;
import protocol.RequestContext;

public interface Middleware {
    Response handle(RequestContext context, MiddlewareChain chain);
}
