package integration.security;

import core.interfaces.ArgumentResolver;
import core.interfaces.PreparedArgumentResolver;
import org.springframework.security.authentication.AuthenticationCredentialsNotFoundException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;

import java.lang.reflect.Parameter;

public class SpringAuthArgumentResolver implements ArgumentResolver {
    @Override
    public boolean supports(Parameter parameter) { return parameter.isAnnotationPresent(Auth.class); }

    @Override
    public PreparedArgumentResolver prepare(Parameter parameter) {
        String claim = parameter.getAnnotation(Auth.class).value();

        Class<?> type = box(parameter.getType());
        return context -> {
            Authentication authentication = SecurityContextHolder.getContext().getAuthentication();

            if (authentication == null || !authentication.isAuthenticated() || !(authentication.getPrincipal() instanceof Jwt jwt))
                throw new AuthenticationCredentialsNotFoundException("Отсутствует проверенный JWT");

            Object value = jwt.getClaim(claim);

            if (value == null || !type.isInstance(value))
                throw new AuthenticationCredentialsNotFoundException("Отсутствует claim необходимого типа");
            return value;
        };
    }

    private Class<?> box(Class<?> type) {
        if (type == int.class) return Integer.class;
        if (type == long.class) return Long.class;
        if (type == double.class) return Double.class;
        if (type == float.class) return Float.class;
        if (type == boolean.class) return Boolean.class;
        if (type == byte.class) return Byte.class;
        if (type == short.class) return Short.class;
        if (type == char.class) return Character.class;
        return type;
    }
}
