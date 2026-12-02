package config;

import annotations.Endpoint;
import annotations.PathVariable;
import annotations.ProcessedBy;
import annotations.RoutePrefix;
import core.model.HandlerMethod;
import core.model.PathVariableBinding;
import core.model.RouteDefinition;
import core.model.RouteKey;
import core.processors.PathVariableProcessor;
import exceptions.RouteDataProcessException;
import utils.PreparePath;

import java.lang.reflect.Method;
import java.lang.reflect.Parameter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;
import java.util.List;
import java.util.HashSet;
import java.util.Set;

public class RouteDataPreparer {
    private final PathVariableProcessorRegistry processors;
    private final ArgumentResolverRegistry resolvers;

    public RouteDataPreparer(PathVariableProcessorRegistry processors, ArgumentResolverRegistry resolvers) {
        this.processors = processors;
        this.resolvers = resolvers;
    }

    public RouteDefinition prepare(Object bean, Method method) {
        return prepare(bean, method, method);
    }

    public RouteDefinition prepare(Object bean, Method method, Method invocableMethod) {
        return prepare(bean.getClass(), bean, method, invocableMethod);
    }

    public RouteDefinition prepare(
            Class<?> targetClass,
            Object bean,
            Method method,
            Method invocableMethod
    ) {
        Endpoint endpoint = method.getAnnotation(Endpoint.class);
        if (endpoint == null) return null;

        RoutePrefix prefix = targetClass.getAnnotation(RoutePrefix.class);

        String path = PreparePath.concatWithPrefix(prefix == null ? "" : prefix.pathPattern(), endpoint.pathPattern());

        Map<String, PathVariableProcessor> parameters = new HashMap<>();
        Set<String> names = new HashSet<>();

        for (String segment : core.routeTree.RouteRegistry.segments(path)) {
            if (segment.contains("{") || segment.contains("}")) {
                if (!segment.matches("\\{[^{}\\s/]+\\}"))
                    throw new RouteDataProcessException("Некорректный параметр пути: " + segment);

                String name = segment.substring(1, segment.length() - 1);

                if (!names.add(name))
                    throw new RouteDataProcessException("Повторное имя параметра в шаблоне пути: " + name);
            }
        }

        for (Parameter parameter : method.getParameters()) {
            PathVariable variable = parameter.getAnnotation(PathVariable.class);
            ProcessedBy processed = parameter.getAnnotation(ProcessedBy.class);

            if (variable == null) {
                if (processed != null) throw new RouteDataProcessException("ProcessedBy требует PathVariable");
                continue;
            }

            String name = variable.value();

            if (name.isBlank() || !names.contains(name))
                throw new RouteDataProcessException("Параметр пути не найден в шаблоне: " + name);

            PathVariableProcessor processor = processed == null
                    ? processors.getProcessor(parameter.getType())
                    : processors.getCustomProcessor(processed.value());

            if (processor == null) throw new RouteDataProcessException("Не найден обработчик типа: " + parameter.getType());

            if (parameters.putIfAbsent(name, processor) != null)
                throw new RouteDataProcessException("Повторное имя параметра пути: " + name);
        }

        RouteKey key = new RouteKey(endpoint.method(), path, new HashMap<>(parameters));

        List<PathVariableBinding> bindings = new ArrayList<>();
        String[] segments = core.routeTree.RouteRegistry.segments(path);

        for (int i = 0; i < segments.length; i++) {
            String segment = segments[i];

            if (!core.model.ParamKey.isPathVariable(segment)) continue;

            String name = segment.substring(1, segment.length() - 1);

            PathVariableProcessor processor = parameters.getOrDefault(name, core.processors.StandardPathVariableProcessor.STRING);

            bindings.add(new PathVariableBinding(i, name, processor));
        }

        HandlerMethod handler = new HandlerMethod(
                bean,
                invocableMethod,
                method,
                java.util.Arrays.stream(method.getParameters())
                        .map(resolvers::prepare)
                        .toList()
        );

        return new RouteDefinition(key, handler, bindings);
    }
}
