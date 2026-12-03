package core.resolvers;

import annotations.RequestParam;
import annotations.ValueConstants;
import config.PathVariableProcessorRegistry;
import core.interfaces.ArgumentResolver;
import core.interfaces.PreparedArgumentResolver;
import core.processors.ValueParser;
import exceptions.RouteDataProcessException;
import exceptions.RequestProcessException;
import utils.ParserTypes;

import java.lang.reflect.Parameter;
import java.lang.reflect.ParameterizedType;
import java.lang.reflect.Type;
import java.util.ArrayList;
import java.util.List;

public class RequestParamArgumentResolver implements ArgumentResolver {
    private final PathVariableProcessorRegistry processors;

    public RequestParamArgumentResolver(PathVariableProcessorRegistry processors) {
        this.processors = processors;
    }

    @Override
    public boolean supports(Parameter parameter) {
        return parameter.isAnnotationPresent(RequestParam.class);
    }

    @Override
    public PreparedArgumentResolver prepare(Parameter parameter) {
        RequestParam annotation = parameter.getAnnotation(RequestParam.class);
        String name = annotation.name();
        if (name.isBlank()) throw new RouteDataProcessException("Не задано имя параметра запроса: " + parameter);

        boolean list = parameter.getType() == List.class;
        Class<?> targetType = list ? elementType(parameter) : parameter.getType();
        ValueParser<?> parser = processors.select(parameter, targetType);
        boolean hasDefault = !ValueConstants.DEFAULT_NONE.equals(annotation.defaultValue());
        boolean required = annotation.required() && !hasDefault;

        if (!required && !hasDefault && parameter.getType().isPrimitive())
            throw new RouteDataProcessException("Необязательный примитивный параметр требует defaultValue: " + parameter);

        return context -> {
            List<String> values = context.getQueryParams().get(name);
            if (values == null) {
                if (hasDefault) values = List.of(annotation.defaultValue());
                else if (required) throw new RequestProcessException("Bad Request", null, 400, "Не задан параметр запроса: " + name);
                else return null;
            }

            if (!list)
                return ParserTypes.parse(parser, values.get(0), targetType, parameter);

            List<Object> converted = new ArrayList<>();
            for (String value : values)
                converted.add(ParserTypes.parse(parser, value, targetType, parameter));
            return List.copyOf(converted);
        };
    }

    private Class<?> elementType(Parameter parameter) {
        Type declared = parameter.getParameterizedType();
        if (!(declared instanceof ParameterizedType listType)
                || listType.getActualTypeArguments().length != 1
                || !(listType.getActualTypeArguments()[0] instanceof Class<?> type))
            throw new RouteDataProcessException("Для List требуется конкретный тип элемента: " + parameter);

        return type;
    }
}
