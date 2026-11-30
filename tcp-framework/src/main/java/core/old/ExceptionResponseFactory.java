package core.old;

import DTO.InfoErrorResponse;
import exceptions.RequestProcessException;
import network.Response;

public class ExceptionResponseFactory {
    public Response fromException(RequestProcessException ex) {
        return new Response(
                ex.getCode(),
                ex.getMessage(),
                new InfoErrorResponse(
                        ex.getDescription(),
                        ex.getDetailedInfo()
                )
        );
    }
}