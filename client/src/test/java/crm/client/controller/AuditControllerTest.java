package crm.client.controller;

import com.fasterxml.jackson.databind.node.NullNode;
import com.fasterxml.jackson.databind.node.TextNode;
import java.util.Map;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertEquals;

class AuditControllerTest {
    @Test
    void showsNamesWhenAvailableAndDoesNotExposeIdentifiers() {
        Map<String, String> employees = Map.of("known-id", "Иван Иванов");
        assertEquals("Иван Иванов", AuditController.actorName(TextNode.valueOf("known-id"), employees));
        assertEquals("Имя недоступно", AuditController.actorName(TextNode.valueOf("unknown-id"), employees));
        assertEquals("Не указан", AuditController.actorName(NullNode.instance, employees));
    }

    @Test
    void translatesOperationsForDisplay() {
        assertEquals("Создание", AuditController.operationName("CREATE"));
        assertEquals("Изменение", AuditController.operationName("UPDATE"));
        assertEquals("Конверсия", AuditController.operationName("CONVERT"));
        assertEquals("Другое действие", AuditController.operationName("OTHER"));
    }
}
