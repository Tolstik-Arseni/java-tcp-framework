package core.processors;

@FunctionalInterface
public interface PathSegmentMatcher {
    boolean matches(String value);
}
