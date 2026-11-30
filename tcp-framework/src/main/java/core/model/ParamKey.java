package core.model;

import core.processors.PathSegmentMatcher;
import lombok.Getter;

import java.util.Objects;

@Getter
public class ParamKey extends NodeKey {
    private final PathSegmentMatcher matcher;

    public ParamKey(String prefix, PathSegmentMatcher matcher) {
        super("");
        this.matcher = Objects.requireNonNull(matcher);
    }

    public static boolean isPathVariable(String prefix) {
        return prefix.startsWith("{") && prefix.endsWith("}");
    }

    @Override
    protected int additionalHashCode() {
        return matcher.hashCode();
    }

    @Override
    protected boolean equalsAdditional(NodeKey other) {
        return Objects.equals(matcher, ((ParamKey) other).matcher);
    }
}
