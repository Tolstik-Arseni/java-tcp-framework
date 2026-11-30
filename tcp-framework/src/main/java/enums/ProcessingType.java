package enums;

import annotations.ProcessedBy;

public enum ProcessingType {
    PRIMITIVE {
        @Override
        public String isValid(ProcessedBy annotation) {
            if(annotation != null)
                return "Для типа ProcessingType.PRIMITIVE указать класс-процессор запрещено";

            return "";
        }
    },
    PROCESSOR {
        @Override
        public String isValid(ProcessedBy annotation) {
            if(annotation == null)
                return "Для типа ProcessingType.PARSER необходимо указать класс-процессор";

            return "";
        }
    };

    public String isValid(ProcessedBy annotation) {
        return "";
    };
}
