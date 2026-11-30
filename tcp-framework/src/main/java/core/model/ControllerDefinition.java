package core.model;

import java.lang.reflect.Method;
import java.util.function.Function;

public record ControllerDefinition(
        Class<?> targetClass,
        Object instance,
        Function<Method, Method> invocableMethod
) {
    public ControllerDefinition(Class<?> targetClass, Object instance) {
        this(targetClass, instance, method -> method);
    }
}
