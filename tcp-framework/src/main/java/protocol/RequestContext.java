package protocol;

import core.model.MatchResult;
import enums.RequestMethod;
import lombok.Getter;

import java.util.HashMap;
import java.util.Map;

@Getter
public class RequestContext {
    private final RequestFrame requestFrame;
    private final RequestMethod type;
    private final String path;
    private final Map<String, String> queryParams;
    private final String rawBody;
    private final MatchResult matchResult;

    public RequestContext(RequestFrame requestFrame, MatchResult matchResult) {
        this.requestFrame = requestFrame;
        this.type = requestFrame.method();

        String rawPath = requestFrame.path() == null ? "" : requestFrame.path().trim();
        this.path = rawPath.split("\\?", 2)[0];

        this.queryParams = parseQueryParams(requestFrame.query());
        this.rawBody = requestFrame.body() == null ? "" : requestFrame.body();

        this.matchResult = matchResult;
    }

    private Map<String, String> parseQueryParams(String query) {
        Map<String, String> params = new HashMap<>();
        if (query == null || query.isBlank()) return Map.of();

        for (String param : query.split("&+")) {
            String[] keyValue = param.trim().split("=", 2);
            if (keyValue[0].isBlank()) continue;
            params.put(keyValue[0].trim(), keyValue.length > 1 ? keyValue[1].trim() : "");
        }

        return Map.copyOf(params);
    }
}
