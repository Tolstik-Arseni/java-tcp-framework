package core.model;

import lombok.Getter;

import java.util.Objects;

@Getter
public class StaticKey extends NodeKey {
    private final String segment;

    public StaticKey(String segment) {
        this.segment = Objects.requireNonNull(segment);
    }

    @Override
    protected boolean equalsAdditional(NodeKey other) {
        return segment.equals(((StaticKey) other).segment);
    }

    @Override
    protected int additionalHashCode() {
        return segment.hashCode();
    }
}
