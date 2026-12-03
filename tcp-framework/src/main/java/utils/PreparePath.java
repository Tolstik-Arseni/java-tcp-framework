package utils;

import java.util.ArrayList;
import java.util.List;

public class PreparePath {
    private PreparePath() { }

    public static String prepareRaw(String rawPath) {
        if (rawPath == null) throw new IllegalArgumentException("Путь не задан");

        String path = rawPath.replaceFirst("^/+", "");
        path = path.replaceFirst("/+$", "");

        if (path.contains("//"))
            throw new IllegalArgumentException("Пустой промежуточный сегмент пути");

        return path;
    }

    public static String concatWithPrefix(String rawPrefix, String rawPath) {
        String prefix = prepareRaw(rawPrefix);
        String path = prepareRaw(rawPath);

        if (prefix.isEmpty()) return path;
        if (path.isEmpty()) return prefix;

        return prefix + "/" + path;
    }

    public static List<String> templateSegments(String path) {
        String normalized = prepareRaw(path);
        List<String> segments = new ArrayList<>();

        for (String segment : segments(normalized)) {
            if (segment.indexOf('{') >= 0 || segment.indexOf('}') >= 0)
                validateParameterSegment(segment);
            else
                validateStaticSegment(segment);

            segments.add(segment);
        }

        return List.copyOf(segments);
    }

    public static String requestPath(String path) {
        String normalized = prepareRaw(path);

        for (String segment : segments(normalized))
            validateName(segment);

        return normalized;
    }

    public static String[] segments(String normalizedPath) {
        return normalizedPath.isEmpty() ? new String[0] : normalizedPath.split("/", -1);
    }

    public static String parameterName(String segment) {
        return segment.substring(1, segment.length() - 1);
    }

    private static void validateStaticSegment(String segment) {
        validateName(segment);
        if (segment.indexOf('{') >= 0 || segment.indexOf('}') >= 0)
            throw new IllegalArgumentException("Недопустимый сегмент пути: " + segment);
    }

    private static void validateParameterSegment(String segment) {
        if (!segment.startsWith("{") || !segment.endsWith("}"))
            throw new IllegalArgumentException("Некорректный параметр пути: " + segment);

        String name = parameterName(segment);
        validateName(name);
        if (name.indexOf('{') >= 0 || name.indexOf('}') >= 0)
            throw new IllegalArgumentException("Некорректный параметр пути: " + segment);
    }

    private static void validateName(String name) {
        if (name.isEmpty() || name.codePoints().anyMatch(value -> Character.isWhitespace(value) || Character.isSpaceChar(value)))
            throw new IllegalArgumentException("Пустое имя сегмента или пробел в имени: " + name);
    }
}
