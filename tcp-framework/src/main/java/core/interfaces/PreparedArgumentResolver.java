package core.interfaces;

import protocol.RequestContext;

@FunctionalInterface
public interface PreparedArgumentResolver {
    Object resolve(RequestContext context);
}
