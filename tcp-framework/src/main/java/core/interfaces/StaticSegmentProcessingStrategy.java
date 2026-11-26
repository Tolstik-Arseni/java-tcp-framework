package core.interfaces;

import core.model.NodeKey;
import core.model.StaticKey;
import exceptions.RouteProcessException;

public class StaticSegmentProcessingStrategy implements SegmentProcessingStrategy {
    @Override
    public NodeKey process(String rawPrefix) throws RouteProcessException {
        if (rawPrefix.isBlank())
            throw new RouteProcessException("");
        if (rawPrefix.contains(" "))
            throw new RouteProcessException("");

        return new StaticKey(rawPrefix);
    }
}
