package core;

import com.fasterxml.jackson.databind.ObjectMapper;
import config.FrameworkBuilder;
import core.interfaces.ExceptionMapper;
import core.interfaces.Middleware;
import core.interfaces.MiddlewareChain;
import core.model.MatchResult;
import core.model.RouteKey;
import core.routeTree.RouteMatcher;
import core.routeTree.RouteRegistry;
import crm.common.protocol.Response;
import exceptions.RequestProcessException;
import protocol.RequestContext;
import protocol.RequestFrame;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class Framework implements AutoCloseable {
    private final int port;
    private final RouteRegistry routes;
    private final List<Middleware> middleware;
    private final List<ExceptionMapper> exceptionMappers;
    private final ObjectMapper objectMapper;
    private final ExecutorService workers = Executors.newCachedThreadPool();
    private ServerSocket server;

    public Framework(int port, RouteRegistry routes, List<Middleware> middleware, List<ExceptionMapper> exceptionMappers, ObjectMapper objectMapper) {
        this.port = port;
        this.routes = routes;
        this.middleware = List.copyOf(middleware);
        this.exceptionMappers = List.copyOf(exceptionMappers);
        this.objectMapper = objectMapper;
    }

    public static FrameworkBuilder builder() { return new FrameworkBuilder(); }

    public Response handle(RequestFrame request) {
        try {
            String path = request.path() == null ? "" : request.path().split("\\?", 2)[0].trim();
            MatchResult match = new RouteMatcher().match(routes.getTop(), new RouteKey(request.method(), path, Map.of()));
            RequestContext context = new RequestContext(request, match);
            return proceed(context, 0);
        } catch (Throwable exception) {
            for (ExceptionMapper mapper : exceptionMappers)
                if (mapper.supports(exception)) return mapper.map(exception);
            if (exception instanceof RequestProcessException error)
                return new Response(error.getCode(), error.getMessage(), error.getDescription());
            return new Response(500, "Internal Server Error", null);
        }
    }

    private Response proceed(RequestContext context, int index) throws Throwable {
        if (index == middleware.size()) return new RequestDispatcher().dispatch(context);
        MiddlewareChain chain = next -> {
            try { return proceed(next, index + 1); }
            catch (Throwable exception) { return Framework.<RuntimeException, Response>rethrow(exception); }
        };
        return middleware.get(index).handle(context, chain);
    }

    @SuppressWarnings("unchecked")
    private static <E extends Throwable, T> T rethrow(Throwable exception) throws E { throw (E) exception; }

    public void start() throws java.io.IOException {
        server = new ServerSocket(port, 50, java.net.InetAddress.getLoopbackAddress());
        while (!server.isClosed()) {
            try {
                Socket socket = server.accept();
                workers.execute(() -> serve(socket));
            } catch (java.net.SocketException e) {
                if (!server.isClosed()) throw e;
            }
        }
    }

    private void serve(Socket socket) {
        try (socket;
             BufferedReader reader = new BufferedReader(new InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8));
             BufferedWriter writer = new BufferedWriter(new OutputStreamWriter(socket.getOutputStream(), StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) {
                Response response;
                try { response = handle(objectMapper.readValue(line, RequestFrame.class)); }
                catch (Exception e) { response = new Response(400, "Bad Request", null); }
                writer.write(objectMapper.writeValueAsString(response));
                writer.newLine();
                writer.flush();
            }
        } catch (java.io.IOException ignored) { }
    }

    @Override
    public void close() throws java.io.IOException {
        if (server != null) server.close();
        workers.shutdown();
    }
}
