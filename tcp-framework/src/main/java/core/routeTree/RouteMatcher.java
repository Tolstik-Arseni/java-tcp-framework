package core.routeTree;

import core.model.NodeKey;
import core.model.RouteKey;
import core.model.Payload;
import core.model.MatchResult;
import core.model.HandlerMethod;
import core.model.TransitionResult;
import exceptions.RequestProcessException;

import java.util.Map;

public class RouteMatcher {
    public MatchResult match(Map.Entry<NodeKey, Payload> routeTree, RouteKey routeKey) {
        String[] segments = routeKey.path().split("/");
        Map.Entry<NodeKey, Payload> parent = routeTree;

        MatchResult matchResult = new MatchResult();

        for (String segment : segments)
            parent = resolveSegment(
                    segment,
                    parent,
                    matchResult
            );

        HandlerMethod handlerMethod = parent.getValue().endPoints().get(routeKey.method());

        matchResult.setHandler(handlerMethod);

        return matchResult;
    }

    //employee/{id}/project/{id} GET
    //employee/{id} GET
    //employee/{id}/projects GET
    //employee/{id}/project/{id} PATCH
    //employee/{id} PATCH
    //employee POST
    private Map.Entry<NodeKey, Payload> resolveSegment(
            String segment,
            Map.Entry<NodeKey, Payload> parent,
            MatchResult collected
    ) {
        TransitionResult found = parent.getValue().transition().goTo(segment);

        if (found == null)
            throw RequestProcessException.notFound("Переданный в запросе маршрут не найден");

        Map.Entry<NodeKey, Payload> child = found.foundChild();

        if (found.parseResult() != null)
            collected.getParams().put(
                    child.getKey().getSegment(),
                    found.parseResult()
            );

        return child;
    }
}
