package core;

import com.fasterxml.jackson.core.JsonProcessingException;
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
import utils.PreparePath;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class Framework implements AutoCloseable {
    private static final java.util.logging.Logger LOGGER = java.util.logging.Logger.getLogger(Framework.class.getName());

    private final int port;
    private final RouteRegistry routes;
    private final List<Middleware> middleware;
    private final List<ExceptionMapper> exceptionMappers;
    private final ObjectMapper objectMapper;
    private final ExecutorService workers = Executors.newCachedThreadPool();
    private final Set<Socket> connections = ConcurrentHashMap.newKeySet();
    private volatile ServerSocket server;
    private volatile boolean closed;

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
            if (request == null || request.method() == null || request.path() == null)
                throw new RequestProcessException("Bad Request", null, 400, "Не указан метод или путь запроса");

            String path;
            try {
                path = PreparePath.requestPath(request.path().split("\\?", 2)[0]);
            } catch (IllegalArgumentException e) {
                throw new RequestProcessException("Bad Request", e, 400, "Некорректный путь запроса");
            }

            MatchResult match = new RouteMatcher().match(routes.getTop(), new RouteKey(request.method(), path, Map.of()));

            RequestContext context = new RequestContext(request, match, path);

            return proceed(context, 0);
        } catch (Exception exception) {
            for (ExceptionMapper mapper : exceptionMappers)
                if (mapper.supports(exception)) return mapper.map(exception);

            if (exception instanceof RequestProcessException error)
                return error.getCode() >= 500
                        ? new Response(error.getCode(), "Internal Server Error", null)
                        : new Response(error.getCode(), error.getMessage(), error.getDescription());

            return new Response(500, "Internal Server Error", null);
        }
    }

    private Response proceed(RequestContext context, int index) throws Exception {
        if (index == middleware.size()) return new RequestDispatcher().dispatch(context);

        MiddlewareChain chain = next -> {
            try { return proceed(next, index + 1); }
            catch (Exception exception) { return Framework.<RuntimeException, Response>rethrow(exception); }
        };

        return middleware.get(index).handle(context, chain);
    }

    @SuppressWarnings("unchecked")
    private static <E extends Throwable, T> T rethrow(Throwable exception) throws E { throw (E) exception; }

    public void start() throws java.io.IOException {
        synchronized (this) {
            if (closed || server != null) throw new IllegalStateException("Сервер уже запущен или закрыт");
            server = new ServerSocket(port, 50, java.net.InetAddress.getLoopbackAddress());
        }

        while (!server.isClosed()) {
            try {
                Socket socket = server.accept();
                connections.add(socket);

                if (closed) {
                    connections.remove(socket);
                    socket.close();
                    break;
                }

                try {
                    workers.execute(() -> serve(socket));
                } catch (java.util.concurrent.RejectedExecutionException e) {
                    connections.remove(socket);

                    socket.close();
                    if (!closed) throw e;
                }
            } catch (java.net.SocketException e) {
                if (!server.isClosed()) throw e;
            }
        }
    }

    private void serve(Socket socket) {
        try (socket;
             BufferedReader reader = new BufferedReader(new InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8));
             BufferedWriter writer = new BufferedWriter(new OutputStreamWriter(socket.getOutputStream(), StandardCharsets.UTF_8))
        ) {
            String line;
            while ((line = reader.readLine()) != null) {
                Response response;

                try {
                    RequestFrame request = objectMapper.readValue(line, RequestFrame.class);
                    response = handle(request);
                } catch (JsonProcessingException e) {
                    response = new Response(400, "Bad Request", null);
                }

                writer.write(objectMapper.writeValueAsString(response));
                writer.newLine();
                writer.flush();
            }
        } catch (java.io.IOException e) {
            if (!closed) LOGGER.log(java.util.logging.Level.FINE, "Ошибка TCP-соединения", e);
        } finally {
            connections.remove(socket);
        }
    }

    @Override
    public synchronized void close() throws java.io.IOException {
        if (closed) return;

        closed = true;
        java.io.IOException failure = null;

        try {
            if (server != null) server.close();
        } catch (java.io.IOException e) {
            failure = e;
        }

        for (Socket connection : connections) {
            try {
                connection.close();
            } catch (java.io.IOException e) {
                if (failure == null) failure = e;
                else failure.addSuppressed(e);
            }
        }

        workers.shutdown();

        if (failure != null) throw failure;
    }
}
