import core.model.HandlerMethod;
import core.model.MatchResult;
import core.model.RouteKey;
import core.processors.StandardPathVariableProcessor;
import core.routeTree.RouteMatcher;
import core.routeTree.RouteRegistry;
import enums.RequestMethod;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertSame;

public class RouteMatcherTest {
    public void handler() { }

    @Test
    void backtracksToStringAndKeepsOnlySelectedVariables() throws Exception {
        RouteRegistry registry = new RouteRegistry();
        HandlerMethod handler = new HandlerMethod(this, getClass().getMethod("handler"), List.of());
        registry.register(new RouteKey(RequestMethod.GET, "users/{id}/deals", Map.of("id", StandardPathVariableProcessor.LONG)), handler);
        registry.register(new RouteKey(RequestMethod.GET, "users/{name}/profile", Map.of("name", StandardPathVariableProcessor.STRING)), handler);
        MatchResult result = new RouteMatcher().match(registry.getTop(), new RouteKey(RequestMethod.GET, "users/42/profile", Map.of()));
        assertSame(handler, result.handlerMethod());
        assertEquals(Map.of("name", "42"), result.params());
    }

    @Test
    void backtracksWhenRequestMethodIsMissing() throws Exception {
        RouteRegistry registry = new RouteRegistry();
        HandlerMethod handler = new HandlerMethod(this, getClass().getMethod("handler"), List.of());
        registry.register(new RouteKey(RequestMethod.POST, "users/{id}", Map.of("id", StandardPathVariableProcessor.LONG)), handler);
        registry.register(new RouteKey(RequestMethod.GET, "users/{name}", Map.of("name", StandardPathVariableProcessor.STRING)), handler);
        MatchResult result = new RouteMatcher().match(registry.getTop(), new RouteKey(RequestMethod.GET, "users/42", Map.of()));
        assertEquals(Map.of("name", "42"), result.params());
    }

    @Test
    void sharedDynamicBranchDoesNotShareNames() throws Exception {
        RouteRegistry registry = new RouteRegistry();
        HandlerMethod handler = new HandlerMethod(this, getClass().getMethod("handler"), List.of());
        registry.register(new RouteKey(RequestMethod.GET, "users/{id}/deals", Map.of("id", StandardPathVariableProcessor.LONG)), handler);
        registry.register(new RouteKey(RequestMethod.GET, "users/{userId}/profile", Map.of("userId", StandardPathVariableProcessor.LONG)), handler);
        MatchResult result = new RouteMatcher().match(registry.getTop(), new RouteKey(RequestMethod.GET, "users/42/profile", Map.of()));
        assertEquals(Map.of("userId", 42L), result.params());
        assertThrows(UnsupportedOperationException.class, () -> result.params().put("bad", "value"));
    }
}
