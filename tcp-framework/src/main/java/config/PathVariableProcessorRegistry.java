package config;

import core.processors.PathVariableProcessor;
import exceptions.PathVariableProcessingException;

import java.lang.reflect.Modifier;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;

public class PathVariableProcessorRegistry {
    private static final Map<Class<? extends PathVariableProcessor>, PathVariableProcessor> processors = new HashMap<>();

    public static void register(Class<? extends PathVariableProcessor> clazz) throws PathVariableProcessingException {
        validProcessorClass(clazz);

        if (processors.containsKey(clazz)) return;

        PathVariableProcessor processorObj;

        try {
            processorObj = clazz.getDeclaredConstructor().newInstance();
        } catch (Exception e) {
            throw new PathVariableProcessingException("Проверьте наличие в классе обработчике параметров пути : 1. конструктора без параметров 2. доступность конструктора", e);
        }

        processors.put(
                clazz,
                processorObj
        );
    }


    public static PathVariableProcessor getProcessor(Class<? extends PathVariableProcessor> clazz) {
        Objects.requireNonNull(clazz);

        return processors.get(clazz);
    }

    public static boolean hasProcessor(Class<?> clazz) {
        return processors.containsKey(clazz);
    }

    public static boolean isAbstractClass(Class<?> clazz) {
        return Modifier.isAbstract(clazz.getModifiers()) && !clazz.isInterface();
    }

    private static void validProcessorClass(Class<? extends PathVariableProcessor> clazz) {
        Objects.requireNonNull(clazz);

        if (isAbstractClass(clazz))
            throw new PathVariableProcessingException("Класс обработчик не может быть объявлен как абстрактный или как интерфейс");
    }
}
