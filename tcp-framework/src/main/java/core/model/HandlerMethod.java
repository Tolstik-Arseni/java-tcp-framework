package core.model;

import core.interfaces.PreparedArgumentResolver;

import java.lang.reflect.Method;
import java.util.List;

public record HandlerMethod(
        Object bean,
        Method method,
        Method sourceMethod,
        List<PreparedArgumentResolver> resolvers
) {
    public HandlerMethod(Object bean, Method method, List<PreparedArgumentResolver> resolvers) {
        this(bean, method, method, resolvers);
    }

    public HandlerMethod {
        resolvers = List.copyOf(resolvers);
    }
}
