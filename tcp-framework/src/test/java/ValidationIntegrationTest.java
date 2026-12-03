import annotations.Endpoint;
import annotations.RequestBody;
import core.Framework;
import core.interfaces.ArgumentValidator;
import java.lang.reflect.Parameter;
import java.util.function.Consumer;
import enums.RequestMethod;
import integration.validation.JakartaValidationPlugin;
import jakarta.validation.Valid;
import jakarta.validation.Validation;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.Map;
import org.hibernate.validator.messageinterpolation.ParameterMessageInterpolator;
import org.junit.jupiter.api.Test;
import protocol.RequestFrame;

import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

class ValidationIntegrationTest {
    public record Dto(@NotBlank(message = "Укажите имя") String name) { }
    public record SizedDto(@Size(min = 3, max = 6) String name) { }
    public record NestedDto(@Valid Map<String, Dto> values) { }

    public static class Controller {
        final AtomicInteger calls = new AtomicInteger();

        @Endpoint(method = RequestMethod.POST, pathPattern = "/nested")
        public String nested(@RequestBody @Valid NestedDto dto) { return "ok"; }

        @Endpoint(method = RequestMethod.POST, pathPattern = "/size")
        public String sized(@RequestBody @Valid SizedDto dto) { return dto.name(); }

        @Endpoint(method = RequestMethod.POST, pathPattern = "/list")
        public int list(@RequestBody @Valid List<Dto> dto) { return dto.size(); }

        @Endpoint(method = RequestMethod.POST, pathPattern = "/dto")
        public String create(@RequestBody @Valid Dto dto) {
            calls.incrementAndGet();
            return dto.name();
        }
    }

    @Test
    void validatorIsExplicitAndChecksDtoBeforeController() throws Exception {
        Controller plain = new Controller();
        try (Framework framework = Framework.builder().controller(plain).build()) {
            assertEquals(200, framework.handle(request("{\"name\":\"\"}")).getStatus());
            assertEquals(1, plain.calls.get());
        }

        Controller secured = new Controller();
        try (var factory = Validation.byDefaultProvider().configure()
                .messageInterpolator(new ParameterMessageInterpolator()).buildValidatorFactory();
             Framework framework = Framework.builder()
                     .plugin(new JakartaValidationPlugin(factory.getValidator()))
                     .controller(secured).build()) {
            var invalid = framework.handle(request("{\"name\":\"\"}"));
            assertEquals(400, invalid.getStatus());
            assertEquals(0, secured.calls.get());
            assertEquals("Ошибки валидации: name: не выполнено ограничение NotBlank: Укажите имя", invalid.getBody());
            assertEquals(200, framework.handle(request("{\"name\":\"Valid\"}")).getStatus());
            assertEquals(1, secured.calls.get());
            var sized = framework.handle(new RequestFrame(RequestMethod.POST, "/size", "{\"name\":\"x\"}", null));
            assertEquals(400, sized.getStatus());
            assertEquals("Ошибки валидации: name: не выполнено ограничение Size (max=6, min=3)", sized.getBody());
            var confidential = framework.handle(new RequestFrame(RequestMethod.POST, "/size", "{\"name\":\"confidential-value\"}", null));
            assertEquals(400, confidential.getStatus());
            assertFalse(confidential.getBody().toString().contains("confidential-value"));
            var list = framework.handle(new RequestFrame(RequestMethod.POST, "/list", "[{\"name\":\"\"},{\"name\":\"ok\"}]", null));
            assertEquals(400, list.getStatus());
            assertEquals("Ошибки валидации: [0].name: не выполнено ограничение NotBlank: Укажите имя", list.getBody());
            var nested = framework.handle(new RequestFrame(RequestMethod.POST, "/nested", "{\"values\":{\"secret-key\":{\"name\":\"\"}}}", null));
            assertEquals(400, nested.getStatus());
            assertEquals("Ошибки валидации: values[*].name: не выполнено ограничение NotBlank: Укажите имя", nested.getBody());
            assertFalse(nested.getBody().toString().contains("secret-key"));
        }
    }

    @Test
    void genericArgumentValidationIsPreparedOnce() throws Exception {
        AtomicInteger preparations = new AtomicInteger();
        AtomicInteger validations = new AtomicInteger();
        ArgumentValidator validator = new ArgumentValidator() {
            public boolean supports(Parameter parameter) { return parameter.getType() == Dto.class; }
            public Consumer<Object> prepare(Parameter parameter) {
                preparations.incrementAndGet();
                return value -> validations.incrementAndGet();
            }
        };
        try (Framework framework = Framework.builder().argumentValidator(validator).controller(new Controller()).build()) {
            assertEquals(1, preparations.get());
            framework.handle(request("{\"name\":\"one\"}"));
            framework.handle(request("{\"name\":\"two\"}"));
            assertEquals(1, preparations.get());
            assertEquals(2, validations.get());
        }
    }

    private RequestFrame request(String body) {
        return new RequestFrame(RequestMethod.POST, "/dto", body, null);
    }
}
