package config;

import core.interfaces.ArgumentResolver;
import core.interfaces.PreparedArgumentResolver;
import exceptions.RouteDataProcessException;

import java.lang.reflect.Parameter;
import java.util.ArrayList;
import java.util.List;

public class ArgumentResolverRegistry {
    private final List<ArgumentResolver> resolvers = new ArrayList<>();

    public void register(ArgumentResolver resolver) {
        resolvers.add(resolver);
    }

    public PreparedArgumentResolver prepare(Parameter parameter) {
        List<ArgumentResolver> candidates = resolvers.stream()
                .filter(resolver -> resolver.supports(parameter))
                .toList();

        if (candidates.size() != 1)
            throw new RouteDataProcessException("Не удалось однозначно определить обработчик аргумента: " + parameter);

        return candidates.getFirst().prepare(parameter);
    }
}
