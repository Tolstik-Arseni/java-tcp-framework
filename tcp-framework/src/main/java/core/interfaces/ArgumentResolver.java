package core.interfaces;

import java.lang.reflect.Parameter;

public interface ArgumentResolver {
    boolean supports(Parameter parameter);
    PreparedArgumentResolver prepare(Parameter parameter);
}
