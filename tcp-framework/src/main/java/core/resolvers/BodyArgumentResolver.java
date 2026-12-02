package core.resolvers;

import annotations.RequestBody;
import com.fasterxml.jackson.databind.JavaType;
import com.fasterxml.jackson.databind.ObjectMapper;
import core.interfaces.ArgumentResolver;
import core.interfaces.PreparedArgumentResolver;
import exceptions.RequestProcessException;

import java.lang.reflect.Parameter;

public class BodyArgumentResolver implements ArgumentResolver {
    private final ObjectMapper objectMapper;

    public BodyArgumentResolver(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    @Override
    public boolean supports(Parameter parameter) {
        return parameter.isAnnotationPresent(RequestBody.class);
    }

    @Override
    public PreparedArgumentResolver prepare(Parameter parameter) {
        JavaType type = objectMapper.constructType(parameter.getParameterizedType());

        return context -> {
            try {
                return objectMapper.readValue(context.getRawBody(), type);
            } catch (Exception e) {
                throw new RequestProcessException("Bad Request", e, 400, "Некорректное тело запроса");
            }
        };
    }
}
