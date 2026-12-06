package crm.client.network;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import java.io.*;
import java.net.ServerSocket;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.concurrent.Executors;
import static org.junit.jupiter.api.Assertions.*;

class ServerConnectionTest {
    @Test void repeatsUnansweredCommandWithSameIdentifierAndPayload() throws Exception {
        try (var server = new ServerSocket(0); var executor = Executors.newSingleThreadExecutor()) {
            var received = executor.submit(() -> {
                try (var first = server.accept(); var reader = new BufferedReader(new InputStreamReader(first.getInputStream(), StandardCharsets.UTF_8))) {
                    String initial = reader.readLine();
                    try (var second = server.accept(); var next = new BufferedReader(new InputStreamReader(second.getInputStream(), StandardCharsets.UTF_8));
                         var out = new BufferedWriter(new OutputStreamWriter(second.getOutputStream(), StandardCharsets.UTF_8))) {
                        String retry = next.readLine();
                        out.write("{\"status\":204,\"message\":\"No Content\",\"body\":null}\n"); out.flush();
                        return new String[]{initial, retry};
                    }
                }
            });
            var client = new ServerConnection(new ConnectionSettings("127.0.0.1", server.getLocalPort(), 1000, 1000));
            client.request("POST", "/tasks/123/start", Map.of("expectedVersion", 2), "token");
            String[] frames = received.get();
            assertEquals(frames[0], frames[1]);
            var frame = new ObjectMapper().readTree(frames[0]);
            assertFalse(frame.path("metadata").path("requestId").asText().isBlank());
            assertEquals(2, new ObjectMapper().readTree(frame.path("body").asText()).path("expectedVersion").asInt());
        }
    }
    @Test void uncertainCommandMustBeRetriedBeforeAnyNewMutation() throws Exception {
        try (var server = new ServerSocket(0); var executor = Executors.newSingleThreadExecutor()) {
            var received = executor.submit(() -> {
                String[] frames = new String[3];
                for (int i = 0; i < 3; i++) {
                    try (var socket = server.accept(); var reader = new BufferedReader(new InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8));
                         var out = new BufferedWriter(new OutputStreamWriter(socket.getOutputStream(), StandardCharsets.UTF_8))) {
                        frames[i] = reader.readLine();
                        if (i == 2) { out.write("{\"status\":204,\"message\":\"No Content\",\"body\":null}\n"); out.flush(); }
                    }
                }
                return frames;
            });
            var client = new ServerConnection(new ConnectionSettings("127.0.0.1", server.getLocalPort(), 1000, 1000));
            assertThrows(IOException.class, () -> client.request("POST", "/tasks/123/start", Map.of("expectedVersion", 2), "token"));
            assertTrue(client.hasPendingCommand());
            assertThrows(IOException.class, () -> client.request("POST", "/tasks/other/start", Map.of("expectedVersion", 0), "token"));
            client.retryPendingCommand();
            assertFalse(client.hasPendingCommand());
            String[] frames = received.get();
            assertEquals(frames[0], frames[1]);
            assertEquals(frames[0], frames[2]);
        }
    }
}
