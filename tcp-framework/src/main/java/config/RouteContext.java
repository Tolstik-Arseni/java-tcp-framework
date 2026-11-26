package config;

import core.model.RouteKey;
import core.model.HandlerMethod;

import java.lang.reflect.Method;

import java.util.HashMap;
import java.util.Map;

public class RouteContext {
    private static final Map<RouteKey, HandlerMethod> routes = new HashMap<>();

    public static void addToContext(
            Object bean,
            Method method
    ) {
        Map.Entry<RouteKey, HandlerMethod> prepared = RouteDataPreparer.prepare(bean, method);

        if (prepared == null) return;

        routes.put(
                prepared.getKey(),
                prepared.getValue()
        );
    }

    public static Map<RouteKey, HandlerMethod> allRoutes() { return new HashMap<>(routes); }
}
