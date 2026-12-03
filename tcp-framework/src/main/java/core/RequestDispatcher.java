package core;

import core.interfaces.PreparedArgumentResolver;
import core.model.HandlerMethod;
import crm.common.protocol.Response;
import protocol.RequestContext;

import java.lang.reflect.InvocationTargetException;

public class RequestDispatcher {
    public Response dispatch(RequestContext context) throws Exception {
        HandlerMethod handler = context.getMatchResult().handlerMethod();

        Object[] arguments = new Object[handler.resolvers().size()];

        for (int i = 0; i < arguments.length; i++) {
            PreparedArgumentResolver resolver = handler.resolvers().get(i);
            arguments[i] = resolver.resolve(context);
        }

        try {
            Object result = handler.invocableMethod().invoke(handler.bean(), arguments);

            if (result instanceof Response response) return response;

            return result == null ? new Response(204, "No Content", null) : new Response(200, "OK", result);
        } catch (InvocationTargetException e) {
            Throwable cause = e.getCause();
            if (cause instanceof Exception exception) throw exception;
            if (cause instanceof Error error) throw error;
            throw new IllegalStateException("Ошибка вызова обработчика", cause);
        }
    }
}
