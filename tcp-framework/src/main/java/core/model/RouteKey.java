package core.model;

import core.processors.PathSegmentMatcher;
import enums.RequestMethod;

import java.util.Map;

public record RouteKey(
        RequestMethod method,
        String path,
        Map<String, PathSegmentMatcher> parameters
) {
    public RouteKey {
        parameters = Map.copyOf(parameters);
    }
}
