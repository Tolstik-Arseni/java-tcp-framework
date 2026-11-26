package protocol;

import core.model.QueryData;
import crm.common.protocol.RequestFrame;
import enums.RequestMethod;
import exceptions.RequestProcessException;
import lombok.Getter;

import java.util.HashMap;
import java.util.Map;

@Getter
public class RequestContext {
    private RequestMethod type;
    private String path;
    private Map<String, QueryData> queryParams;
    private String rawBody;

    public RequestContext(RequestFrame requestFrame) { parse(requestFrame); }

    public void parse(RequestFrame requestFrame) throws IllegalArgumentException {
        type = requestFrame.type();
        if (requestFrame.path() != null) {
            if (requestFrame.path().contains("?")) path = requestFrame.path().split("\\?", 2)[0].trim();
            else path = requestFrame.path().trim();
        } else path = "";

        parseQueryParams(requestFrame.query());
        rawBody = requestFrame.body() == null ? "" : requestFrame.body();
    }

    private void parseQueryParams(String query) {
        queryParams = new HashMap<>();

        if (query == null || query.isBlank()) return;

        for (String param : query.split("&+")) {
            if (param.matches("[^,=]+")) continue;

            String[] keyValue = param.trim().split("=", 2);

            if (keyValue[0].isBlank()) continue;

            queryParams.put(
                    keyValue[0].trim(),
                    keyValue.length > 1 && !keyValue[1].isBlank() ? keyValue[1].trim() : ""
            );
        }
    }

    public static RequestProcessException badReq(String message) {
        return new RequestProcessException("Bad Request", null, 400, "Пользователь допустил ошибку при вводе команды : " + message);
    }

    @Override
    public String toString() {
        return type.getMessage() + " " + path;
    }
}
