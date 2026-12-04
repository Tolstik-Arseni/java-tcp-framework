package crm.server.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import crm.common.dto.deal.DealView;
import org.junit.jupiter.api.Test;
import org.openapitools.jackson.nullable.JsonNullable;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class JacksonConfigTest {
    private final ObjectMapper mapper = new FrameworkConfig().objectMapper();

    public static class PatchBody {
        public JsonNullable<String> value = JsonNullable.undefined();
    }

    @Test
    void distinguishesMissingNullAndValue() throws Exception {
        PatchBody missing = mapper.readValue("{}", PatchBody.class);
        PatchBody explicitNull = mapper.readValue("{\"value\":null}", PatchBody.class);
        PatchBody present = mapper.readValue("{\"value\":\"текст\"}", PatchBody.class);

        assertFalse(missing.value.isPresent());
        assertTrue(explicitNull.value.isPresent());
        assertNull(explicitNull.value.get());
        assertEquals("текст", present.value.get());
        assertFalse(mapper.readTree(mapper.writeValueAsString(missing)).has("value"));
        assertTrue(mapper.readTree(mapper.writeValueAsString(explicitNull)).get("value").isNull());
    }

    @Test
    void roundTripsDealDatesAndOptionalLinks() throws Exception {
        DealView view = DealView.builder().id(UUID.randomUUID()).customerId(UUID.randomUUID())
                .ownerId(UUID.randomUUID()).title("Проект").stage("WON")
                .plannedClose(LocalDate.of(2026, 12, 3)).closedAt(Instant.parse("2026-12-03T12:00:00Z"))
                .items(List.of()).build();

        String json = mapper.writeValueAsString(view);
        assertEquals("2026-12-03", mapper.readTree(json).get("plannedClose").textValue());
        assertEquals(view, mapper.readValue(json, DealView.class));
    }
}
