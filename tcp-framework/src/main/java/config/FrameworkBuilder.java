package config;

import com.fasterxml.jackson.databind.ObjectMapper;
import core.Framework;
import core.interfaces.ArgumentResolver;
import core.interfaces.ControllerProvider;
import core.interfaces.ExceptionMapper;
import core.interfaces.FrameworkPlugin;
import core.interfaces.Middleware;
import core.model.ControllerDefinition;
import core.model.RouteDefinition;
import core.processors.PathVariableProcessor;
import core.resolvers.BodyArgumentResolver;
import core.resolvers.ContextArgumentResolver;
import core.resolvers.PathVariableArgumentResolver;
import core.resolvers.RequestParamArgumentResolver;
import core.routeTree.RouteRegistry;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;

public class FrameworkBuilder {
    private int port = 8080;
    private final List<ControllerDefinition> controllers = new ArrayList<>();
    private final List<ControllerProvider> providers = new ArrayList<>();
    private final List<FrameworkPlugin> plugins = new ArrayList<>();
    private final List<Middleware> middleware = new ArrayList<>();
    private final List<ExceptionMapper> exceptionMappers = new ArrayList<>();
    private final PathVariableProcessorRegistry processors = new PathVariableProcessorRegistry();
    private final ArgumentResolverRegistry resolvers = new ArgumentResolverRegistry();
    private final ObjectMapper objectMapper = new ObjectMapper();
    private boolean built;

    public FrameworkBuilder() {
        resolvers.register(new PathVariableArgumentResolver());
        resolvers.register(new BodyArgumentResolver(objectMapper));
        resolvers.register(new ContextArgumentResolver());
        resolvers.register(new RequestParamArgumentResolver());
    }

    public FrameworkBuilder port(int port) {
        if (port < 0 || port > 65535) throw new IllegalArgumentException("Некорректный порт: " + port);
        this.port = port;
        return this;
    }

    public FrameworkBuilder controller(Object controller) {
        controllers.add(new ControllerDefinition(controller.getClass(), controller));
        return this;
    }

    public FrameworkBuilder controllerProvider(ControllerProvider provider) {
        providers.add(provider);
        return this;
    }

    public FrameworkBuilder plugin(FrameworkPlugin plugin) {
        plugins.add(plugin);
        return this;
    }

    public FrameworkBuilder middleware(Middleware value) {
        middleware.add(value);
        return this;
    }

    public FrameworkBuilder argumentResolver(ArgumentResolver value) {
        resolvers.register(value);
        return this;
    }

    public FrameworkBuilder exceptionMapper(ExceptionMapper value) {
        exceptionMappers.add(value);
        return this;
    }

    public FrameworkBuilder pathVariableProcessor(Class<?> type, PathVariableProcessor processor) {
        processors.register(type, processor);
        return this;
    }

    private boolean requiresMethodSecurity(Class<?> targetClass, Method method) {
        return hasPreAuthorize(method.getAnnotations(), new java.util.HashSet<>())
                || hasSecurityInHierarchy(targetClass, method, new java.util.HashSet<>());
    }

    private boolean hasSecurityInHierarchy(Class<?> type, Method method, java.util.Set<Class<?>> visited) {
        if (type == null || !visited.add(type)) return false;

        if (hasPreAuthorize(type.getAnnotations(), new java.util.HashSet<>())) return true;

        try {
            Method declared = type.getDeclaredMethod(method.getName(), method.getParameterTypes());
            if (hasPreAuthorize(declared.getAnnotations(), new java.util.HashSet<>())) return true;
        } catch (NoSuchMethodException ignored) {}

        for (Class<?> parent : type.getInterfaces())
            if (hasSecurityInHierarchy(parent, method, visited)) return true;

        return hasSecurityInHierarchy(type.getSuperclass(), method, visited);
    }

    private boolean hasPreAuthorize(java.lang.annotation.Annotation[] annotations, java.util.Set<Class<?>> visited) {
        for (java.lang.annotation.Annotation annotation : annotations) {
            Class<?> type = annotation.annotationType();

            if (type.getName().equals("org.springframework.security.access.prepost.PreAuthorize")) return true;

            if (!type.getName().startsWith("java.lang.annotation.") && visited.add(type)
                    && hasPreAuthorize(type.getAnnotations(), visited)) return true;
        }
        return false;
    }

    public Framework build() {
        if (built) throw new IllegalStateException("Конфигурация уже использована");

        built = true;

        for (FrameworkPlugin plugin : List.copyOf(plugins)) plugin.configure(this);

        List<ControllerDefinition> definitions = new ArrayList<>(controllers);
        for (ControllerProvider provider : providers) definitions.addAll(provider.getControllers());

        RouteRegistry registry = new RouteRegistry();
        RouteDataPreparer preparer = new RouteDataPreparer(processors, resolvers);

        for (ControllerDefinition definition : definitions) {
            for (Method declared : definition.targetClass().getDeclaredMethods()) {
                if (declared.isAnnotationPresent(annotations.Endpoint.class)
                        && !java.lang.reflect.Modifier.isPublic(declared.getModifiers()))
                    throw new IllegalStateException("Метод маршрута должен быть публичным: " + declared);
            }

            for (Method method : definition.targetClass().getMethods()) {
                if (!method.isAnnotationPresent(annotations.Endpoint.class)) continue;

                if (requiresMethodSecurity(definition.targetClass(), method)
                        && plugins.stream().noneMatch(FrameworkPlugin::supportsMethodSecurity))
                    throw new IllegalStateException("Для защищенного метода не подключена интеграция безопасности: " + method);

                for (FrameworkPlugin plugin : plugins) plugin.validateControllerMethod(definition, method);

                RouteDefinition route = preparer.prepare(
                        definition.targetClass(),
                        definition.instance(),
                        method,
                        definition.invocableMethod().apply(method)
                );
                if (route != null) registry.register(route);
            }
        }

        registry.freeze();

        return new Framework(port, registry, middleware, exceptionMappers, objectMapper);
    }
}
