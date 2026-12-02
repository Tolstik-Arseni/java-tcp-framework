package config;

import core.processors.PathVariableProcessor;
import core.processors.StandardPathVariableProcessor;
import exceptions.PathVariableProcessingException;

import java.util.HashMap;
import java.util.Map;
import java.util.Objects;

public class PathVariableProcessorRegistry {
    private final Map<Class<?>, PathVariableProcessor> defaultProcessors = new HashMap<>();
    private final Map<Class<? extends PathVariableProcessor>, PathVariableProcessor> customProcessors = new HashMap<>();

    public void register(Class<?> targetType, PathVariableProcessor processor) {
        Objects.requireNonNull(targetType);
        Objects.requireNonNull(processor);

        if (StandardPathVariableProcessor.isStandard(targetType))
            throw new PathVariableProcessingException("Стандартный обработчик типа нельзя заменить: " + targetType);

        defaultProcessors.put(targetType, processor);
    }

    public PathVariableProcessor getProcessor(Class<?> type) {
        PathVariableProcessor standard = StandardPathVariableProcessor.getIfStandard(type);
        return standard != null ? standard : defaultProcessors.get(type);
    }

    public PathVariableProcessor getCustomProcessor(Class<? extends PathVariableProcessor> type) {
        return customProcessors.computeIfAbsent(type, this::createProcessor);
    }

    private PathVariableProcessor createProcessor(Class<? extends PathVariableProcessor> type) {
        try {
            return type.getDeclaredConstructor().newInstance();
        } catch (ReflectiveOperationException e) {
            throw new PathVariableProcessingException("Проверьте доступность конструктора обработчика без параметров", e);
        }
    }
}
