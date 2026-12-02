package core.interfaces;

import config.FrameworkBuilder;
import core.model.ControllerDefinition;

import java.lang.reflect.Method;

public interface FrameworkPlugin {
    void configure(FrameworkBuilder builder);
    default boolean supportsMethodSecurity() { return false; }
    default void validateControllerMethod(ControllerDefinition controller, Method method) { }
}
