package core.resolvers;

import annotations.RequestParam;
import core.interfaces.ArgumentResolver;
import core.interfaces.PreparedArgumentResolver;
import core.processors.StandardPathVariableProcessor;
import exceptions.RouteDataProcessException;
import exceptions.RequestProcessException;

import java.lang.reflect.Parameter;

public class RequestParamArgumentResolver implements ArgumentResolver {
    @Override
    public boolean supports(Parameter parameter) {
        return parameter.isAnnotationPresent(RequestParam.class);
    }

    @Override
    public PreparedArgumentResolver prepare(Parameter parameter) {
        RequestParam annotation = parameter.getAnnotation(RequestParam.class);

        StandardPathVariableProcessor processor = StandardPathVariableProcessor.getIfStandard(parameter.getType());

        if (processor == null) throw new RouteDataProcessException("Не найден обработчик параметра запроса: " + parameter);

        String name = annotation.name();
        String defaultValue = annotation.defaultValue();

        return context -> {
            String value = context.getQueryParams().getOrDefault(name, defaultValue);

            if (!processor.matches(value))
                throw new RequestProcessException("Bad Request", null, 400, "Некорректный параметр запроса: " + name);

            return processor.parse(value);
        };
    }
}
