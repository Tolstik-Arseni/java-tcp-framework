package core.interfaces;

import core.model.NodeKey;
import core.model.ParamKey;
import core.processors.StandardPathVariableProcessor;
import exceptions.RouteProcessException;

public class ParamSegmentProcessingStrategy implements SegmentProcessingStrategy {
    @Override
    public NodeKey process(String rawPrefix) throws RouteProcessException {
        if (!ParamKey.isPathVariable(rawPrefix) || rawPrefix.substring(1, rawPrefix.length() - 1).isBlank())
            throw new RouteProcessException("Некорректный параметр пути: " + rawPrefix);

        return new ParamKey(rawPrefix, StandardPathVariableProcessor.STRING);
    }
}
