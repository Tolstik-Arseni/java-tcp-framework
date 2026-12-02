import annotations.Endpoint;
import annotations.PathVariable;
import annotations.ProcessedBy;
import annotations.RequestBody;
import core.Framework;
import core.interfaces.ArgumentResolver;
import core.interfaces.PreparedArgumentResolver;
import core.processors.PathVariableProcessor;
import crm.common.protocol.Response;
import enums.RequestMethod;
import org.junit.jupiter.api.Test;
import protocol.RequestFrame;

import java.lang.reflect.Parameter;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class FrameworkBehaviorTest {
    public record Data(String value) { }

    public static class UpperProcessor implements PathVariableProcessor {
        public Object parse(String value) { return value.toUpperCase(); }
        public boolean matches(String value) { return value.startsWith("a"); }
    }

    public static class LowerProcessor implements PathVariableProcessor {
        public Object parse(String value) { return value.toLowerCase(); }
        public boolean matches(String value) { return value.startsWith("b"); }
        @Override public boolean equals(Object other) { return other instanceof PathVariableProcessor; }
        @Override public int hashCode() { return 1; }
    }

    public static class Controller {
        @Endpoint(method = RequestMethod.POST, pathPattern = "/one/{name}")
        public String one(@PathVariable("name") @ProcessedBy(UpperProcessor.class) String name, @RequestBody Data data) {
            return name + data.value();
        }
        @Endpoint(method = RequestMethod.GET, pathPattern = "/two/{name}")
        public String two(@PathVariable("name") @ProcessedBy(LowerProcessor.class) String name) { return name; }
        @Endpoint(method = RequestMethod.GET, pathPattern = "/three/{name}")
        public String three(@PathVariable("name") String name) { return name; }
    }

    public static class Duplicate {
        @Endpoint(method = RequestMethod.GET, pathPattern = "/{id}/{id}")
        public String one(@PathVariable("id") String id) { return id; }
    }

    @Test
    void preparesArgumentsAndRunsMiddlewareInOrder() throws Exception {
        List<String> order = new ArrayList<>();
        try (Framework framework = Framework.builder()
                .middleware((context, chain) -> { order.add("first-before"); Response result = chain.proceed(context); order.add("first-after"); return result; })
                .middleware((context, chain) -> { order.add("second-before"); Response result = chain.proceed(context); order.add("second-after"); return result; })
                .controller(new Controller()).build()) {
            Response response = framework.handle(new RequestFrame(RequestMethod.POST, "/one/abc", null, "{\"value\":\"!\"}", null));
            assertEquals(200, response.getStatus());
            assertEquals("ABC!", response.getBody());
            assertEquals(List.of("first-before", "second-before", "second-after", "first-after"), order);
            assertEquals("bcd", framework.handle(new RequestFrame(RequestMethod.GET, "/two/bCD", null, null, null)).getBody());
            assertEquals("AbC", framework.handle(new RequestFrame(RequestMethod.GET, "/three/AbC", null, null, null)).getBody());
        }
    }

    @Test
    void rejectsDuplicateVariableNamesAndAmbiguousResolvers() {
        assertThrows(RuntimeException.class, () -> Framework.builder().controller(new Duplicate()).build());
        ArgumentResolver conflicting = new ArgumentResolver() {
            public boolean supports(Parameter parameter) { return parameter.isAnnotationPresent(PathVariable.class); }
            public PreparedArgumentResolver prepare(Parameter parameter) { return context -> "bad"; }
        };
        assertThrows(RuntimeException.class, () -> Framework.builder().argumentResolver(conflicting).controller(new Controller()).build());
    }

    @Test
    void selectsResolverOnceAtBuild() throws Exception {
        AtomicInteger checks = new AtomicInteger();
        AtomicInteger preparations = new AtomicInteger();
        ArgumentResolver resolver = new ArgumentResolver() {
            public boolean supports(Parameter parameter) { checks.incrementAndGet(); return parameter.getType() == AtomicInteger.class; }
            public PreparedArgumentResolver prepare(Parameter parameter) { preparations.incrementAndGet(); return context -> new AtomicInteger(7); }
        };
        try (Framework framework = Framework.builder().argumentResolver(resolver).controller(new CustomController()).build()) {
            assertEquals(1, checks.get());
            assertEquals(1, preparations.get());
            framework.handle(new RequestFrame(RequestMethod.GET, "/custom", null, null, null));
            framework.handle(new RequestFrame(RequestMethod.GET, "/custom", null, null, null));
            assertEquals(1, checks.get());
            assertEquals(1, preparations.get());
        }
    }

    public static class CustomController {
        @Endpoint(method = RequestMethod.GET, pathPattern = "/custom")
        public int value(AtomicInteger value) { return value.get(); }
    }

    public record Identifier(String value) { }

    public static class IdentifierProcessor implements PathVariableProcessor {
        public Object parse(String value) { return new Identifier(value); }
        public boolean matches(String value) { return value.startsWith("x"); }
    }

    public static class DefaultProcessorController {
        @Endpoint(method = RequestMethod.GET, pathPattern = "/ids/{id}")
        public String value(@PathVariable("id") Identifier id) { return id.value(); }
    }

    @Test
    void registersCustomDefaultWithoutChangingOtherInstances() throws Exception {
        try (Framework framework = Framework.builder()
                .pathVariableProcessor(Identifier.class, new IdentifierProcessor())
                .controller(new DefaultProcessorController()).build()) {
            assertEquals("x7", framework.handle(new RequestFrame(RequestMethod.GET, "/ids/x7", null, null, null)).getBody());
            assertThrows(RuntimeException.class, () -> Framework.builder().controller(new DefaultProcessorController()).build());
        }
    }
}
