package core.model;

import java.util.Map;

public record TransitionResult(
        Object parseResult,
        Map.Entry<NodeKey, Payload> foundChild
) { }
