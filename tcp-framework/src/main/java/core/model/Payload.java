package core.model;

import enums.RequestMethod;

import java.util.Collections;
import java.util.EnumMap;
import java.util.Map;

public class Payload {
    private final Map<RequestMethod, RouteDefinition> endPoints;
    private final Map<RequestMethod, RouteDefinition> readOnlyEndPoints;
    private final Transition transition;
    private boolean frozen;

    public Payload(Map<RequestMethod, RouteDefinition> endPoints, Transition transition) {
        this.endPoints = new EnumMap<>(RequestMethod.class);

        this.endPoints.putAll(endPoints);

        this.readOnlyEndPoints = Collections.unmodifiableMap(this.endPoints);

        this.transition = transition;
    }

    public Map<RequestMethod, RouteDefinition> endPoints() { return readOnlyEndPoints; }

    public Transition transition() { return transition; }

    public void addEndpoint(RequestMethod method, RouteDefinition route) {
        if (frozen) throw new IllegalStateException("Регистрация маршрутов завершена");

        endPoints.put(method, route);
    }

    public void freeze() {
        if (frozen) return;

        frozen = true;

        transition.freeze();
    }
}
