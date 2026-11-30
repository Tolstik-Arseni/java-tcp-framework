package integration.security;

import config.FrameworkBuilder;
import core.interfaces.FrameworkPlugin;
import org.springframework.security.authentication.AuthenticationManager;

public class SpringSecurityPlugin implements FrameworkPlugin {
    private final AuthenticationManager authenticationManager;

    public SpringSecurityPlugin(AuthenticationManager authenticationManager) { this.authenticationManager = authenticationManager; }

    @Override
    public void configure(FrameworkBuilder builder) {
        builder.middleware(new SpringSecurityMiddleware(authenticationManager));
        builder.argumentResolver(new SpringAuthArgumentResolver());
        builder.exceptionMapper(new SpringSecurityExceptionMapper());
    }
}
