import annotations.Endpoint;
import core.Framework;
import core.interfaces.ExceptionMapper;
import crm.common.protocol.Response;
import enums.RequestMethod;
import org.junit.jupiter.api.Test;
import protocol.RequestFrame;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

public class RequestProcessingTest {
    public static class Controller {
        @Endpoint(method = RequestMethod.GET, pathPattern = "/failure")
        public String fail() { throw new IllegalArgumentException("internal detail"); }

        @Endpoint(method = RequestMethod.GET, pathPattern = "/ok")
        public String ok() { return "ok"; }
    }

    @Test
    void mapsOriginalExceptionAndRunsFinally() throws Exception {
        List<String> events = new ArrayList<>();
        ExceptionMapper mapper = new ExceptionMapper() {
            public boolean supports(Throwable exception) { return exception instanceof IllegalArgumentException; }
            public Response map(Throwable exception) { return new Response(422, "Mapped", null); }
        };
        try (Framework framework = Framework.builder()
                .middleware((context, chain) -> {
                    events.add("before");
                    try { return chain.proceed(context); }
                    finally { events.add("after"); }
                })
                .exceptionMapper(mapper)
                .controller(new Controller()).build()) {
            Response response = framework.handle(new RequestFrame(RequestMethod.GET, "/failure", null, null, null));
            assertEquals(422, response.getStatus());
            assertEquals(List.of("before", "after"), events);
        }
    }

    @Test
    void middlewareCanStopBeforeController() throws Exception {
        try (Framework framework = Framework.builder()
                .middleware((context, chain) -> new Response(202, "Stopped", null))
                .controller(new Controller()).build()) {
            assertEquals(202, framework.handle(new RequestFrame(RequestMethod.GET, "/ok", null, null, null)).getStatus());
        }
    }

    @Test
    void unexpectedControllerExceptionDoesNotExposeDetails() throws Exception {
        try (Framework framework = Framework.builder().controller(new Controller()).build()) {
            Response response = framework.handle(new RequestFrame(RequestMethod.GET, "/failure", null, null, null));
            assertEquals(500, response.getStatus());
            assertEquals(null, response.getBody());
        }
    }
}
