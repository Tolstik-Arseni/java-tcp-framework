import annotations.Endpoint;
import annotations.PathVariable;
import annotations.RequestParam;
import core.Framework;
import enums.RequestMethod;
import org.junit.jupiter.api.Test;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertTrue;

class TcpTransportTest {
    public static class Controller {
        @Endpoint(method = RequestMethod.GET, pathPattern = "/users/{id}")
        public String user(@PathVariable("id") Long id, @RequestParam(name = "tag", required = false) List<String> tags) {
            return "id=" + id + (tags == null ? "" : ":" + String.join(",", tags));
        }
    }

    @Test
    void exchangesJsonLinesAndClosesConnections() throws Exception {
        int port;
        try (ServerSocket freePort = new ServerSocket(0, 1, InetAddress.getLoopbackAddress())) {
            port = freePort.getLocalPort();
        }
        var executor = Executors.newSingleThreadExecutor();
        try (Framework framework = Framework.builder().port(port).controller(new Controller()).build()) {
            var running = executor.submit(() -> { framework.start(); return null; });
            Socket connected = null;
            long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(5);
            while (connected == null && System.nanoTime() < deadline) {
                try { connected = new Socket(InetAddress.getLoopbackAddress(), port); }
                catch (java.net.ConnectException e) { Thread.sleep(20); }
            }
            if (connected == null) throw new AssertionError("Сервер не запустился");
            try (Socket socket = connected;
                 BufferedWriter writer = new BufferedWriter(new OutputStreamWriter(socket.getOutputStream(), StandardCharsets.UTF_8));
                 BufferedReader reader = new BufferedReader(new InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8))) {
                socket.setSoTimeout(3000);
                writer.write("{\"method\":\"GET\",\"path\":\"/users/42\"}\n");
                writer.write("{\"method\":\"GET\",\"path\":\"/users/42?tag=a&tag=b\"}\n");
                writer.write("invalid-json\n");
                writer.flush();
                assertTrue(reader.readLine().contains("id=42"));
                assertTrue(reader.readLine().contains("id=42:a,b"));
                assertTrue(reader.readLine().contains("400"));
                framework.close();
                running.get(3, TimeUnit.SECONDS);
            }
        } finally {
            executor.shutdownNow();
        }
    }
}
