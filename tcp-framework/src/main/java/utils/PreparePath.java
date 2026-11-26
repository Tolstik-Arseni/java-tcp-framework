package utils;

public class PreparePath {
    private PreparePath() {}

    public static String prepareRaw(
            String rawPath
    ) {
        return rawPath.trim().replaceFirst("^/+", "");
    }

    public static String concatWithPrefix(
            String rawPrefix,
            String rawPath
    ) {
        String prefix = prepareRaw(rawPrefix);

        if (prefix.isBlank()) return prepareRaw(rawPath);

        String sep = "";

        if (!prefix.endsWith("/"))
            sep += "/";

        return prefix + sep + prepareRaw(rawPath);
    }
}
