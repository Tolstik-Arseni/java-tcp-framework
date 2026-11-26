package core.routeTree;

import config.PathVariableProcessorRegistry;
import core.model.*;
import core.model.ParamData;
import core.processors.PathVariableProcessor;
import core.processors.StandardPathVariableProcessor;

import java.util.Map;

public class RouteMatcher {
    private MatchResult matchResult;

    public MatchResult match(Map.Entry<NodeKey, Payload> routeTree, RouteKey routeKey) {
        String[] segments = routeKey.path().split("/");
        MatchResult result = new MatchResult();

        for (String segment : segments) {

        }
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
        Payload found = parent.getValue().transition().goToStatic(segment);

        if (found == null) {

        }

        return return Map.entry(
                necKey,
                necPayload
        );
    }
}
