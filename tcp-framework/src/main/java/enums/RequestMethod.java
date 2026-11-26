package enums;

public enum RequestMethod {
    GET ("GET"),
    POST ("POST"),
    PATCH ("PATCH"),
    PUT ("PUT"),
    DELETE ("DELETE");

    RequestMethod(String value) { this.value = value; }

    private final String value;

    public static RequestMethod getTypeByString(String value) {
        for (RequestMethod method : RequestMethod.values())
            if (value.equalsIgnoreCase(method.value)) return method;

        return null;
    }
}
