package core.processors;

public interface PathVariableProcessor {
    Object parse(String value);
    boolean matches(String value);
}
