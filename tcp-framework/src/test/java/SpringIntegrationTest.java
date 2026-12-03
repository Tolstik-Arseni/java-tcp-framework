import annotations.Endpoint;
import annotations.PublicRoute;
import annotations.TcpController;
import core.Framework;
import crm.common.protocol.Response;
import enums.RequestMethod;
import integration.security.Auth;
import integration.security.SpringSecurityPlugin;
import integration.spring.SpringPlugin;
import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import protocol.RequestFrame;

import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class SpringIntegrationTest {
    @TcpController
    public static class Controller {
        final AtomicInteger calls = new AtomicInteger();

        @Endpoint(method = RequestMethod.GET, pathPattern = "/protected")
        @PreAuthorize("hasRole('ADMIN')")
        public String protectedMethod(@Auth("sub") String subject) {
            calls.incrementAndGet();
            return subject;
        }

        public int count() { return calls.get(); }

        @PublicRoute
        @Endpoint(method = RequestMethod.GET, pathPattern = "/public")
        public String publicMethod() { return "ok"; }
    }

    interface ProtectedContract {
        @PreAuthorize("hasRole('ADMIN')")
        String endpoint();
    }

    public static class InterfaceProtectedController implements ProtectedContract {
        @Endpoint(method = RequestMethod.GET, pathPattern = "/interface")
        public String endpoint() { return "ok"; }
    }

    @Configuration
    @EnableMethodSecurity(proxyTargetClass = true)
    static class TestConfig {
        @Bean Controller controller() { return new Controller(); }
    }

    @Test
    void rejectsUnprotectedPreAuthorizeConfiguration() {
        try (Framework framework = Framework.builder().controller(new InterfaceProtectedController()).build()) {
            assertEquals(200, framework.handle(request("/interface", null)).getStatus());
        } catch (Exception e) {
            throw new AssertionError(e);
        }
        AuthenticationManager manager = authentication -> authentication;
        assertThrows(IllegalStateException.class, () -> Framework.builder()
                .plugin(new SpringSecurityPlugin(manager)).controller(new Controller()).build());
    }

    @Test
    void invokesSpringProxyAndClearsContext() throws Exception {
        try (AnnotationConfigApplicationContext context = new AnnotationConfigApplicationContext(TestConfig.class)) {
            AuthenticationManager manager = authentication -> {
                String value = authentication.getCredentials().toString();
                Jwt jwt = Jwt.withTokenValue(value).header("alg", "test").claim("sub", "user").build();
                return new JwtAuthenticationToken(jwt, List.of(new SimpleGrantedAuthority(value.equals("admin") ? "ROLE_ADMIN" : "ROLE_USER")));
            };
            try (Framework framework = Framework.builder()
                    .plugin(new SpringPlugin(context))
                    .plugin(new SpringSecurityPlugin(manager))
                    .build()) {
                assertEquals(200, framework.handle(request("/public", null)).getStatus());
                assertEquals(401, framework.handle(request("/protected", null)).getStatus());
                assertEquals(403, framework.handle(request("/protected", "user")).getStatus());
                Response allowed = framework.handle(request("/protected", "admin"));
                assertEquals(200, allowed.getStatus());
                assertEquals("user", allowed.getBody());
                assertEquals(1, context.getBean(Controller.class).count());
                assertEquals(null, org.springframework.security.core.context.SecurityContextHolder.getContext().getAuthentication());
            }
        }
    }

    public interface JdkApi {
        String endpoint(String subject);
    }

    @TcpController
    public static class JdkController implements JdkApi {
        @Endpoint(method = RequestMethod.GET, pathPattern = "/jdk")
        @PreAuthorize("hasRole('ADMIN')")
        public String endpoint(@Auth("sub") String subject) { return subject; }
    }

    @Configuration
    @EnableMethodSecurity
    static class JdkConfig {
        @Bean JdkApi jdkController() { return new JdkController(); }
    }

    @Test
    void registersAndInvokesJdkProxy() throws Exception {
        try (AnnotationConfigApplicationContext context = new AnnotationConfigApplicationContext(JdkConfig.class)) {
            AuthenticationManager manager = authentication -> {
                Jwt jwt = Jwt.withTokenValue("token").header("alg", "test").claim("sub", "jdk-user").build();
                return new JwtAuthenticationToken(jwt, List.of(new SimpleGrantedAuthority("ROLE_ADMIN")));
            };
            try (Framework framework = Framework.builder()
                    .plugin(new SpringPlugin(context))
                    .plugin(new SpringSecurityPlugin(manager)).build()) {
                Response response = framework.handle(request("/jdk", "token"));
                assertEquals(200, response.getStatus());
                assertEquals("jdk-user", response.getBody());
            }
        }
    }

    @TcpController
    public static class PartiallySecuredController {
        @Endpoint(method = RequestMethod.GET, pathPattern = "/partial")
        @PreAuthorize("hasRole('ADMIN')")
        @org.springframework.security.access.annotation.Secured("ROLE_ADMIN")
        public String endpoint() { return "ok"; }
    }

    @Configuration
    @EnableMethodSecurity(prePostEnabled = false, securedEnabled = true)
    static class PartialSecurityConfig {
        @Bean PartiallySecuredController partialController() { return new PartiallySecuredController(); }
    }

    @Test
    void rejectsAnotherAdvisorWhenPreAuthorizeIsDisabled() {
        try (AnnotationConfigApplicationContext context = new AnnotationConfigApplicationContext(PartialSecurityConfig.class)) {
            AuthenticationManager manager = authentication -> authentication;
            assertThrows(IllegalStateException.class, () -> Framework.builder()
                    .plugin(new SpringPlugin(context))
                    .plugin(new SpringSecurityPlugin(manager)).build());
        }
    }

    public record SecuredDto(@jakarta.validation.constraints.NotBlank String name) { }

    public interface SecuredDtoApi {
        String create(SecuredDto dto);
    }

    @TcpController
    public static class SecuredDtoController implements SecuredDtoApi {
        @Endpoint(method = RequestMethod.POST, pathPattern = "/secured-dto")
        @PreAuthorize("hasRole('ADMIN')")
        public String create(@annotations.RequestBody @jakarta.validation.Valid SecuredDto dto) {
            return dto.name();
        }
    }

    @Configuration
    @EnableMethodSecurity
    static class SecuredDtoConfig {
        @Bean SecuredDtoApi securedDtoController() { return new SecuredDtoController(); }
    }

    @Test
    void validatesDtoForProtectedJdkProxy() throws Exception {
        try (AnnotationConfigApplicationContext context = new AnnotationConfigApplicationContext(SecuredDtoConfig.class);
             var factory = jakarta.validation.Validation.byDefaultProvider().configure()
                     .messageInterpolator(new org.hibernate.validator.messageinterpolation.ParameterMessageInterpolator())
                     .buildValidatorFactory()) {
            AuthenticationManager manager = authentication -> {
                Jwt jwt = Jwt.withTokenValue("token").header("alg", "test").claim("sub", "user").build();
                return new JwtAuthenticationToken(jwt, List.of(new SimpleGrantedAuthority("ROLE_ADMIN")));
            };
            try (Framework framework = Framework.builder()
                    .plugin(new SpringPlugin(context))
                    .plugin(new SpringSecurityPlugin(manager))
                    .plugin(new integration.validation.JakartaValidationPlugin(factory.getValidator())).build()) {
                Response invalid = framework.handle(new RequestFrame(RequestMethod.POST, "/secured-dto", "{\"name\":\"\"}", "token"));
                assertEquals(400, invalid.getStatus());
                Response valid = framework.handle(new RequestFrame(RequestMethod.POST, "/secured-dto", "{\"name\":\"ok\"}", "token"));
                assertEquals(200, valid.getStatus());
                assertEquals("ok", valid.getBody());
            }
        }
    }

    private RequestFrame request(String path, String token) {
        return new RequestFrame(RequestMethod.GET, path, null, token);
    }
}
