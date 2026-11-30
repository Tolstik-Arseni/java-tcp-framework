package core.resolvers;

import core.interfaces.ArgumentResolver;
import core.interfaces.PreparedArgumentResolver;
import protocol.RequestContext;

import java.lang.reflect.Parameter;

public class ContextArgumentResolver implements ArgumentResolver {
    @Override
    public boolean supports(Parameter parameter) {
        return parameter.getType() == RequestContext.class;
    }

    @Override
    public PreparedArgumentResolver prepare(Parameter parameter) {
        return context -> context;
    }
}
