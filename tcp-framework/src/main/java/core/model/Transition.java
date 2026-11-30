package core.model;

import core.processors.PathVariableProcessor;
import exceptions.PathVariableProcessingException;
import exceptions.RequestProcessException;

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

    public TransitionResult goTo(String rawSegment) {
        TransitionResult staticFirst = getIfInStatic(rawSegment);
        return staticFirst == null ? getIfInParam(rawSegment) : staticFirst;
    }

    public Payload goTo(NodeKey key) {
        Map<NodeKey, Payload> childes = getChildesByTypeOfTransition(key);

        return childes.get(key);
    }


    private TransitionResult getIfInStatic(String rawSegment) {
        StaticKey prepareKey = new StaticKey(rawSegment);

        if (!staticChildes.containsKey(prepareKey)) return null;

        return new TransitionResult(
                null,
                Map.entry(
                        prepareKey,
                        staticChildes.get(prepareKey)
                )
        );
    }

    private TransitionResult getIfInParam(String rawSegment) {
        for (NodeKey param : paramChildes.keySet()) {
            PathVariableProcessor pathVariableProcessor = ((ParamKey) param).getProcessor();

            if (pathVariableProcessor == null)
                throw new RequestProcessException(
                        "Ошибка обработки части пути [" + rawSegment + "]",
                        new PathVariableProcessingException("Не найден обработчик на тип параметра")
                );

            if (!pathVariableProcessor.matches(rawSegment)) continue;

            return new TransitionResult(
                    pathVariableProcessor.parse(rawSegment),
                    Map.entry(
                            param,
                            paramChildes.get(param)
                    )
            );
        }

        return null;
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
