package integration.validation;

import core.interfaces.ArgumentValidator;
import exceptions.RequestProcessException;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Path;
import jakarta.validation.Valid;
import jakarta.validation.Validator;

import java.lang.reflect.Parameter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Consumer;

public class JakartaArgumentValidator implements ArgumentValidator {
    private final Validator validator;

    public JakartaArgumentValidator(Validator validator) {
        this.validator = Objects.requireNonNull(validator);
    }

    @Override
    public boolean supports(Parameter parameter) {
        return parameter.isAnnotationPresent(Valid.class);
    }

    @Override
    public Consumer<Object> prepare(Parameter parameter) {
        return this::validate;
    }

    private void validate(Object value) {
        if (value == null) return;

        List<String> errors = new ArrayList<>();
        if (value instanceof Iterable<?> values) {
            int index = 0;
            for (Object element : values) {
                collectErrors(element, "[" + index + "]", errors);
                index++;
            }
        } else {
            collectErrors(value, "", errors);
        }

        if (!errors.isEmpty()) {
            Collections.sort(errors);
            throw new RequestProcessException(
                    "Bad Request", null, 400,
                    "Ошибки валидации: " + String.join("; ", errors)
            );
        }
    }

    private void collectErrors(Object value, String prefix, List<String> errors) {
        if (value == null) return;

        for (ConstraintViolation<?> violation : validator.validate(value)) {
            String path = safePath(violation.getPropertyPath());
            String field = prefix.isEmpty() ? path : prefix + (path.isEmpty() ? "" : "." + path);
            if (field.isEmpty()) field = "<объект>";

            String constraint = violation.getConstraintDescriptor().getAnnotation().annotationType().getSimpleName();
            Map<String, Object> attributes = violation.getConstraintDescriptor().getAttributes();
            List<String> limits = attributes.entrySet().stream()
                    .filter(entry -> entry.getValue() instanceof Number)
                    .sorted(Map.Entry.comparingByKey())
                    .map(entry -> entry.getKey() + "=" + entry.getValue())
                    .toList();

            String details = limits.isEmpty() ? "" : " (" + String.join(", ", limits) + ")";
            Object template = attributes.get("message");
            String message = template instanceof String text && !text.isBlank()
                    && !text.contains("{") && !text.contains("}") && !text.contains("$")
                    ? ": " + text : "";
            errors.add(field + ": не выполнено ограничение " + constraint + details + message);
        }
    }

    private String safePath(Path path) {
        StringBuilder result = new StringBuilder();
        for (Path.Node node : path) {
            if (node.isInIterable())
                result.append(node.getIndex() == null ? "[*]" : "[" + node.getIndex() + "]");

            String name = node.getName();
            if (name == null || name.startsWith("<")) continue;
            if (!result.isEmpty()) result.append('.');
            result.append(name);
        }
        return result.toString();
    }
}
