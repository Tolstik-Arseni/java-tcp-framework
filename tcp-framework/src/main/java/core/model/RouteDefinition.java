package core.model;

import java.util.List;

public record RouteDefinition(
        RouteKey routeKey,
        HandlerMethod handler,
        List<PathVariableBinding> bindings
) {
    public RouteDefinition {
        bindings = List.copyOf(bindings);
    }
}
