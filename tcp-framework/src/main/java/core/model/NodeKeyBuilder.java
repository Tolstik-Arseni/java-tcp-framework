package core.model;

import core.interfaces.ParamSegmentProcessingStrategy;
import core.interfaces.SegmentProcessingStrategy;
import core.interfaces.StaticSegmentProcessingStrategy;
import enums.ChildType;

public class NodeKeyBuilder {
    private NodeKeyBuilder() {}

    public static NodeKey create(String segment) {
        ChildType type = getTypeOfNode(segment);

        return getSegmentProcessingStrategy(type).process(segment);
    }

    public static ChildType getTypeOfNode(String segment) {
        if (ParamKey.isPathVariable(segment))
            return ChildType.PARAM_CHILD;

        return ChildType.STATIC_CHILD;
    }

    private static SegmentProcessingStrategy getSegmentProcessingStrategy(ChildType type) {
        if (type == null) {
            throw new IllegalArgumentException("Тип стратегии обработки NodeKey не задан");
        }

        return switch (type) {
            case PARAM_CHILD -> new ParamSegmentProcessingStrategy();
            case STATIC_CHILD -> new StaticSegmentProcessingStrategy();
        };
    }
}
