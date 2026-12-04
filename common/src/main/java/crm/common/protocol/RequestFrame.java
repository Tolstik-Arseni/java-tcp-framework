package crm.common.protocol;

import java.util.Map;

/** Сетевой формат команды, доступный клиентскому приложению без зависимости от серверного фреймворка. */
public record RequestFrame(String method, String path, String body, String token, Map<String, String> metadata) {
    public RequestFrame {
        metadata = metadata == null ? Map.of() : Map.copyOf(metadata);
    }

    public RequestFrame(String method, String path, String body, String token) {
        this(method, path, body, token, Map.of());
    }
}
