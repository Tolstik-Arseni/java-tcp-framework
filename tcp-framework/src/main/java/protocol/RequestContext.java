package protocol;

import core.model.MatchResult;
import enums.RequestMethod;
import exceptions.RequestProcessException;
import lombok.Getter;

import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Getter
public class RequestContext {
    private final RequestFrame requestFrame;
    private final RequestMethod type;
    private final String path;
    private final Map<String, List<String>> queryParams;
    private final String rawBody;
    private final MatchResult matchResult;

    public RequestContext(RequestFrame requestFrame, MatchResult matchResult, String path) {
        this.requestFrame = requestFrame;
        this.type = requestFrame.method();
        String[] parts = requestFrame.path().split("\\?", 2);
        this.path = parts[0].startsWith("/") ? "/" + path : path;
        this.queryParams = parseQueryParams(parts.length == 2 ? parts[1] : "");
        this.rawBody = requestFrame.body() == null ? "" : requestFrame.body();
        this.matchResult = matchResult;
    }

    private Map<String, List<String>> parseQueryParams(String query) {
        Map<String, List<String>> params = new LinkedHashMap<>();
        if (query.isEmpty()) return Map.of();

        try {
            for (String param : query.split("&", -1)) {
                String[] pair = param.split("=", 2);
                String name = URLDecoder.decode(pair[0], StandardCharsets.UTF_8);
                String value = URLDecoder.decode(pair.length > 1 ? pair[1] : "", StandardCharsets.UTF_8);
                if (name.isBlank()) throw new IllegalArgumentException("Пустое имя параметра запроса");
                params.computeIfAbsent(name, key -> new ArrayList<>()).add(value);
            }
        } catch (IllegalArgumentException e) {
            throw new RequestProcessException("Bad Request", e, 400, "Некорректные параметры запроса");
        }

        Map<String, List<String>> result = new LinkedHashMap<>();
        params.forEach((name, values) -> result.put(name, List.copyOf(values)));
        return Map.copyOf(result);
    }
}
