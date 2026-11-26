package core.model;

import enums.RequestMethod;

import java.util.Map;

public record Payload(
        Map<RequestMethod, HandlerMethod> endPoints,
        Transition transition
) { }
