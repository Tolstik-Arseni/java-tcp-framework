package core.model;

import core.processors.StandardPathVariableProcessor;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class Transition {
    private final Map<NodeKey, Payload> staticChildes = new HashMap<>();
    private final Map<NodeKey, Payload> paramChildes = new LinkedHashMap<>();
    private boolean frozen;

    public Payload putNode(NodeKey key, Payload payload) {
        if (frozen) throw new IllegalStateException("Регистрация маршрутов завершена");

        return getChildesByTypeOfTransition(key).put(key, payload);
    }

    public Payload goTo(NodeKey key) {
        return getChildesByTypeOfTransition(key).get(key);
    }

    public List<Map.Entry<NodeKey, Payload>> candidates(String segment) {
        List<Map.Entry<NodeKey, Payload>> result = new ArrayList<>();
        StaticKey staticKey = new StaticKey(segment);
        Payload staticPayload = staticChildes.get(staticKey);

        if (staticPayload != null)
            result.add(Map.entry(staticKey, staticPayload));

        for (Map.Entry<NodeKey, Payload> entry : paramChildes.entrySet()) {
            ParamKey key = (ParamKey) entry.getKey();

            if (key.getMatcher() != StandardPathVariableProcessor.STRING && key.getMatcher().matches(segment))
                result.add(Map.entry(entry.getKey(), entry.getValue()));
        }

        for (Map.Entry<NodeKey, Payload> entry : paramChildes.entrySet()) {
            ParamKey key = (ParamKey) entry.getKey();

            if (key.getMatcher() == StandardPathVariableProcessor.STRING && key.getMatcher().matches(segment))
                result.add(Map.entry(entry.getKey(), entry.getValue()));
        }

        return result;
    }

    public void freeze() {
        if (frozen) return;

        frozen = true;

        staticChildes.values().forEach(Payload::freeze);
        paramChildes.values().forEach(Payload::freeze);
    }

    private Map<NodeKey, Payload> getChildesByTypeOfTransition(NodeKey key) {
        if (key instanceof StaticKey) return staticChildes;
        if (key instanceof ParamKey) return paramChildes;

        throw new IllegalArgumentException("Неизвестный тип ключа перехода");
    }
}
