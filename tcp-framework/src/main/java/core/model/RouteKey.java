package core.model;

import core.processors.PathVariableProcessor;
import enums.RequestMethod;

import java.util.Map;

public record RouteKey(
        RequestMethod method,
        String path,
        Map<String, PathVariableProcessor> parameters
) {
    public RouteKey {
        parameters = Map.copyOf(parameters);
    }
}
