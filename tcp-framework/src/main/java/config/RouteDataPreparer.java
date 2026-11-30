package config;

import annotations.Endpoint;
import annotations.PathVariable;
import annotations.ProcessedBy;
import annotations.RoutePrefix;
import core.model.HandlerMethod;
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

        Map<String, PathVariableProcessor> parametersData = collectAnnotatedParameters(method);

        return new RouteKey(
                data.method(),
                preparedPath,
                parametersData
        );
    }

    private static Map<String, PathVariableProcessor> collectAnnotatedParameters(Method method) throws RouteDataProcessException {
        Map<String, PathVariableProcessor> collected = new HashMap<>();

        for (Parameter parameter : method.getParameters()) {
            if (!parameter.isAnnotationPresent(PathVariable.class)) continue;

            PathVariable variable = parameter.getAnnotation(PathVariable.class);

            String name = variable.value().isBlank() ? parameter.getName() : variable.value();

            if (collected.containsKey(name))
                throw new RouteDataProcessException("Наличие двух одноименных параметров пути недопустимо");

            validProcessingType(
                    variable.type(),
                    parameter.getAnnotation(ProcessedBy.class)
            );

            Class<? extends PathVariableProcessor> processorClass = resolveProcessorClass(parameter);

            if (processorClass != null)
                PathVariableProcessorRegistry.register(
                        parameter.getType(),
                        processorClass
                );
            else
                validTargetType(parameter.getType());

            collected.put(
                    name,
                    resolveProcessorObject(parameter.getType())
            );
        }

        return collected;
    }


    private static String resolvePrefix(Object bean) {
        Class<?> clazz = bean.getClass();

        if (!clazz.isAnnotationPresent(RoutePrefix.class)) return "";

        return clazz.getAnnotation(RoutePrefix.class).pathPattern();
    }

    private static void validProcessingType(
            ProcessingType type,
            ProcessedBy processed
    ) {
        String validateResult = type.isValid(processed);

        if (!validateResult.isBlank())
            throw new RouteDataProcessException(validateResult);
    }

    private static PathVariableProcessor resolveProcessorObject(Class<?> targetClass) {

        return PathVariableProcessorRegistry.getProcessor(targetClass);
    }

    private static void validTargetType(Class<?> targetType) {
        if (!StandardPathVariableProcessor.isStandard(targetType) &&
                !PathVariableProcessorRegistry.hasProcessor(targetType)
        )
            throw new RouteDataProcessException("На данные тип параметра [" + targetType + "] не найден обработчик");
    }

    private static Class<? extends PathVariableProcessor> resolveProcessorClass(Parameter parameter) {
        ProcessedBy annotation = parameter.getAnnotation(ProcessedBy.class);

        return annotation != null ? annotation.value() : null;
    }
}
