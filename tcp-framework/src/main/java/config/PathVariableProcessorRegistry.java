package config;

import core.processors.PathVariableProcessor;
import exceptions.PathVariableProcessingException;

import java.lang.reflect.Modifier;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;

public class PathVariableProcessorRegistry {
    private static final Map<Class<?>, PathVariableProcessor> processors = new HashMap<>();

    public static void register(
            Class<?> targetType,
            Class<? extends PathVariableProcessor> classProcessor
    ) throws PathVariableProcessingException {
        validData(
                targetType,
                classProcessor
        );

        if (processors.containsKey(targetType)) return;

        PathVariableProcessor processorObj;

        try {
            processorObj = classProcessor.getDeclaredConstructor().newInstance();
        } catch (Exception e) {
            throw new PathVariableProcessingException("Проверьте наличие в классе обработчике параметров пути : 1. конструктора без параметров 2. доступность конструктора", e);
        }

        processors.put(
                targetType,
                processorObj
        );
    }

    public static PathVariableProcessor getProcessor(Class<?> clazz) {
        Objects.requireNonNull(clazz);

        return processors.get(clazz);
    }

    public static boolean hasProcessor(Class<?> clazz) {
        return processors.containsKey(clazz);
    }


    private static void validData(
            Class<?> targetType,
            Class<? extends PathVariableProcessor> classProcessor
    ) {
        Objects.requireNonNull(targetType);
        validProcessorClass(classProcessor);
    }

    private static void validProcessorClass(Class<? extends PathVariableProcessor> clazz) {
        Objects.requireNonNull(clazz);

        if (isAbstractClass(clazz))
            throw new PathVariableProcessingException("Класс обработчик не может быть объявлен как абстрактный или как интерфейс");
    }

    public static boolean isAbstractClass(Class<?> clazz) {
        return Modifier.isAbstract(clazz.getModifiers()) && !clazz.isInterface();
    }
}
