package exceptions;

import lombok.Getter;

import java.util.ArrayList;
import java.util.List;

@Getter
public class RequestProcessException extends FrameworkException {
    private final Integer code;
    private String description;

    public RequestProcessException(String message, Throwable cause) {
        this(message, cause, 503, "Internal framework error");
    }

    public RequestProcessException(
            String message,
            Throwable cause,
            Integer code,
            String description
    ) {
        super(message, cause);
        this.code = code;
        this.description = description;
    }

    public void addSource(String value) {
        description += " : source=" + value;
    }


    public String getDetailedInfo() {
        String lineSeparator = System.lineSeparator();
        StringBuilder detailedInfo = new StringBuilder();

        detailedInfo.append("RequestProcessException {")
                .append(lineSeparator)
                .append("  code=").append(getCode()).append(",")
                .append(lineSeparator)
                .append("  message=").append(getMessage()).append(",")
                .append(lineSeparator)
                .append("  description=").append(getDescription())
                .append(lineSeparator)
                .append("}");

        if (getCause() == null)
            return detailedInfo.toString();


        List<Throwable> causes = new ArrayList<>();
        Throwable curCause = getCause();
        while (curCause != null) {
            causes.add(curCause);
            curCause = curCause.getCause();
        }

        detailedInfo.append(lineSeparator).append("Causes : ");

        for (int i = causes.size() - 1, depth = 1; i >= 0; i--, depth++) {
            Throwable cause = causes.get(i);

            detailedInfo.append(lineSeparator)
                    .append("  ")
                    .append(depth)
                    .append(") ")
                    .append(cause.getClass().getName())
                    .append(": ")
                    .append(cause.getMessage() == null ? "<no message>" : cause.getMessage());
        }

        return detailedInfo.toString();
    }

    public static RequestProcessException notFound(String message) {
        return new RequestProcessException(message, null, 404, "Not foud resource");
    }

    @Override
    public String toString() {
        return String.format(
                "main info : %n%n\tcode=%d%n\tmessage=%s%n\tdescription=%s%n",
                getCode(), getMessage(), getDescription());
    }
}
