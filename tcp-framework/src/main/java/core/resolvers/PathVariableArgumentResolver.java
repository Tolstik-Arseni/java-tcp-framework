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

        Class<?> targetType = parameter.getType();
        Class<?> boxedType = box(targetType);

        return context -> {
            Object value = context.getMatchResult().getParams().get(name);

            if (value == null || !boxedType.isInstance(value))
                throw new exceptions.RequestProcessException(
                        "Ошибка обработки параметра пути", null, 500,
                        "Результат обработчика несовместим с типом параметра"
                );

            return value;
        };
    }

    private Class<?> box(Class<?> type) {
        if (type == int.class) return Integer.class;
        if (type == long.class) return Long.class;
        if (type == double.class) return Double.class;
        if (type == float.class) return Float.class;
        if (type == boolean.class) return Boolean.class;
        if (type == byte.class) return Byte.class;
        if (type == short.class) return Short.class;
        if (type == char.class) return Character.class;
        return type;
    }
}
