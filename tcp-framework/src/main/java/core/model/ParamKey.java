package core.model;

import core.processors.PathVariableProcessor;
import lombok.Getter;
import lombok.Setter;

import java.util.Objects;

@Getter
@Setter
public class ParamKey extends NodeKey {
    private PathVariableProcessor processor;

    public ParamKey(String prefix, PathVariableProcessor processor) {
        super(prefix);
        this.processor = processor;
    }

    public static boolean isPathVariable(String prefix) { return prefix.startsWith("{") && prefix.endsWith("}"); }

    @Override
    protected int additionalHashCode() {
        return processor.hashCode();
    }

    @Override
    protected boolean equalsAdditional(NodeKey other) {
        ParamKey param = (ParamKey) other;

        return Objects.equals(processor, param.processor);
    }
}
