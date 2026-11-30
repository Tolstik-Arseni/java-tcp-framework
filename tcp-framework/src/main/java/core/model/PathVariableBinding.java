package core.model;

import core.processors.ValueParser;

public record PathVariableBinding(
        int position,
        String name,
        ValueParser<?> parser
) { }
