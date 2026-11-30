package core.model;

public class StaticKey extends NodeKey {
    public StaticKey(String segment) {
        super(segment);
    }

    @Override
    protected boolean equalsAdditional(NodeKey other) {
        return true;
    }

    @Override
    protected int additionalHashCode() {
        return 0;
    }
}
