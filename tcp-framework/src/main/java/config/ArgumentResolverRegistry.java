package config;

import core.interfaces.ArgumentResolver;
import core.interfaces.ArgumentValidator;
import core.interfaces.PreparedArgumentResolver;
import exceptions.RouteDataProcessException;

import java.lang.reflect.Parameter;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

public class ArgumentResolverRegistry {
    private final List<ArgumentResolver> resolvers = new ArrayList<>();
    private final List<ArgumentValidator> validators = new ArrayList<>();

    public void register(ArgumentResolver resolver) {
        resolvers.add(resolver);
    }

    public void registerValidator(ArgumentValidator validator) {
        validators.add(validator);
    }

    public PreparedArgumentResolver prepare(Parameter parameter) {
        List<ArgumentResolver> candidates = resolvers.stream()
                .filter(resolver -> resolver.supports(parameter))
                .toList();

        if (candidates.size() != 1)
            throw new RouteDataProcessException("Не удалось однозначно определить обработчик аргумента: " + parameter);

        PreparedArgumentResolver resolver = candidates.getFirst().prepare(parameter);
        List<Consumer<Object>> checks = validators.stream()
                .filter(validator -> validator.supports(parameter))
                .map(validator -> validator.prepare(parameter))
                .toList();

        if (checks.isEmpty()) return resolver;

        return context -> {
            Object value = resolver.resolve(context);
            for (Consumer<Object> check : checks) check.accept(value);
            return value;
        };
    }
}
