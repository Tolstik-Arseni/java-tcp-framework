package integration.security;

import annotations.PublicRoute;
import core.interfaces.Middleware;
import core.interfaces.MiddlewareChain;
import crm.common.protocol.Response;
import org.springframework.security.authentication.AuthenticationCredentialsNotFoundException;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.server.resource.authentication.BearerTokenAuthenticationToken;
import protocol.RequestContext;

public class SpringSecurityMiddleware implements Middleware {
    private final AuthenticationManager authenticationManager;

    public SpringSecurityMiddleware(AuthenticationManager authenticationManager) { this.authenticationManager = authenticationManager; }

    @Override
    public Response handle(RequestContext context, MiddlewareChain chain) {
        SecurityContextHolder.clearContext();

        try {
            if (context.getMatchResult().getHandlerMethod().sourceMethod().isAnnotationPresent(PublicRoute.class))
                return chain.proceed(context);

            String token = context.getRequestFrame().token();

            if (token == null || token.isBlank()) throw new AuthenticationCredentialsNotFoundException("Отсутствует токен");

            Authentication authentication = authenticationManager.authenticate(new BearerTokenAuthenticationToken(token));

            if (authentication == null || !authentication.isAuthenticated())
                throw new AuthenticationCredentialsNotFoundException("Аутентификация не выполнена");

            SecurityContext securityContext = SecurityContextHolder.createEmptyContext();
            securityContext.setAuthentication(authentication);
            SecurityContextHolder.setContext(securityContext);

            return chain.proceed(context);
        } finally {
            SecurityContextHolder.clearContext();
        }
    }
}
