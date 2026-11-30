package core.interfaces;

import crm.common.protocol.Response;
import protocol.RequestContext;

@FunctionalInterface
public interface MiddlewareChain {
    Response proceed(RequestContext context);
}
