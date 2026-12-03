package utils;

import core.processors.ValueParser;
import exceptions.RouteDataProcessException;
import exceptions.RequestProcessException;

import java.lang.reflect.Parameter;
import java.lang.reflect.ParameterizedType;
import java.lang.reflect.Modifier;
import java.lang.reflect.Type;
import java.lang.reflect.TypeVariable;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

public class ParserTypes {
    private static final java.util.logging.Logger LOGGER = java.util.logging.Logger.getLogger(ParserTypes.class.getName());

    private ParserTypes() { }

    public static void validate(ValueParser<?> parser, Class<?> targetType, Parameter parameter) {
        DeclaredType result = declaredResult(parser.getClass(), new HashMap<>());
        if (result == null || result.type() == Object.class) {
            try {
                Class<?> returnType = parser.getClass().getMethod("parse", String.class).getReturnType();
                if (returnType != Object.class) result = new DeclaredType(returnType, Map.of());
            } catch (NoSuchMethodException ignored) {
            }
        }
        Type expected = targetType == parameter.getType() ? parameter.getParameterizedType() : targetType;

        if (result != null && !compatible(expected, result.type(), result.variables(), false))
            throw new RouteDataProcessException(
                    "Тип результата обработчика [" + parser.getClass().getName() + "] несовместим с параметром ["
                            + parameter + "]: ожидался " + expected.getTypeName()
                            + ", объявлен " + result.type().getTypeName()
            );
    }

    public static Object parse(ValueParser<?> parser, String value, Class<?> targetType, Parameter parameter) {
        Object result;
        try {
            result = parser.parse(value);
        } catch (RuntimeException e) {
            throw new RequestProcessException("Bad Request", e, 400, "Не удалось преобразовать параметр: " + parameter.getName());
        }

        if (result == null || !box(targetType).isInstance(result)) {
            String actualType = result == null ? "null" : result.getClass().getTypeName();
            String description = "Обработчик [" + parser.getClass().getName() + "] вернул [" + actualType
                    + "] для [" + parameter + "], ожидался [" + targetType.getTypeName() + "]";
            LOGGER.warning(description);
            throw new RequestProcessException("Ошибка обработчика параметра", null, 500, description);
        }
        return result;
    }

    public static Class<?> box(Class<?> type) {
        if (!type.isPrimitive()) return type;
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

    private static boolean compatible(Type expected, Type actual, Map<TypeVariable<?>, Type> variables, boolean invariant) {
        actual = resolve(actual, variables);
        if (actual == null || actual instanceof TypeVariable<?>) return true;
        if (actual == Object.class && !invariant) return true;

        Class<?> expectedClass = rawClass(expected);
        Class<?> actualClass = rawClass(actual);
        if (expectedClass == null || actualClass == null) return true;
        expectedClass = box(expectedClass);
        actualClass = box(actualClass);
        if (invariant) {
            if (!expectedClass.equals(actualClass)) return false;
        } else if (!mayBeAssignable(expectedClass, actualClass)) return false;

        if (expected instanceof ParameterizedType expectedGeneric && actual instanceof ParameterizedType actualGeneric
                && Objects.equals(expectedGeneric.getRawType(), actualGeneric.getRawType())) {
            Type[] expectedArguments = expectedGeneric.getActualTypeArguments();
            Type[] actualArguments = actualGeneric.getActualTypeArguments();
            for (int i = 0; i < expectedArguments.length; i++)
                if (!compatible(expectedArguments[i], actualArguments[i], variables, true)) return false;
        }
        return true;
    }

    private static boolean mayBeAssignable(Class<?> expected, Class<?> actual) {
        if (expected.isAssignableFrom(actual) || actual.isAssignableFrom(expected)) return true;
        if (expected.isInterface() && actual.isInterface()) return true;
        if (expected.isInterface()) return !Modifier.isFinal(actual.getModifiers());
        if (actual.isInterface()) return !Modifier.isFinal(expected.getModifiers());
        return false;
    }

    private static Class<?> rawClass(Type type) {
        if (type instanceof Class<?> clazz) return clazz;
        if (type instanceof ParameterizedType parameterized && parameterized.getRawType() instanceof Class<?> clazz)
            return clazz;
        return null;
    }

    private static DeclaredType declaredResult(Type type, Map<TypeVariable<?>, Type> inherited) {
        if (type == null) return null;
        Class<?> raw;
        Map<TypeVariable<?>, Type> variables = new HashMap<>(inherited);

        if (type instanceof ParameterizedType parameterized && parameterized.getRawType() instanceof Class<?> clazz) {
            raw = clazz;
            TypeVariable<?>[] names = raw.getTypeParameters();
            Type[] arguments = parameterized.getActualTypeArguments();
            for (int i = 0; i < names.length; i++)
                variables.put(names[i], resolve(arguments[i], inherited));
        } else if (type instanceof Class<?> clazz) {
            raw = clazz;
        } else return null;

        if (raw == ValueParser.class) {
            Type result = resolve(variables.get(raw.getTypeParameters()[0]), variables);
            return result == null || result instanceof TypeVariable<?> ? null : new DeclaredType(result, Map.copyOf(variables));
        }

        for (Type parent : raw.getGenericInterfaces()) {
            DeclaredType result = declaredResult(parent, variables);
            if (result != null) return result;
        }
        return declaredResult(raw.getGenericSuperclass(), variables);
    }

    private static Type resolve(Type type, Map<TypeVariable<?>, Type> variables) {
        Set<TypeVariable<?>> visited = new HashSet<>();
        while (type instanceof TypeVariable<?> variable && variables.containsKey(variable) && visited.add(variable))
            type = variables.get(variable);
        return type;
    }

    private record DeclaredType(Type type, Map<TypeVariable<?>, Type> variables) { }
}
