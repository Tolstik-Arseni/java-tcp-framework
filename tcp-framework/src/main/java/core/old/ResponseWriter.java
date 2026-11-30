package core.old;

import com.fasterxml.jackson.core.JsonProcessingException;
import exceptions.RequestProcessException;
import network.Response;

import static main.ServerConfig.objectMapper;

public class ResponseWriter {
    public String write(Response response) {
        try {
            return objectMapper.writeValueAsString(response);
        } catch (JsonProcessingException e) {
            throw new RequestProcessException(
                    "Internal Server Error",
                    e,
                    500,
                    "Не удалось сериализовать response"
            );
        }
    }
}
