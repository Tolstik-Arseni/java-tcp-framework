package core.model;

import core.interfaces.PreparedArgumentResolver;

import java.lang.reflect.Method;
import java.util.List;

public record HandlerMethod(
        Object bean,
        Method invocableMethod,
        Method sourceMethod,
        List<PreparedArgumentResolver> resolvers
) {
    public HandlerMethod {
        resolvers = List.copyOf(resolvers);
    }
}
