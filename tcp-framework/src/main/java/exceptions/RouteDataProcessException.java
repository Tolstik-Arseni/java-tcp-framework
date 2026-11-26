package exceptions;

public class RouteDataProcessException extends RuntimeException {
    public RouteDataProcessException(String message) {
        super(message);
    }
    public RouteDataProcessException(String message, Throwable cause) {
        super(message, cause);
    }

}
