package core.routeTree;

import core.model.HandlerMethod;
import core.model.NodeKey;
import core.model.NodeKeyBuilder;
import core.model.ParamKey;
import core.model.PathVariableBinding;
import core.model.Payload;
import core.model.RouteDefinition;
import core.model.RouteKey;
import core.model.StaticKey;
import core.model.Transition;
import core.processors.PathSegmentMatcher;
import core.processors.ValueParser;
import core.processors.StandardPathVariableProcessor;
import enums.RequestMethod;
import exceptions.RouteProcessException;
import lombok.Getter;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

@Getter
public class RouteRegistry {
    private final Map.Entry<NodeKey, Payload> top;
    private boolean frozen;

    public RouteRegistry() {
        top = Map.entry(new StaticKey("/"), newPayload());
    }

    public void register(RouteDefinition route) {
        registerRoute(route.routeKey(), route.handler(), route);
    }

    public void register(RouteKey routeKey, HandlerMethod handler) {
        registerRoute(routeKey, handler, null);
    }

    private void registerRoute(RouteKey routeKey, HandlerMethod handler, RouteDefinition prepared) {
        if (frozen) throw new IllegalStateException("Регистрация маршрутов завершена");

        List<PathVariableBinding> bindings = new ArrayList<>();
        String[] segments = segments(routeKey.path());
        Payload parent = top.getValue();

        for (int i = 0; i < segments.length; i++) {
            String segment = segments[i];
            NodeKey key;

            if (ParamKey.isPathVariable(segment)) {
                String name = segment.substring(1, segment.length() - 1);
                PathSegmentMatcher matcher = routeKey.parameters().getOrDefault(name, StandardPathVariableProcessor.STRING);
                key = new ParamKey(name, matcher);

                if (prepared == null) {
                    if (!(matcher instanceof ValueParser<?> parser))
                        throw new RouteProcessException("Для параметра пути не задан преобразователь: " + name);

                    bindings.add(new PathVariableBinding(i, name, parser));
                }
            } else {
                key = NodeKeyBuilder.create(segment);
            }

            Payload child = parent.transition().goTo(key);

            if (child == null) {
                child = newPayload();
                parent.transition().putNode(key, child);
            }

            parent = child;
        }

        if (parent.endPoints().containsKey(routeKey.method()))
            throw new RouteProcessException("Обнаружен дубликат пути : path=" + routeKey.path() + " ; type=" + routeKey.method());

        parent.addEndpoint(routeKey.method(), prepared == null ? new RouteDefinition(routeKey, handler, bindings) : prepared);
    }

    public void freeze() {
        top.getValue().freeze();

        frozen = true;
    }

    public static String[] segments(String path) {
        String normalized = path.replaceFirst("^/+", "");

        return normalized.isEmpty() ? new String[0] : normalized.split("/", -1);
    }

    private static Payload newPayload() {
        return new Payload(new EnumMap<>(RequestMethod.class), new Transition());
    }
}
