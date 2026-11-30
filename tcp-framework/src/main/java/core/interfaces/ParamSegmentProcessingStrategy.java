package core.interfaces;

import core.model.NodeKey;
import core.model.ParamKey;
import exceptions.RouteProcessException;

public class ParamSegmentProcessingStrategy implements SegmentProcessingStrategy {
    @Override
    public NodeKey process(String rawPrefix) throws RouteProcessException {
        // ПЕРЕРАБОАТЬ ПОЛНОСТЬЮ В СООТВЕТСВИИ С ТЕКУЩЕЙ РЕАЛИЗАЦИЕЙ маршрутизации, resolve переменных и прочего

        if (rawPrefix.isBlank() ||
                !rawPrefix.matches("\\{(?=(?:(?!\\})[^:])*:?(?:(?!\\})[^:])*\\})(?:(?!\\})\\S){3,}\\}")
        ) throw new RouteProcessException("");

        rawPrefix = rawPrefix.substring(1, rawPrefix.length() - 1);

        if (!rawPrefix.contains(":"))
            return new ParamKey(
                    rawPrefix,
                    null
            );

        String[] parts = rawPrefix.split(":", -1);

        if (parts[0].isBlank() || parts[1].isBlank())
            throw new RouteProcessException("");

        return new ParamKey(
                parts[0],

        );
    }
}
