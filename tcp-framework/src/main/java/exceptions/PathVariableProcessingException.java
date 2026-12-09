package exceptions;

public class PathVariableProcessingException extends FrameworkException {
    public PathVariableProcessingException(String message) {
        super(message);
    }

    public PathVariableProcessingException(String message, Throwable cause) {
        super(message, cause);
    }
}
