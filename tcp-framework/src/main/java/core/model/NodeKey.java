package core.model;

public abstract class NodeKey {
    protected abstract boolean equalsAdditional(NodeKey other);

    protected abstract int additionalHashCode();

    @Override
    public final int hashCode() {
        return 31 * getClass().hashCode() + additionalHashCode();
    }

    @Override
    public final boolean equals(Object obj) {
        if (this == obj) return true;

        if (obj == null || getClass() != obj.getClass()) return false;

        return equalsAdditional((NodeKey) obj);
    }
}
