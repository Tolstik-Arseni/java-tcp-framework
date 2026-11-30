package core.old;

import core.model.RouteKey;
import enums.RequestMethod;
import annotations.Body;
import annotations.Route;
import exceptions.RequestProcessException;
import network.RequestContext;
import network.Response;

import java.lang.reflect.Method;
import java.lang.reflect.Parameter;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;


public class Router {
    private final Map<RouteKey, HandlerMethod> routes = new HashMap<>();
    private final ArgumentResolver argumentResolver = new ArgumentResolver();
    private final ControllerInvoker controllerInvoker = new ControllerInvoker();
    private final ReturnValueHandler returnValueHandler = new ReturnValueHandler();
    private final ResponseWriter responseWriter = new ResponseWriter();
    private final ExceptionResponseFactory exceptionResponseFactory = new ExceptionResponseFactory();

    public void registerController(Object controller) {
        Class<?> cls = controller.getClass();

        for (Method method : cls.getDeclaredMethods()) {
            Route route = method.getAnnotation(Route.class);

            if (route == null) continue;

            int countOfBodyAnn = 0;
            for (Parameter param : method.getParameters())
                if (param.isAnnotationPresent(Body.class)) countOfBodyAnn++;

            if (countOfBodyAnn > 1)
                throw new IllegalArgumentException("В параметрах '" + controller.getClass().getName() + "." + method.getName() + "' объявлено более одного @Body");

            RouteKey key = new RouteKey(
                    RequestMethod.getTypeByString(route.method().toUpperCase(Locale.ROOT)),
                    route.pathPattern()
            );

            HandlerMethod value = new HandlerMethod(
                    controller,
                    method
            );

            if (routes.containsKey(key))
                throw new IllegalStateException("Дубликат пути : " + key);

            routes.put(key, value);
        }
    }

    public String handle(RequestContext req) {
        HandlerMethod handler = findHandle(req);

        if (handler == null)
            return responseWriter.write(Response.notFoundResponse("Путь - " + req.getPath() + " не найден"));

        return responseWriter.write(invoke(handler, req));
    }

    private Response invoke(HandlerMethod handler, RequestContext req) {
        Object[] args = argumentResolver.resolveArguments(handler.method(), req);

        try {
            return returnValueHandler.handle(controllerInvoker.invoke(handler, args));
        } catch (RequestProcessException ex) {
            return exceptionResponseFactory.fromException(ex);
        }
    }

    private HandlerMethod findHandle(RequestContext req) {
        RouteKey find = null;

        for (RouteKey routeKey : routes.keySet())
            if (req.getType().getMessage().equals(routeKey.method())
                    && req.comparePathTemplate(routeKey.path())) {
                find = routeKey;

                req.parsePathVariables(find.path());
                break;
            }

        return routes.getOrDefault(find, null);
    }
}
