package core.routeTree;

import core.model.MatchResult;
import core.model.NodeKey;
import core.model.ParamKey;
import core.model.PathVariableBinding;
import core.model.Payload;
import core.model.RouteDefinition;
import core.model.RouteKey;
import enums.RequestMethod;
import exceptions.RequestProcessException;

import java.util.HashMap;
import java.util.Map;

public class RouteMatcher {
    public MatchResult match(Map.Entry<NodeKey, Payload> routeTree, RouteKey routeKey) {
        String[] segments = RouteRegistry.segments(routeKey.path());

        Map<Integer, String> captured = new HashMap<>();

        RouteDefinition route = search(routeTree.getValue(), segments, 0, routeKey.method(), captured);

        if (route == null)
            throw RequestProcessException.notFound("Переданный в запросе маршрут не найден");

        Map<String, Object> values = new HashMap<>();

        for (PathVariableBinding binding : route.bindings())
            values.put(
                    binding.name(),
                    binding.parser().parse(captured.get(binding.position()))
            );

        return new MatchResult(route.handler(), values);
    }

    private RouteDefinition search(
            Payload parent,
            String[] segments,
            int position,
            RequestMethod method,
            Map<Integer, String> captured
    ) {
        if (position == segments.length) return parent.endPoints().get(method);

        for (Map.Entry<NodeKey, Payload> candidate : parent.transition().candidates(segments[position])) {
            boolean parameter = candidate.getKey() instanceof ParamKey;

            if (parameter) captured.put(position, segments[position]);

            RouteDefinition found = search(candidate.getValue(), segments, position + 1, method, captured);

            if (found != null) return found;

            if (parameter) captured.remove(position);
        }

        return null;
    }
}
