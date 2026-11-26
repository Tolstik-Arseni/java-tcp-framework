package core.model;

public record QueryData(
        String defaultValue,
        Class<?> processing
) { }
