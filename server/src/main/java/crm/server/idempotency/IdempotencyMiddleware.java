package crm.server.idempotency;

import annotations.PublicRoute;
import core.interfaces.Middleware;
import core.interfaces.MiddlewareChain;
import crm.common.protocol.Response;
import enums.RequestMethod;
import org.springframework.stereotype.Component;
import protocol.RequestContext;
import java.util.EnumSet;
import java.util.Set;

@Component
public class IdempotencyMiddleware implements Middleware {
    private static final Set<RequestMethod> MUTATING = EnumSet.of(RequestMethod.POST, RequestMethod.PUT, RequestMethod.PATCH, RequestMethod.DELETE);
    private final IdempotencyService service;

    public IdempotencyMiddleware(IdempotencyService service) { this.service = service; }

    @Override
    public Response handle(RequestContext context, MiddlewareChain chain) {
        if (!MUTATING.contains(context.getType()) || context.getMatchResult().handlerMethod().sourceMethod().isAnnotationPresent(PublicRoute.class))
            return chain.proceed(context);

        return service.execute(context, chain);
    }
}
