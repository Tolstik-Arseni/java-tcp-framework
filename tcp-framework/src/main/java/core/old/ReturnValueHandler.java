package core.old;

import network.Response;

public class ReturnValueHandler {
    public Response handle(Object result) {
        if (result == null)
            return new Response(204, "No Content", null);

        if (result instanceof Response readyResponse)
            return readyResponse;

        return new Response(200, "OK", result);
    }
}