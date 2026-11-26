package core.model;

import lombok.Getter;

import java.util.Objects;

@Getter
public abstract class NodeKey {
    protected final String segment;

    public NodeKey(String segment) { this.segment = segment; }

    public boolean match(String anotherPrefix) { return Objects.equals(segment, anotherPrefix); }

    protected abstract boolean equalsAdditional(NodeKey other);

    protected abstract int additionalHashCode();

    @Override
    public int hashCode() {
        int result = getClass().hashCode();

        result = 31 * result + segment.hashCode();

        result = 31 * result + additionalHashCode();

        return result;
    }

    @Override
    public boolean equals(Object obj) {
        if (this == obj) return true;

        if (obj == null || getClass() != obj.getClass()) return false;

        NodeKey other = (NodeKey) obj;

        return Objects.equals(segment, other.getSegment())
                && equalsAdditional(other);
    }
}
