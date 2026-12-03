package core.interfaces;

import java.lang.reflect.Parameter;
import java.util.function.Consumer;

public interface ArgumentValidator {
    boolean supports(Parameter parameter);

    Consumer<Object> prepare(Parameter parameter);
}
