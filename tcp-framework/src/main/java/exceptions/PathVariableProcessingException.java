package exceptions;

public class PathVariableProcessingException extends RuntimeException {
    public PathVariableProcessingException(String message) {
        super(message);
    }

    public PathVariableProcessingException(String message, Throwable cause) {
        super(message, cause);
    }
}
