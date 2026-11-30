package core.processors;

@FunctionalInterface
public interface ValueParser<T> {
    T parse(String value);
}
