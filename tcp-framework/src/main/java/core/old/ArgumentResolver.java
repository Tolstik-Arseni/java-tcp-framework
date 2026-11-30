package core.old;

import annotations.RequestBody;
import annotations.PathVariable;
import exceptions.RequestProcessException;
import protocol.RequestContext;

import java.io.IOException;
import java.lang.reflect.Method;
import java.lang.reflect.Parameter;
import java.util.Map;
import java.util.UUID;

public class ArgumentResolver {
    public Object[] resolveArguments(Method method, RequestContext ctx) {
        Parameter[] params = method.getParameters();
        Object[] args = new Object[params.length];

        try {
            for (int i = 0; i < params.length; i++) {
                Parameter p = params[i];

                if (p.isAnnotationPresent(PathVariable.class)) {
                    args[i] = resolvePathVar(p, ctx.getPathVariables());
                    continue;
                }

                if (p.isAnnotationPresent(RequestBody.class)) {
                    args[i] = resolveBody(p, ctx);
                    continue;
                }

                if (p.getType().equals(RequestContext.class)) {
                    args[i] = ctx;
                    continue;
                }

                throw new IllegalStateException(
                        "Не удалось зарезолвить параметр " + p.getName() + " у метода " + method.getName()
                );
            }
        } catch (IOException | IllegalArgumentException ex) {
            throw new RequestProcessException("Bad Request", null, 400, ex.getMessage() + " : in resolveArguments");
        } catch (IllegalStateException ex) {
            throw new RequestProcessException("Internal Server Error", null, 500,
                    ex.getMessage() + " : in resolveArguments (try to resolve unsupported var)");
        } catch (Exception ex) {
            throw new RequestProcessException("Internal Server Error", null, 500,
                    ex.getMessage() + " : in resolveArguments");
        }

        return args;
    }

    private Object resolvePathVar(Parameter p, Map<String, String> pathVars) {
        PathVariable ann = p.getAnnotation(PathVariable.class);
        String raw = pathVars.get(ann.value());

        if (raw == null)
            throw new IllegalArgumentException(
                    "Переменная пути '" + ann.value() + "' не определена"
            );

        Class<?> type = p.getType();

        if (type.equals(String.class)) return raw;
        if (type.equals(UUID.class)) return UUID.fromString(raw);
        if (type.equals(Integer.class) || type.equals(int.class)) return Integer.parseInt(raw);
        if (type.equals(Long.class) || type.equals(long.class)) return Long.parseLong(raw);
        if (type.equals(Boolean.class) || type.equals(boolean.class)) return Boolean.parseBoolean(raw);

        throw new IllegalStateException("Неподдерживаемый тип @PathVar : " + type.getName());
    }

    private Object resolveBody(Parameter p, RequestContext ctx) throws IOException {
        if (ctx.getRawBody() == null || ctx.getRawBody().isBlank())
            throw new IllegalArgumentException("Тело запроса пусто : ожидалось тело типа '" + p.getType() + "'");

        return objectMapper.readValue(
                ctx.getRawBody(),
                objectMapper.constructType(p.getParameterizedType())
        );
    }
}
