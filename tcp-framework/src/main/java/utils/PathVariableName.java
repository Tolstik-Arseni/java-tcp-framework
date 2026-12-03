package utils;

import annotations.PathVariable;
import exceptions.RouteDataProcessException;

import java.lang.reflect.Parameter;

public class PathVariableName {
    private PathVariableName() { }

    public static String resolve(Parameter parameter) {
        String name = parameter.getAnnotation(PathVariable.class).value();

        if (!name.isEmpty()) return name;

        if (!parameter.isNamePresent())
            throw new RouteDataProcessException("Имя параметра пути недоступно; укажите его явно или включите -parameters: " + parameter);

        return parameter.getName();
    }
}
