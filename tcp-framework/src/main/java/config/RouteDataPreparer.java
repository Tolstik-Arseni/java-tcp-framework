package config;

import annotations.Endpoint;
import annotations.PathVariable;
import annotations.ProcessedBy;
import annotations.RequestParam;
import annotations.RoutePrefix;
import core.model.HandlerMethod;
import core.model.ParamKey;
import core.model.PathVariableBinding;
import core.model.RouteDefinition;
import core.model.RouteKey;
import core.processors.PathSegmentMatcher;
import exceptions.RouteDataProcessException;
import utils.PathVariableName;
import utils.PreparePath;

import java.lang.reflect.Method;
import java.lang.reflect.Parameter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public class RouteDataPreparer {
    private final PathVariableProcessorRegistry processors;
    private final ArgumentResolverRegistry resolvers;

    public RouteDataPreparer(PathVariableProcessorRegistry processors, ArgumentResolverRegistry resolvers) {
        this.processors = processors;
        this.resolvers = resolvers;
    }

    public RouteDefinition prepare(Class<?> targetClass, Object bean, Method sourceMethod, Method invocableMethod) {
        Endpoint endpoint = sourceMethod.getAnnotation(Endpoint.class);
        if (endpoint == null) return null;

        String path = preparePath(targetClass, endpoint);
        List<PathVariableBinding> bindings = collectBindings(path);
        HandlerMethod handler = prepareHandler(bean, sourceMethod, invocableMethod);
        Map<String, PathSegmentMatcher> matchers = collectMatchers(sourceMethod, bindings);
        RouteKey routeKey = new RouteKey(endpoint.method(), path, matchers);

        return new RouteDefinition(routeKey, handler, bindings);
    }

    private String preparePath(Class<?> targetClass, Endpoint endpoint) {
        RoutePrefix prefix = targetClass.getAnnotation(RoutePrefix.class);
        try {
            return PreparePath.concatWithPrefix(prefix == null ? "" : prefix.pathPattern(), endpoint.pathPattern());
        } catch (IllegalArgumentException e) {
            throw new RouteDataProcessException("Некорректный шаблон маршрута", e);
        }
    }

    private List<PathVariableBinding> collectBindings(String path) {
        List<PathVariableBinding> bindings = new ArrayList<>();
        Set<String> names = new HashSet<>();
        List<String> segments;

        try {
            segments = PreparePath.templateSegments(path);
        } catch (IllegalArgumentException e) {
            throw new RouteDataProcessException("Некорректный шаблон маршрута", e);
        }

        for (int i = 0; i < segments.size(); i++) {
            if (!ParamKey.isPathVariable(segments.get(i))) continue;

            String name = PreparePath.parameterName(segments.get(i));

            if (!names.add(name))
                throw new RouteDataProcessException("Повторное имя параметра в шаблоне пути: " + name);

            bindings.add(new PathVariableBinding(i, name));
        }
        return List.copyOf(bindings);
    }

    private Map<String, PathSegmentMatcher> collectMatchers(Method method, List<PathVariableBinding> bindings) {
        Map<String, PathSegmentMatcher> matchers = new HashMap<>();
        Set<String> names = new HashSet<>();

        for (PathVariableBinding binding : bindings) names.add(binding.name());

        for (Parameter parameter : method.getParameters()) {
            PathVariable variable = parameter.getAnnotation(PathVariable.class);

            if (parameter.isAnnotationPresent(ProcessedBy.class) && variable == null
                    && !parameter.isAnnotationPresent(RequestParam.class))
                throw new RouteDataProcessException("ProcessedBy требует PathVariable или RequestParam: " + parameter);

            if (variable == null) continue;

            String name = PathVariableName.resolve(parameter);

            if (!names.contains(name))
                throw new RouteDataProcessException("Параметр пути не найден в шаблоне: " + name);
            if (matchers.putIfAbsent(name, processors.selectMatcher(parameter)) != null)
                throw new RouteDataProcessException("Повторное имя параметра пути: " + name);
        }

        return Map.copyOf(matchers);
    }

    private HandlerMethod prepareHandler(Object bean, Method sourceMethod, Method invocableMethod) {
        return new HandlerMethod(
                bean,
                invocableMethod,
                sourceMethod,
                Arrays.stream(sourceMethod.getParameters()).map(resolvers::prepare).toList()
        );
    }
}
