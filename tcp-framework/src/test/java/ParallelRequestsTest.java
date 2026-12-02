import annotations.Endpoint;
import annotations.PathVariable;
import core.Framework;
import enums.RequestMethod;
import org.junit.jupiter.api.Test;
import protocol.RequestFrame;

import java.util.ArrayList;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ParallelRequestsTest {
    public static class Controller {
        @Endpoint(method = RequestMethod.GET, pathPattern = "/values/{id}")
        public Long value(@PathVariable("id") Long id) { return id; }
    }

    @Test
    void keepsArgumentsAndPathVariablesSeparate() throws Exception {
        try (Framework framework = Framework.builder().controller(new Controller()).build();
             var executor = Executors.newFixedThreadPool(8)) {
            var results = new ArrayList<java.util.concurrent.Future<Object>>();
            for (int i = 0; i < 100; i++) {
                long id = i;
                results.add(executor.submit(() -> framework.handle(new RequestFrame(
                        RequestMethod.GET, "/values/" + id, null, null, null)).getBody()));
            }
            for (int i = 0; i < results.size(); i++)
                assertEquals((long) i, results.get(i).get(5, TimeUnit.SECONDS));
        }
    }
}
