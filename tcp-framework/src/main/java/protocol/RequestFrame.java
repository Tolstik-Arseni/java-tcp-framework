package protocol;

import enums.RequestMethod;
import java.util.Map;

public record RequestFrame(
        RequestMethod method,
        String path,
        String body,
        String token,
        Map<String, String> metadata
) {
    public RequestFrame {
        metadata = metadata == null ? Map.of() : Map.copyOf(metadata);
    }

    public RequestFrame(RequestMethod method, String path, String body, String token) {
        this(method, path, body, token, Map.of());
    }
}
