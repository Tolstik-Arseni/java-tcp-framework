package core.model;

import java.util.Map;
import java.util.HashMap;

// в будущем рассмотреть : добавить рефлексию с использованием ChildType

public class Transition {
    private final Map<NodeKey, Payload> staticChildes = new HashMap<>();
    private final Map<NodeKey, Payload> paramChildes = new HashMap<>();

    public Payload putNode(NodeKey key, Payload payload) {
        Map<NodeKey, Payload> childes = getChildesByTypeOfTransition(key);

        return childes.put(
                key,
                payload
        );
    }

    public Payload goToStatic(String rawSegment) {
        return staticChildes.get(
                new StaticKey(rawSegment)
        );
    }

    public Payload goTo(NodeKey key) {
        Map<NodeKey, Payload> childes = getChildesByTypeOfTransition(key);

        return childes.get(key);
    }

    private Map<NodeKey, Payload> getChildesByTypeOfTransition(NodeKey key) {
        Map<NodeKey, Payload> childes = null;

        if (key instanceof StaticKey staticKey)
            childes = staticChildes;

        if (key instanceof ParamKey paramKey)
            childes = paramChildes;

        return childes;
    }
}
