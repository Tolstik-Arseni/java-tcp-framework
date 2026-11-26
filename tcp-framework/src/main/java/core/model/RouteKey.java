package core.model;

import enums.RequestMethod;

import java.util.Map;

public record RouteKey(
        RequestMethod method,
        String path,
        Map<String, PathVariableProcessorDescriptor> parameters
) { }
