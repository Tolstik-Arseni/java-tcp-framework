package exceptions;

public class RouteDataProcessException extends FrameworkException {
    public RouteDataProcessException(String message) {
        super(message);
    }

    public RouteDataProcessException(String message, Throwable cause) {
        super(message, cause);
    }
}
