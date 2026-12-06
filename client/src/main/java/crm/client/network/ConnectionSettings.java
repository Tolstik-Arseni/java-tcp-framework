package crm.client.network;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

public record ConnectionSettings(String host, int port, int connectTimeout, int readTimeout) {
    public static ConnectionSettings load() throws IOException {
        Properties p = new Properties();
        Path path = Path.of(System.getProperty("crm.client.config", "config/client.local.properties"));
        if (Files.exists(path))
            try (var in = Files.newBufferedReader(path)) {
                p.load(in);
            }
        try {
            return new ConnectionSettings(p.getProperty("server.host", "127.0.0.1"),
                Integer.parseInt(p.getProperty("server.port", "9090")),
                Integer.parseInt(p.getProperty("client.socket.connectTimeoutMillis", "5000")),
                Integer.parseInt(p.getProperty("client.socket.readTimeoutMillis", "30000")));
        } catch (NumberFormatException e) {
            throw new IOException("Некорректные параметры подключения", e);
        }
    }
}
