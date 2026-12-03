package core.routeTree;

import core.model.NodeKey;
import core.model.ParamKey;
import core.model.Payload;
import core.model.RouteDefinition;
import core.model.RouteKey;
import core.model.StaticKey;
import core.model.Transition;
import core.processors.PathSegmentMatcher;
import core.processors.StandardPathVariableProcessor;
import enums.RequestMethod;
import exceptions.RouteProcessException;
import lombok.Getter;
import utils.PreparePath;

import java.util.EnumMap;
import java.util.Map;

@Getter
public class RouteRegistry {
    private final Map.Entry<NodeKey, Payload> top;
    private boolean frozen;

    public RouteRegistry() {
        top = Map.entry(new StaticKey("/"), newPayload());
    }

    public void register(RouteDefinition route) {
        if (frozen) throw new IllegalStateException("Регистрация маршрутов завершена");

        RouteKey routeKey = route.routeKey();
        Payload parent = top.getValue();

        for (String segment : PreparePath.segments(routeKey.path())) {
            NodeKey key = ParamKey.isPathVariable(segment)
                    ? createParameterKey(segment, routeKey)
                    : createStaticKey(segment);

            Payload child = parent.transition().goTo(key);

            if (child == null) {
                child = newPayload();
                parent.transition().putNode(key, child);
            }

            parent = child;
        }

        if (parent.endPoints().containsKey(routeKey.method()))
            throw new RouteProcessException("Обнаружен дубликат пути : path=" + routeKey.path() + " ; type=" + routeKey.method());

        parent.addEndpoint(routeKey.method(), route);
    }

    private NodeKey createParameterKey(String segment, RouteKey routeKey) {
        String name = PreparePath.parameterName(segment);
        PathSegmentMatcher matcher = routeKey.parameters().getOrDefault(name, StandardPathVariableProcessor.STRING);

        return new ParamKey(matcher);
    }

    private NodeKey createStaticKey(String segment) {
        return new StaticKey(segment);
    }

    public void freeze() {
        top.getValue().freeze();
        frozen = true;
    }

    private static Payload newPayload() {
        return new Payload(new EnumMap<>(RequestMethod.class), new Transition());
    }
}
