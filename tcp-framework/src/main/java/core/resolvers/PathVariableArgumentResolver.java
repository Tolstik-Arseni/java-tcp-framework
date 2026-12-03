package core.resolvers;

import annotations.PathVariable;
import config.PathVariableProcessorRegistry;
import core.interfaces.ArgumentResolver;
import core.interfaces.PreparedArgumentResolver;
import core.processors.PathSegmentMatcher;
import core.processors.ValueParser;
import exceptions.RouteDataProcessException;
import utils.ParserTypes;
import utils.PathVariableName;

import java.lang.reflect.Parameter;

public class PathVariableArgumentResolver implements ArgumentResolver {
    private final PathVariableProcessorRegistry processors;

    public PathVariableArgumentResolver(PathVariableProcessorRegistry processors) {
        this.processors = processors;
    }

    @Override
    public boolean supports(Parameter parameter) {
        return parameter.isAnnotationPresent(PathVariable.class);
    }

    @Override
    public PreparedArgumentResolver prepare(Parameter parameter) {
        String name = PathVariableName.resolve(parameter);

        Class<?> targetType = parameter.getType();
        ValueParser<?> parser = processors.select(parameter, targetType);

        if (!(parser instanceof PathSegmentMatcher))
            throw new RouteDataProcessException("Обработчик параметра пути должен поддерживать сопоставление: " + parameter);

        return context -> ParserTypes.parse(
                parser,
                context.getMatchResult().params().get(name),
                targetType,
                parameter
        );
    }
}
