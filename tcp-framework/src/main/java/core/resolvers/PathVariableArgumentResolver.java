package core.resolvers;

import annotations.PathVariable;
import core.interfaces.ArgumentResolver;
import core.interfaces.PreparedArgumentResolver;

import java.lang.reflect.Parameter;

public class PathVariableArgumentResolver implements ArgumentResolver {
    @Override
    public boolean supports(Parameter parameter) {
        return parameter.isAnnotationPresent(PathVariable.class);
    }

    @Override
    public PreparedArgumentResolver prepare(Parameter parameter) {
        String name = parameter.getAnnotation(PathVariable.class).value();
        return context -> context.getMatchResult().getParams().get(name);
    }
}
