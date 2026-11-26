package core.interfaces;

import core.model.NodeKey;

public interface SegmentProcessingStrategy {
    NodeKey process(String rawPrefix);
}
