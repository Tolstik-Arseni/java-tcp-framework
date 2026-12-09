package crm.server.idempotency;

import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import core.interfaces.MiddlewareChain;
import crm.common.protocol.Response;
import crm.server.auth.CurrentUserProvider;
import crm.server.auth.User;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.interceptor.TransactionAspectSupport;
import protocol.RequestContext;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.util.HexFormat;
import java.util.List;
import java.util.UUID;

@Service
public class IdempotencyService {
    private final ProcessedRequestRepository requests;
    private final CurrentUserProvider currentUserProvider;
    private final ObjectMapper objectMapper;
    private final List<ReplayAccessVerifier> accessVerifiers;
    private final PasswordEncoder passwordEncoder;

    public IdempotencyService(ProcessedRequestRepository requests, CurrentUserProvider currentUserProvider,
                              ObjectMapper objectMapper, List<ReplayAccessVerifier> accessVerifiers, PasswordEncoder passwordEncoder) {
        this.requests = requests;
        this.currentUserProvider = currentUserProvider;
        this.objectMapper = objectMapper;
        this.accessVerifiers = List.copyOf(accessVerifiers);
        this.passwordEncoder = passwordEncoder;
    }

    @Transactional
    public Response execute(RequestContext context, MiddlewareChain chain) {
        UUID requestId = parseRequestId(context.getRequestFrame().metadata().get("requestId"));
        User actor = currentUserProvider.currentUser();
        var method = context.getMatchResult().handlerMethod().sourceMethod();
        String command = method.getDeclaringClass().getSimpleName() + "." + method.getName();
        String fingerprint = fingerprint(context);

        if (requests.claim(requestId, actor.getId(), command, passwordEncoder.encode(fingerprint), Instant.now()) == 0) {
            ProcessedRequest previous = requests.findById(requestId)
                    .orElseThrow(() -> new IllegalStateException("Результат команды недоступен"));

            if (!actor.getId().equals(previous.getUserId()) || !command.equals(previous.getCommand())
                    || !passwordEncoder.matches(fingerprint, previous.getRequestHash()))
                throw new IllegalStateException("Идентификатор команды уже использован для другого запроса");

            Response response = deserialize(previous.getResponse());

            List<ReplayAccessVerifier> applicable = accessVerifiers.stream()
                    .filter(verifier -> verifier.supports(method.getDeclaringClass()))
                    .toList();

            if (applicable.size() != 1) throw new AccessDeniedException("Невозможно проверить доступ к результату команды");

            applicable.getFirst().verify(context, response, actor);

            return response;
        }

        Response response = chain.proceed(context);

        if (response == null || response.getStatus() < 200 || response.getStatus() >= 300) {
            TransactionAspectSupport.currentTransactionStatus().setRollbackOnly();

            return response;
        }

        try {
            String saved = objectMapper.writeValueAsString(response);

            if (requests.storeResponse(requestId, saved) != 1) throw new IllegalStateException("Результат команды не сохранён");

            return response;
        } catch (com.fasterxml.jackson.core.JsonProcessingException e) {
            throw new RuntimeException("Не удалось сериализовать результат команды", e);
        }
    }

    private Response deserialize(String json) {
        if (json == null) throw new IllegalStateException("Результат команды недоступен");

        try {
            return objectMapper.readerFor(Response.class).with(DeserializationFeature.USE_BIG_DECIMAL_FOR_FLOATS).readValue(json);
        } catch (java.io.IOException e) {
            throw new RuntimeException("Не удалось прочитать результат команды", e);
        }
    }

    private UUID parseRequestId(String value) {
        try {
            UUID id = UUID.fromString(value);
            if (!id.toString().equalsIgnoreCase(value)) throw new IllegalArgumentException();

            return id;
        } catch (IllegalArgumentException | NullPointerException e) {
            throw new IllegalArgumentException("Для изменяющей команды требуется корректный metadata.requestId");
        }
    }

    private String fingerprint(RequestContext context) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");

            add(digest, context.getRequestFrame().method().name());
            add(digest, context.getRequestFrame().path());
            add(digest, context.getRequestFrame().body());

            return HexFormat.of().formatHex(digest.digest());
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("Алгоритм SHA-256 недоступен", e);
        }
    }

    private void add(MessageDigest digest, String value) {
        if (value == null) {
            digest.update(ByteBuffer.allocate(Integer.BYTES).putInt(-1).array());
            return;
        }

        byte[] bytes = value.getBytes(StandardCharsets.UTF_8);

        digest.update(ByteBuffer.allocate(Integer.BYTES).putInt(bytes.length).array());
        digest.update(bytes);
    }
}
