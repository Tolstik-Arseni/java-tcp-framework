package config;

import annotations.Endpoint;
import annotations.PathVariable;
import annotations.ProcessedBy;
import annotations.RoutePrefix;
import core.model.HandlerMethod;
import core.model.PathVariableProcessorDescriptor;
import core.model.RouteKey;
import core.processors.PathVariableProcessor;
import core.processors.StandardPathVariableProcessor;
import enums.ProcessingType;
import exceptions.RouteDataProcessException;
import utils.PreparePath;

import java.lang.reflect.Method;
import java.lang.reflect.Parameter;
import java.util.HashMap;
import java.util.Map;

public class RouteDataPreparer {
    public static Map.Entry<RouteKey, HandlerMethod> prepare(
            Object bean,
            Method method
    ) throws RouteDataProcessException {
        String prefix = resolvePrefix(bean);
        RouteKey key;

        try {
            key = createRouteKey(prefix, method);
        } catch (RouteDataProcessException e) {
            throw new RouteDataProcessException("Ошибка по пути : " + bean + " -> " + method , e);
        }


        if (key == null) return null;

        return Map.entry(
                key,
                createHandlerMethod(
                        bean,
                        method
                )
        );
    }


    private static String resolvePrefix(Object bean) {
        Class<?> clazz = bean.getClass();

        if (!clazz.isAnnotationPresent(RoutePrefix.class)) return "";

        return clazz.getAnnotation(RoutePrefix.class).pathPattern();
    }

    private static HandlerMethod createHandlerMethod(
            Object bean,
            Method method
    ) {
        return new HandlerMethod(
                bean,
                method
        );
    }

    private static RouteKey createRouteKey(
            String prefix,
            Method method
    ) throws RouteDataProcessException {
        if (!method.isAnnotationPresent(Endpoint.class)) return null;

        Endpoint data = method.getAnnotation(Endpoint.class);

        String preparedPath = PreparePath.concatWithPrefix(
                prefix,
                data.pathPattern()
        );

        Map<String, PathVariableProcessorDescriptor> parametersData = collectAnnotatedParameters(method);

        return new RouteKey(
                data.method(),
                preparedPath,
                parametersData
        );
    }

    private static Map<String, PathVariableProcessorDescriptor> collectAnnotatedParameters(Method method) throws RouteDataProcessException {
        Map<String, PathVariableProcessorDescriptor> collected = new HashMap<>();

        for (Parameter parameter : method.getParameters()) {
            if (!parameter.isAnnotationPresent(PathVariable.class)) continue;

            PathVariableProcessorDescriptor pathVariableProcessorDescriptor = new PathVariableProcessorDescriptor();

            PathVariable variable = parameter.getAnnotation(PathVariable.class);

            if (variable.type() == ProcessingType.PARSER)
                if (!parameter.isAnnotationPresent(ProcessedBy.class))
                    throw new RouteDataProcessException("Для типа ProcessingType.PARSER необходимо указать класс-парсер");

            Class<? extends PathVariableProcessor> processorClass = resolveProcessingClass(parameter);

            if (processorClass != null)
                PathVariableProcessorRegistry.register(processorClass);

            pathVariableProcessorDescriptor.setProcessing(processorClass);

            validTargetType(parameter.getType());

            if (collected.containsKey(variable.value()))
                throw new RouteDataProcessException("Наличие двух одноименных параметров пути недопустимо");

            collected.put(
                    variable.value(),
                    pathVariableProcessorDescriptor
            );
        }

        return collected;
    }

    private static boolean validTargetType(Class<?> targetType) {
        if (StandardPathVariableProcessor.isStandard(targetType) ||
                PathVariableProcessorRegistry.hasProcessor(targetType)
        )
            throw new RouteDataProcessException("На данные тип параметра [" + targetType + "] не найден обработчик");

        return true;
    }

    private static Class<? extends PathVariableProcessor> resolveProcessingClass(Parameter parameter) {
        ProcessedBy annotation = parameter.getAnnotation(ProcessedBy.class);

        return annotation != null ? annotation.value() : null;
    }
}
