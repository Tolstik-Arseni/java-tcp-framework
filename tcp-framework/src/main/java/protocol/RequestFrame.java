package protocol;

import enums.RequestMethod;

public record RequestFrame(
        RequestMethod method,
        String path,
        String body,
        String token
) { }
