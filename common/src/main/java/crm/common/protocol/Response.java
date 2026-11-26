package crm.common.protocol;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
public class Response {
    private int status;
    private String message;
    private Object body;

    public Response(
            int status,
            String message,
            Object body
    ) {
        this.status = status;
        this.message = message;
        this.body = body;
    }

    public static Response notFoundResponse(Object body) {
        return new Response(404, "Not found", body == null ? ":( not info" : body);
    }

    public static Response badRequest(Object body) {
        return new Response(400, "Bad request", body == null ? ":( not info" : body);
    }
}
