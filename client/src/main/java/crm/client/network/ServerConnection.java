package crm.client.network;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import crm.common.protocol.RequestFrame;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.UUID;

public final class ServerConnection implements AutoCloseable {
    private final ConnectionSettings settings;
    private final ObjectMapper json = new ObjectMapper();
    private volatile Socket active;
    private volatile String pendingCommand;
    public ServerConnection(ConnectionSettings settings) {
        this.settings = settings;
    }

    public JsonNode request(String method, String path, Object body, String token)
        throws IOException, ServerException {
        boolean mutation = !method.equals("GET") && token != null;
        if (mutation && pendingCommand != null)
            throw new IOException("Есть неподтверждённая команда");
        RequestFrame frame =
            new RequestFrame(method, path, body == null ? null : json.writeValueAsString(body), token,
                mutation ? Map.of("requestId", UUID.randomUUID().toString()) : Map.of());
        String serialized = json.writeValueAsString(frame);
        // Вход и выход не повторяются автоматически: результат может быть неопределённым.
        int attempts = path.equals("/auth/login") || path.equals("/auth/logout") ? 1 : 2;
        IOException failure = null;
        for (int i = 0; i < attempts; i++) {
            try {
                return exchange(serialized);
            } catch (IOException e) {
                failure = e;
            }
        }
        if (mutation && !path.equals("/auth/logout"))
            pendingCommand = serialized;
        throw failure;
    }

    public boolean hasPendingCommand() {
        return pendingCommand != null;
    }
    public JsonNode retryPendingCommand() throws IOException, ServerException {
        String command = pendingCommand;
        if (command == null)
            throw new IllegalStateException("Нет неподтверждённой команды");
        try {
            JsonNode result = exchange(command);
            pendingCommand = null;
            return result;
        } catch (ServerException e) {
            pendingCommand = null;
            throw e;
        }
    }
    public void clearPendingCommand() {
        pendingCommand = null;
    }
    private JsonNode exchange(String request) throws IOException, ServerException {
        try (Socket socket = new Socket()) {
            active = socket;
            socket.connect(
                new InetSocketAddress(settings.host(), settings.port()), settings.connectTimeout());
            socket.setSoTimeout(settings.readTimeout());
            var writer =
                new BufferedWriter(new OutputStreamWriter(socket.getOutputStream(), StandardCharsets.UTF_8));
            var reader =
                new BufferedReader(new InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8));
            writer.write(request);
            writer.newLine();
            writer.flush();
            String line = reader.readLine();
            if (line == null)
                throw new EOFException("Соединение прервано");
            JsonNode response = json.readTree(line);
            int status = response.path("status").asInt();
            if (status < 200 || status >= 300) {
                JsonNode body = response.path("body");
                String message =
                    body.isTextual() ? userMessage(body.asText()) : "Не удалось выполнить операцию";
                throw new ServerException(status, message);
            }
            return response.path("body");
        } finally {
            active = null;
        }
    }
    private String userMessage(String value) {
        if (!value.matches(".*[А-Яа-яЁё].*"))
            return "Не удалось выполнить операцию";
        return value.replace("DISCOVERY", "анализ потребности")
            .replace("PROPOSAL", "предложение")
            .replace("NEGOTIATION", "переговоры")
            .replace("WON", "успешное завершение")
            .replace("LOST", "отказ")
            .replace("QUALIFIED", "квалифицировано")
            .replace("DISQUALIFIED", "отклонено")
            .replace("CONTACTED", "контакт установлен")
            .replace("CONVERTED", "конвертировано")
            .replace("NEW", "новое");
    }
    @Override
    public void close() throws IOException {
        Socket socket = active;
        if (socket != null)
            socket.close();
    }
}
