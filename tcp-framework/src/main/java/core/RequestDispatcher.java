package core;

import core.interfaces.PreparedArgumentResolver;
import core.model.HandlerMethod;
import crm.common.protocol.Response;
import protocol.RequestContext;

import java.lang.reflect.InvocationTargetException;

public class RequestDispatcher {
    public Response dispatch(RequestContext context) throws Throwable {
        HandlerMethod handler = context.getMatchResult().getHandlerMethod();
        Object[] arguments = new Object[handler.resolvers().size()];
        for (int i = 0; i < arguments.length; i++) {
            PreparedArgumentResolver resolver = handler.resolvers().get(i);
            arguments[i] = resolver.resolve(context);
        }
        try {
            Object result = handler.method().invoke(handler.bean(), arguments);
            if (result instanceof Response response) return response;
            return result == null ? new Response(204, "No Content", null) : new Response(200, "OK", result);
        } catch (InvocationTargetException e) {
            throw e.getCause();
        }
    }
}
