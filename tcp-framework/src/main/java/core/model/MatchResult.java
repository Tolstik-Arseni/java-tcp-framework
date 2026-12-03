package core.model;

import java.util.Map;

public record MatchResult(
        HandlerMethod handlerMethod,
        Map<String, String> params
) {
    public MatchResult {
        params = Map.copyOf(params);
    }

}
