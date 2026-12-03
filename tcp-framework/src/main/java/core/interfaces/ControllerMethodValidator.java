package core.interfaces;

import core.model.ControllerDefinition;

import java.lang.reflect.Method;

@FunctionalInterface
public interface ControllerMethodValidator {
    void validate(ControllerDefinition controller, Method method);
}
