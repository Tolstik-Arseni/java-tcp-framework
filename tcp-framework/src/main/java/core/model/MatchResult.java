package core.model;

import lombok.Getter;

import java.util.HashMap;
import java.util.Map;

@Getter
public class MatchResult {
    private final Map<String, Object> params = new HashMap<>();
    private HandlerMethod handlerMethod;

    public void setHandler(HandlerMethod handlerMethod) { this.handlerMethod = handlerMethod; }
}
