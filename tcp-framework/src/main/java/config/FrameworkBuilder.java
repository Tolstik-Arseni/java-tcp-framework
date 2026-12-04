package config;

import annotations.Endpoint;
import com.fasterxml.jackson.databind.ObjectMapper;
import core.Framework;
import core.interfaces.ArgumentResolver;
import core.interfaces.ArgumentValidator;
import core.interfaces.ControllerMethodValidator;
import core.interfaces.ControllerProvider;
import core.interfaces.ExceptionMapper;
import core.interfaces.FrameworkPlugin;
import core.interfaces.Middleware;
import core.model.ControllerDefinition;
import core.model.RouteDefinition;
import core.processors.PathVariableProcessor;
import core.processors.ValueParser;
import core.resolvers.BodyArgumentResolver;
import core.resolvers.ContextArgumentResolver;
import core.resolvers.PathVariableArgumentResolver;
import core.resolvers.RequestParamArgumentResolver;
import core.routeTree.RouteRegistry;

import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.Objects;

public class FrameworkBuilder {
    private int port = 8080;
    private final List<ControllerDefinition> controllers = new ArrayList<>();
    private final List<ControllerProvider> providers = new ArrayList<>();
    private final List<FrameworkPlugin> plugins = new ArrayList<>();
    private final List<Middleware> middleware = new ArrayList<>();
    private final List<ExceptionMapper> exceptionMappers = new ArrayList<>();
    private final List<ControllerMethodValidator> validators = new ArrayList<>();
    private final PathVariableProcessorRegistry processors = new PathVariableProcessorRegistry();
    private final ArgumentResolverRegistry resolvers = new ArgumentResolverRegistry();
    private ObjectMapper objectMapper = new ObjectMapper();
    private boolean built;

    public FrameworkBuilder() {
        resolvers.register(new PathVariableArgumentResolver(processors));
        resolvers.register(new ContextArgumentResolver());
        resolvers.register(new RequestParamArgumentResolver(processors));
    }

    public FrameworkBuilder objectMapper(ObjectMapper value) {
        if (built) throw new IllegalStateException("Конфигурация уже использована");
        objectMapper = Objects.requireNonNull(value, "ObjectMapper обязателен");
        return this;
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

    public FrameworkBuilder argumentValidator(ArgumentValidator validator) {
        resolvers.registerValidator(validator);
        return this;
    }

    public FrameworkBuilder exceptionMapper(ExceptionMapper value) {
        exceptionMappers.add(value);
        return this;
    }

    public FrameworkBuilder controllerMethodValidator(ControllerMethodValidator validator) {
        validators.add(validator);
        return this;
    }

    public FrameworkBuilder pathVariableProcessor(Class<?> type, PathVariableProcessor<?> processor) {
        processors.register(type, processor);
        return this;
    }

    public FrameworkBuilder valueParser(Class<?> type, ValueParser<?> parser) {
        processors.register(type, parser);
        return this;
    }

    public Framework build() {
        if (built) throw new IllegalStateException("Конфигурация уже использована");
        built = true;

        applyPlugins();
        resolvers.register(new BodyArgumentResolver(objectMapper));
        RouteRegistry registry = new RouteRegistry();
        RouteDataPreparer preparer = new RouteDataPreparer(processors, resolvers);

        for (ControllerDefinition definition : collectControllers())
            registerController(definition, preparer, registry);

        registry.freeze();

        return new Framework(port, registry, middleware, exceptionMappers, objectMapper);
    }

    private void applyPlugins() {
        for (FrameworkPlugin plugin : List.copyOf(plugins)) plugin.configure(this);
    }

    private List<ControllerDefinition> collectControllers() {
        List<ControllerDefinition> definitions = new ArrayList<>(controllers);

        for (ControllerProvider provider : providers) definitions.addAll(provider.getControllers());

        return definitions;
    }

    private void registerController(ControllerDefinition definition, RouteDataPreparer preparer, RouteRegistry registry) {
        Set<Method> methods = new LinkedHashSet<>(Arrays.asList(definition.targetClass().getMethods()));
        methods.addAll(Arrays.asList(definition.targetClass().getDeclaredMethods()));

        for (Method sourceMethod : methods) {
            if (sourceMethod.isBridge() || sourceMethod.isSynthetic()) continue;
            if (!sourceMethod.isAnnotationPresent(Endpoint.class)) continue;
            if (!Modifier.isPublic(sourceMethod.getModifiers()))
                throw new IllegalStateException("Метод маршрута должен быть публичным: " + sourceMethod);

            for (ControllerMethodValidator validator : validators)
                validator.validate(definition, sourceMethod);

            Method invocableMethod = definition.invocableMethod().apply(sourceMethod);
            RouteDefinition route = preparer.prepare(definition.targetClass(), definition.instance(), sourceMethod, invocableMethod);

            registry.register(route);
        }
    }
}
