import annotations.Endpoint;
import annotations.PathVariable;
import annotations.ProcessedBy;
import annotations.RequestParam;
import core.Framework;
import core.interfaces.ExceptionMapper;
import crm.common.protocol.Response;
import exceptions.RequestProcessException;
import java.util.concurrent.atomic.AtomicReference;
import static org.junit.jupiter.api.Assertions.assertTrue;
import core.processors.ValueParser;
import core.processors.PathVariableProcessor;
import enums.RequestMethod;
import org.junit.jupiter.api.Test;
import protocol.RequestFrame;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

class QueryAndPathTest {
    public record Token(String value) { }

    public static class TokenParser implements ValueParser<Token> {
        @Override public Token parse(String value) { return new Token(value.toUpperCase()); }
    }

    public static class NumberParser implements ValueParser<Number> {
        @Override public Number parse(String value) { return Long.valueOf(value); }
    }

    public static class StringParser implements ValueParser<String> {
        @Override public String parse(String value) { return value; }
    }

    public static class Controller {
        @Endpoint(method = RequestMethod.GET, pathPattern = "/")
        public String root() { return "root"; }

        @Endpoint(method = RequestMethod.GET, pathPattern = "/users/{id}/")
        public Long user(@PathVariable Long id) { return id; }

        @Endpoint(method = RequestMethod.GET, pathPattern = "/wide")
        public Long wide(@RequestParam(name = "n") @ProcessedBy(NumberParser.class) Long value) { return value; }

        @Endpoint(method = RequestMethod.GET, pathPattern = "/number")
        public Integer number(@RequestParam(name = "id") Integer id) { return id; }

        @Endpoint(method = RequestMethod.GET, pathPattern = "/tags")
        public List<String> tags(@RequestParam(name = "tag") List<String> tags) { return tags; }

        @Endpoint(method = RequestMethod.GET, pathPattern = "/numbers")
        public List<Integer> numbers(@RequestParam(name = "n") List<Integer> numbers) { return numbers; }

        @Endpoint(method = RequestMethod.GET, pathPattern = "/empty-default")
        public String emptyDefault(@RequestParam(name = "text", defaultValue = "") String text) { return text; }

        @Endpoint(method = RequestMethod.GET, pathPattern = "/tokens")
        public List<Token> tokens(@RequestParam(name = "t") @ProcessedBy(TokenParser.class) List<Token> tokens) { return tokens; }

        @Endpoint(method = RequestMethod.GET, pathPattern = "/custom")
        public Token custom(@RequestParam(name = "t") Token token) { return token; }

        @Endpoint(method = RequestMethod.GET, pathPattern = "/text")
        public String text(@RequestParam(name = "text") String text) { return text; }

        @Endpoint(method = RequestMethod.GET, pathPattern = "/default")
        public Integer defaultValue(@RequestParam(name = "n", defaultValue = "7") int number) { return number; }

        @Endpoint(method = RequestMethod.GET, pathPattern = "/optional")
        public List<String> optional(@RequestParam(name = "tag", required = false) List<String> tags) { return tags; }
    }

    public static class BroadParser implements PathVariableProcessor<Object> {
        @Override public Object parse(String value) { return 1; }
        @Override public boolean matches(String value) { return true; }
    }

    public static class RuntimeMismatch {
        @Endpoint(method = RequestMethod.GET, pathPattern = "/{value}")
        public Long path(@PathVariable("value") @ProcessedBy(BroadParser.class) Long value) { return value; }
    }

    public static class BadMatcher {
        @Endpoint(method = RequestMethod.GET, pathPattern = "/{value}")
        public String path(@PathVariable("value") @ProcessedBy(StringParser.class) String value) { return value; }
    }

    public static class WrongType {
        @Endpoint(method = RequestMethod.GET, pathPattern = "/wrong")
        public Integer wrong(@RequestParam(name = "x") @ProcessedBy(StringParser.class) Integer value) { return value; }
    }

    public static class RawList {
        @Endpoint(method = RequestMethod.GET, pathPattern = "/raw")
        public Object raw(@RequestParam(name = "x") List value) { return value; }
    }

    public static class WildList {
        @Endpoint(method = RequestMethod.GET, pathPattern = "/wild")
        public Object wild(@RequestParam(name = "x") List<?> value) { return value; }
    }

    public static class NestedList {
        @Endpoint(method = RequestMethod.GET, pathPattern = "/nested")
        public Object nested(@RequestParam(name = "x") List<List<Long>> value) { return value; }
    }

    public abstract static class GenericPathProcessor<T> implements PathVariableProcessor<List<T>> {
        @Override public boolean matches(String value) { return true; }
    }

    public static class StringListProcessor extends GenericPathProcessor<String> {
        @Override public List<String> parse(String value) { return List.of(value); }
    }

    public static class WrongGenericPath {
        @Endpoint(method = RequestMethod.GET, pathPattern = "/{value}")
        public Object path(@PathVariable("value") @ProcessedBy(StringListProcessor.class) List<Long> value) { return value; }
    }

    public static class VariableList {
        @Endpoint(method = RequestMethod.GET, pathPattern = "/variable")
        public <T> Object variable(@RequestParam(name = "x") List<T> value) { return value; }
    }

    @Test
    void separatesQueryAndUsesTypedResolvers() throws Exception {
        try (Framework framework = Framework.builder()
                .valueParser(Token.class, new TokenParser())
                .controller(new Controller()).build()) {
            assertEquals("root", framework.handle(request("///")).getBody());
            assertEquals(42L, framework.handle(request("/users/42///")).getBody());
            assertEquals(1, framework.handle(request("/number?id=1&id=2")).getBody());
            assertEquals(9L, framework.handle(request("/wide?n=9")).getBody());
            assertEquals(List.of("a b", "c+d"), framework.handle(request("/tags?tag=a+b&tag=c%2Bd")).getBody());
            assertEquals(List.of(1, 2), framework.handle(request("/numbers?n=1&n=2")).getBody());
            assertEquals("", framework.handle(request("/empty-default")).getBody());
            assertEquals(List.of(new Token("ONE"), new Token("TWO")), framework.handle(request("/tokens?t=one&t=two")).getBody());
            assertEquals(new Token("ABC"), framework.handle(request("/custom?t=abc")).getBody());
            assertEquals("", framework.handle(request("/text?text=")).getBody());
            assertEquals(400, framework.handle(request("/text")).getStatus());
            assertEquals(7, framework.handle(request("/default")).getBody());
            assertNull(framework.handle(request("/optional")).getBody());
            assertEquals(400, framework.handle(request("/users//42")).getStatus());
            assertEquals(400, framework.handle(request("/users/ 42")).getStatus());
            assertEquals(400, framework.handle(request("/text?text=%GG")).getStatus());
        }
    }

    @Test
    void rejectsUnsupportedTypesBeforeStarting() {
        for (Object controller : List.of(new BadMatcher(), new WrongType(), new RawList(), new WildList(), new NestedList(), new VariableList(), new WrongGenericPath()))
            assertThrows(RuntimeException.class, () -> Framework.builder().controller(controller).build());
    }

    @Test
    void reportsActualAndExpectedTypeWhenParserIsNotStaticallyDetermined() throws Exception {
        AtomicReference<String> diagnostic = new AtomicReference<>();
        ExceptionMapper mapper = new ExceptionMapper() {
            public boolean supports(Throwable exception) { return exception instanceof RequestProcessException; }
            public Response map(Throwable exception) {
                diagnostic.set(((RequestProcessException) exception).getDescription());
                return new Response(500, "Error", null);
            }
        };
        try (Framework framework = Framework.builder().exceptionMapper(mapper).controller(new RuntimeMismatch()).build()) {
            assertEquals(500, framework.handle(request("/123")).getStatus());
            assertTrue(diagnostic.get().contains("java.lang.Integer"));
            assertTrue(diagnostic.get().contains("java.lang.Long"));
            assertTrue(diagnostic.get().contains("BroadParser"));
        }
    }

    public interface GenericController<T> {
        T find(T value);
    }

    public static class StringController implements GenericController<String> {
        @Endpoint(method = RequestMethod.GET, pathPattern = "/generic")
        public String find(@RequestParam(name = "value") String value) { return value; }
    }

    @Test
    void ignoresCompilerBridgeMethods() throws Exception {
        try (Framework framework = Framework.builder().controller(new StringController()).build()) {
            assertEquals("ok", framework.handle(request("/generic?value=ok")).getBody());
        }
    }

    private RequestFrame request(String path) {
        return new RequestFrame(RequestMethod.GET, path, null, null);
    }
}
