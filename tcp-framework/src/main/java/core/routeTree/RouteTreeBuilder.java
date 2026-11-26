package core.routeTree;

import config.PathVariableProcessorRegistry;
import core.model.*;

import core.processors.PathVariableProcessor;
import core.processors.StandardPathVariableProcessor;
import enums.RequestMethod;

import exceptions.RouteProcessException;
import lombok.Getter;

import java.util.EnumMap;
import java.util.Map;

@Getter
public class RouteTreeBuilder {
    private final Map.Entry<NodeKey, Payload> top;

    public RouteTreeBuilder() {
        top = Map.entry(
                new StaticKey("/"),
                new Payload(
                        new EnumMap<>(RequestMethod.class),
                        new Transition()
                )
        );
    }

    public void addRoute(RouteKey routeKey, HandlerMethod handler) {
        Map.Entry<NodeKey, Payload> candidate = searchCandidate(routeKey);

        if (candidate.getValue().endPoints().containsKey(routeKey.method()))
            throw new RouteProcessException(
                    "Обнаружен дубликат пути : path=" + routeKey.path()
                    + " ; type=" + routeKey.method()
                    + " ; where=" + handler.bean().getClass() + " | " + handler.method().toString()
            );

        candidate.getValue().endPoints().put(
                routeKey.method(),
                handler
        );
    }


    private Map.Entry<NodeKey, Payload> searchCandidate(RouteKey routeKey) {
        String[] segments = routeKey.path().split("/");

        Map.Entry<NodeKey, Payload> parent = top;

        for (String segment : segments) {
            parent = resolveSegment(
                    segment,
                    parent
            );

            completeNodeKey(
                    routeKey,
                    parent.getKey()
            );
        }

        return parent;
    }

    private Map.Entry<NodeKey, Payload> resolveSegment(
            String segment,
            Map.Entry<NodeKey, Payload> parent
    ) {
        NodeKey necKey = NodeKeyBuilder.create(segment);

        Payload necPayload = parent.getValue().transition().goTo(necKey);

        if (necPayload == null) {
            necPayload = new Payload(
                    new EnumMap<>(RequestMethod.class),
                    new Transition()
            );

            parent.getValue().transition().putNode(
                    necKey,
                    necPayload
            );
        }

        return Map.entry(necKey, necPayload);
    }

    private void completeNodeKey(RouteKey routeKey, NodeKey key) {
        if (key instanceof ParamKey paramKey) {
            PathVariableProcessorDescriptor pathVariableProcessorDescriptor = routeKey.parameters().get(
                    paramKey.getSegment()
            );

            if (pathVariableProcessorDescriptor == null) {
                pathVariableProcessorDescriptor = new PathVariableProcessorDescriptor();
                pathVariableProcessorDescriptor.setTargetType(String.class);
            }

            if ()

            paramKey.setProcessor(pathVariableProcessorDescriptor);
        }
    }

    private Payload processParams(String segment, Map<NodeKey, Payload> params) {
        for (NodeKey param : params.keySet()) {
            PathVariableProcessorDescriptor pathVariableProcessorDescriptor = ((ParamKey) param).getProcessInfo();

            Class<?> type = pathVariableProcessorDescriptor.getType();
            Class<?> processing = pathVariableProcessorDescriptor.getProcessing();

            PathVariableProcessor process = StandardPathVariableProcessor
                    .getIfStandard(processing != null ? processing : type);

            if (process == null && processing != null)
                process = PathVariableProcessorRegistry.getProcessing(processing);

            if (process == null) throw RequestProcessException("Не найден обработуич на тип параметров");

            ОТПРАВИТЬ в класс с PathVariableProcessorRegistry
        }
    }
}
