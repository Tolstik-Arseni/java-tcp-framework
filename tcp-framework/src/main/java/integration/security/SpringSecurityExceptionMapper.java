package integration.security;

import core.interfaces.ExceptionMapper;
import crm.common.protocol.Response;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;

public class SpringSecurityExceptionMapper implements ExceptionMapper {
    @Override
    public boolean supports(Throwable exception) {
        return exception instanceof AuthenticationException || exception instanceof AccessDeniedException;
    }

    @Override
    public Response map(Throwable exception) {
        return exception instanceof AuthenticationException
                ? new Response(401, "Unauthorized", null)
                : new Response(403, "Forbidden", null);
    }
}
