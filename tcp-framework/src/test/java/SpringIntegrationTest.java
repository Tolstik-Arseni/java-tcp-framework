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
        assertThrows(IllegalStateException.class, () -> Framework.builder().controller(new Controller()).build());
        assertThrows(IllegalStateException.class, () -> Framework.builder().controller(new InterfaceProtectedController()).build());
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

    private RequestFrame request(String path, String token) {
        return new RequestFrame(RequestMethod.GET, path, null, null, token);
    }
}
