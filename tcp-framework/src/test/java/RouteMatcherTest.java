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
        HandlerMethod handler = new HandlerMethod(this, getClass().getMethod("handler"), getClass().getMethod("handler"), List.of());
        register(registry, new RouteKey(RequestMethod.GET, "users/{id}/deals", Map.of("id", StandardPathVariableProcessor.LONG)), handler);
        register(registry, new RouteKey(RequestMethod.GET, "users/{name}/profile", Map.of("name", StandardPathVariableProcessor.STRING)), handler);
        MatchResult result = new RouteMatcher().match(registry.getTop(), new RouteKey(RequestMethod.GET, "users/42/profile", Map.of()));
        assertSame(handler, result.handlerMethod());
        assertEquals(Map.of("name", "42"), result.params());
    }

    @Test
    void backtracksWhenRequestMethodIsMissing() throws Exception {
        RouteRegistry registry = new RouteRegistry();
        HandlerMethod handler = new HandlerMethod(this, getClass().getMethod("handler"), getClass().getMethod("handler"), List.of());
        register(registry, new RouteKey(RequestMethod.POST, "users/{id}", Map.of("id", StandardPathVariableProcessor.LONG)), handler);
        register(registry, new RouteKey(RequestMethod.GET, "users/{name}", Map.of("name", StandardPathVariableProcessor.STRING)), handler);
        MatchResult result = new RouteMatcher().match(registry.getTop(), new RouteKey(RequestMethod.GET, "users/42", Map.of()));
        assertEquals(Map.of("name", "42"), result.params());
    }

    @Test
    void sharedDynamicBranchDoesNotShareNames() throws Exception {
        RouteRegistry registry = new RouteRegistry();
        HandlerMethod handler = new HandlerMethod(this, getClass().getMethod("handler"), getClass().getMethod("handler"), List.of());
        register(registry, new RouteKey(RequestMethod.GET, "users/{id}/deals", Map.of("id", StandardPathVariableProcessor.LONG)), handler);
        register(registry, new RouteKey(RequestMethod.GET, "users/{userId}/profile", Map.of("userId", StandardPathVariableProcessor.LONG)), handler);
        MatchResult result = new RouteMatcher().match(registry.getTop(), new RouteKey(RequestMethod.GET, "users/42/profile", Map.of()));
        assertEquals(Map.of("userId", "42"), result.params());
        assertThrows(UnsupportedOperationException.class, () -> result.params().put("bad", "value"));
    }

    @Test
    void staticAndRegisteredSpecializedBranchesHavePriority() throws Exception {
        RouteRegistry registry = new RouteRegistry();
        HandlerMethod integer = new HandlerMethod(new Object(), getClass().getMethod("handler"), getClass().getMethod("handler"), List.of());
        HandlerMethod number = new HandlerMethod(new Object(), getClass().getMethod("handler"), getClass().getMethod("handler"), List.of());
        HandlerMethod literal = new HandlerMethod(new Object(), getClass().getMethod("handler"), getClass().getMethod("handler"), List.of());
        register(registry, new RouteKey(RequestMethod.GET, "items/{value}", Map.of("value", StandardPathVariableProcessor.INTEGER)), integer);
        register(registry, new RouteKey(RequestMethod.GET, "items/{value}", Map.of("value", StandardPathVariableProcessor.LONG)), number);
        register(registry, new RouteKey(RequestMethod.GET, "items/42", Map.of()), literal);
        RouteMatcher matcher = new RouteMatcher();
        assertSame(literal, matcher.match(registry.getTop(), new RouteKey(RequestMethod.GET, "items/42", Map.of())).handlerMethod());
        assertSame(integer, matcher.match(registry.getTop(), new RouteKey(RequestMethod.GET, "items/41", Map.of())).handlerMethod());
        assertSame(number, matcher.match(registry.getTop(), new RouteKey(RequestMethod.GET, "items/9999999999", Map.of())).handlerMethod());
        registry.freeze();
        assertThrows(IllegalStateException.class, () -> register(registry, new RouteKey(RequestMethod.GET, "other", Map.of()), literal));
    }

    @Test
    void comparesMatcherInstancesByIdentity() {
        var first = new FrameworkBehaviorTest.LowerProcessor();
        var second = new FrameworkBehaviorTest.LowerProcessor();
        var one = new core.model.ParamKey(first);
        var same = new core.model.ParamKey(first);
        var other = new core.model.ParamKey(second);
        assertEquals(one, same);
        org.junit.jupiter.api.Assertions.assertNotEquals(one, other);
    }
    private void register(RouteRegistry registry, RouteKey key, HandlerMethod handler) {
        List<core.model.PathVariableBinding> bindings = new java.util.ArrayList<>();
        String[] segments = utils.PreparePath.segments(key.path());
        for (int i = 0; i < segments.length; i++) {
            if (core.model.ParamKey.isPathVariable(segments[i]))
                bindings.add(new core.model.PathVariableBinding(i, utils.PreparePath.parameterName(segments[i])));
        }
        registry.register(new core.model.RouteDefinition(key, handler, bindings));
    }
}
