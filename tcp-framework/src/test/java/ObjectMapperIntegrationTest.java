import annotations.Endpoint;
import annotations.RequestBody;
import com.fasterxml.jackson.core.JsonGenerator;
import com.fasterxml.jackson.core.JsonParser;
import com.fasterxml.jackson.databind.DeserializationContext;
import com.fasterxml.jackson.databind.JsonDeserializer;
import com.fasterxml.jackson.databind.JsonSerializer;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializerProvider;
import com.fasterxml.jackson.databind.module.SimpleModule;
import core.Framework;
import enums.RequestMethod;
import org.junit.jupiter.api.Test;
import protocol.RequestFrame;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

class ObjectMapperIntegrationTest {
    public record Value(String text) { }

    public static class Controller {
        @Endpoint(method = RequestMethod.POST, pathPattern = "/echo")
        public Value echo(@RequestBody Value value) { return value; }
    }

    @Test
    void providedMapperIsUsedForRequestBodyAndSocketResponse() throws Exception {
        SimpleModule module = new SimpleModule();
        module.addDeserializer(Value.class, new JsonDeserializer<>() {
            @Override
            public Value deserialize(JsonParser parser, DeserializationContext context) throws IOException {
                return new Value("in:" + parser.getValueAsString());
            }
        });
        module.addSerializer(Value.class, new JsonSerializer<>() {
            @Override
            public void serialize(Value value, JsonGenerator generator, SerializerProvider serializers) throws IOException {
                generator.writeString("out:" + value.text());
            }
        });
        ObjectMapper mapper = new ObjectMapper().registerModule(module);
        int port;
        try (ServerSocket freePort = new ServerSocket(0, 1, InetAddress.getLoopbackAddress())) {
            port = freePort.getLocalPort();
        }

        var executor = Executors.newSingleThreadExecutor();
        try (Framework framework = Framework.builder().port(port).objectMapper(mapper).controller(new Controller()).build()) {
            var running = executor.submit(() -> { framework.start(); return null; });
            Socket connected = null;
            long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(5);
            while (connected == null && System.nanoTime() < deadline) {
                try { connected = new Socket(InetAddress.getLoopbackAddress(), port); }
                catch (java.net.ConnectException ex) { Thread.sleep(20); }
            }
            assertNotNull(connected);

            try (Socket socket = connected;
                 var writer = new BufferedWriter(new OutputStreamWriter(socket.getOutputStream(), StandardCharsets.UTF_8));
                 var reader = new BufferedReader(new InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8))) {
                socket.setSoTimeout(3000);
                writer.write(new ObjectMapper().writeValueAsString(new RequestFrame(RequestMethod.POST, "/echo", "\"abc\"", null)));
                writer.newLine();
                writer.flush();
                var response = new ObjectMapper().readTree(reader.readLine());
                assertEquals(200, response.get("status").intValue());
                assertEquals("out:in:abc", response.get("body").textValue());
            }
            framework.close();
            running.get(3, TimeUnit.SECONDS);
        } finally {
            executor.shutdownNow();
        }
    }
}
