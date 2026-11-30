package core.model;

import java.util.Map;

public record MatchResult(
        HandlerMethod handlerMethod,
        Map<String, Object> params
) {
    public MatchResult {
        params = Map.copyOf(params);
    }

    public HandlerMethod getHandlerMethod() { return handlerMethod; }
    public Map<String, Object> getParams() { return params; }
}
