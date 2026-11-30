package core.model;

import enums.RequestMethod;

import java.util.Map;

public record Payload(
        Map<RequestMethod, RouteDefinition> endPoints,
        Transition transition
) { }
