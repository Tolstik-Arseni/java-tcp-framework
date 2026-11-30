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

    public FrameworkBuilder() {
        resolvers.register(new PathVariableArgumentResolver());
        resolvers.register(new BodyArgumentResolver(objectMapper));
        resolvers.register(new ContextArgumentResolver());
        resolvers.register(new RequestParamArgumentResolver());
    }

    public FrameworkBuilder port(int port) { this.port = port; return this; }
    public FrameworkBuilder controller(Object controller) { controllers.add(new ControllerDefinition(controller.getClass(), controller)); return this; }
    public FrameworkBuilder controllerProvider(ControllerProvider provider) { providers.add(provider); return this; }
    public FrameworkBuilder plugin(FrameworkPlugin plugin) { plugins.add(plugin); return this; }
    public FrameworkBuilder middleware(Middleware value) { middleware.add(value); return this; }
    public FrameworkBuilder argumentResolver(ArgumentResolver value) { resolvers.register(value); return this; }
    public FrameworkBuilder exceptionMapper(ExceptionMapper value) { exceptionMappers.add(value); return this; }
    public FrameworkBuilder pathVariableProcessor(Class<?> type, PathVariableProcessor processor) { processors.register(type, processor); return this; }

    public Framework build() {
        for (FrameworkPlugin plugin : List.copyOf(plugins)) plugin.configure(this);
        List<ControllerDefinition> definitions = new ArrayList<>(controllers);
        for (ControllerProvider provider : providers) definitions.addAll(provider.getControllers());
        RouteRegistry registry = new RouteRegistry();
        RouteDataPreparer preparer = new RouteDataPreparer(processors, resolvers);
        for (ControllerDefinition definition : definitions) {
            for (Method method : definition.targetClass().getMethods()) {
                if (!method.isAnnotationPresent(annotations.Endpoint.class)) continue;
                RouteDefinition route = preparer.prepare(definition.instance(), method, definition.invocableMethod().apply(method));
                if (route != null) registry.register(route);
            }
        }
        return new Framework(port, registry, middleware, exceptionMappers, objectMapper);
    }
}
