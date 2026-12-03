package core.processors;

public interface PathVariableProcessor<T>
        extends PathSegmentMatcher, ValueParser<T> {
}
