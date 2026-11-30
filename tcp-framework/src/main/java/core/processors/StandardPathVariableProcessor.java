package core.processors;

import java.util.Collections;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;
import java.util.Map;

import java.util.stream.Collectors;

public enum StandardPathVariableProcessor implements PathVariableProcessor {
    INTEGER(Integer.class, int.class) {
        @Override
        public Object parse(String value) {
            return Integer.valueOf(value);
        }

        @Override
        public boolean matches(String value) {
            try {
                parse(value);
                return true;
            } catch (NumberFormatException | NullPointerException e) {
                return false;
            }
        }
    },
    LONG(Long.class, long.class) {
        @Override
        public Object parse(String value) {
            return Long.valueOf(value);
        }

        @Override
        public boolean matches(String value) {
            try {
                parse(value);
                return true;
            } catch (NumberFormatException | NullPointerException e) {
                return false;
            }
        }
    },
    DOUBLE(Double.class, double.class) {
        @Override
        public Object parse(String value) {
            return Double.valueOf(value);
        }

        @Override
        public boolean matches(String value) {
            try {
                Double parsed = Double.valueOf(value);
                return !parsed.isInfinite() || isExplicitInfinity(value);
            } catch (NumberFormatException | NullPointerException e) {
                return false;
            }
        }
    },
    FLOAT(Float.class, float.class) {
        @Override
        public Object parse(String value) {
            return Float.valueOf(value);
        }

        @Override
        public boolean matches(String value) {
            try {
                Float parsed = Float.valueOf(value);
                return !parsed.isInfinite() || isExplicitInfinity(value);
            } catch (NumberFormatException | NullPointerException e) {
                return false;
            }
        }
    },
    STRING(String.class) {
        @Override
        public Object parse(String value) {
            return value;
        }

        @Override
        public boolean matches(String value) {
            return value != null && !value.isEmpty() && !value.contains("/");
        }
    };

    private static boolean isExplicitInfinity(String value) {
        String trimmed = value.trim();
        return trimmed.equals("Infinity") || trimmed.equals("+Infinity") || trimmed.equals("-Infinity");
    }

    private final Class<?> type;
    private final Set<Class<?>> supportedTypes;

    StandardPathVariableProcessor(Class<?> type, Class<?>... aliases) {
        this.type = type;

        Set<Class<?>> types = new HashSet<>();
        types.add(type);
        Collections.addAll(types, aliases);

        this.supportedTypes = Set.copyOf(types);
    }

    public Class<?> getType() {
        return type;
    }

    private static final Map<Class<?>, StandardPathVariableProcessor>
            PROCESSORS_BY_TYPE = Arrays.stream(values())
                                        .flatMap(
                                            processor -> processor.supportedTypes.stream()
                                                                        .map(type -> Map.entry(type, processor))
                                        )
                                        .collect(Collectors.toUnmodifiableMap(
                                            Map.Entry::getKey,
                                            Map.Entry::getValue
                                        ));

    public static StandardPathVariableProcessor getIfStandard(Class<?> type) {
        return PROCESSORS_BY_TYPE.get(type);
    }

    public static boolean isStandard(Class<?> type) {
        return PROCESSORS_BY_TYPE.containsKey(type);
    }
}
