package config;

import annotations.ProcessedBy;
import core.processors.PathSegmentMatcher;
import core.processors.StandardPathVariableProcessor;
import core.processors.ValueParser;
import exceptions.PathVariableProcessingException;
import exceptions.RouteDataProcessException;
import utils.ParserTypes;

import java.lang.reflect.Parameter;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;

public class PathVariableProcessorRegistry {
    private final Map<Class<?>, ValueParser<?>> defaultProcessors = new HashMap<>();
    private final Map<Class<? extends ValueParser<?>>, ValueParser<?>> customProcessors = new HashMap<>();

    public void register(Class<?> targetType, ValueParser<?> processor) {
        Objects.requireNonNull(targetType);
        Objects.requireNonNull(processor);

        if (StandardPathVariableProcessor.isStandard(targetType))
            throw new PathVariableProcessingException("Стандартный обработчик типа нельзя заменить: " + targetType);

        defaultProcessors.put(targetType, processor);
    }

    public ValueParser<?> getProcessor(Class<?> type) {
        ValueParser<?> standard = StandardPathVariableProcessor.getIfStandard(type);
        return standard != null ? standard : defaultProcessors.get(type);
    }

    public ValueParser<?> select(Parameter parameter, Class<?> targetType) {
        ProcessedBy annotation = parameter.getAnnotation(ProcessedBy.class);
        ValueParser<?> parser = annotation == null
                ? getProcessor(targetType)
                : customProcessors.computeIfAbsent(annotation.value(), this::createProcessor);

        if (parser == null)
            throw new RouteDataProcessException("Не найден обработчик типа: " + targetType.getTypeName());

        ParserTypes.validate(parser, targetType, parameter);
        return parser;
    }

    public PathSegmentMatcher selectMatcher(Parameter parameter) {
        ValueParser<?> parser = select(parameter, parameter.getType());

        if (!(parser instanceof PathSegmentMatcher matcher))
            throw new RouteDataProcessException("Обработчик параметра пути должен поддерживать сопоставление: " + parameter);

        return matcher;
    }

    private ValueParser<?> createProcessor(Class<? extends ValueParser<?>> type) {
        try {
            return type.getDeclaredConstructor().newInstance();
        } catch (ReflectiveOperationException e) {
            throw new PathVariableProcessingException("Проверьте доступность конструктора обработчика без параметров", e);
        }
    }
}
