import com.fasterxml.jackson.databind.ObjectMapper;
import enums.RequestMethod;
import org.junit.jupiter.api.Test;
import protocol.RequestFrame;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class RequestMetadataTest {
    private final ObjectMapper mapper = new ObjectMapper();

    @Test
    void acceptsLegacyRequestsAndExposesImmutableMetadata() throws Exception {
        RequestFrame legacy = mapper.readValue("{\"method\":\"GET\",\"path\":\"/items\"}", RequestFrame.class);
        assertEquals(Map.of(), legacy.metadata());

        RequestFrame request = mapper.readValue("""
                {"method":"POST","path":"/items","metadata":{"requestId":"abc"}}
                """, RequestFrame.class);
        assertEquals("abc", request.metadata().get("requestId"));
        assertThrows(UnsupportedOperationException.class, () -> request.metadata().put("x", "y"));
        assertEquals(RequestMethod.POST, mapper.readValue(mapper.writeValueAsString(request), RequestFrame.class).method());
    }

    @Test
    void clientProtocolCarriesSameMetadataToFramework() throws Exception {
        var clientRequest = new crm.common.protocol.RequestFrame("POST", "/items", "{}", "token",
                Map.of("requestId", "7b4e14d3-077f-4e50-bd48-818ed477c029"));
        RequestFrame serverRequest = mapper.readValue(mapper.writeValueAsString(clientRequest), RequestFrame.class);
        assertEquals(RequestMethod.POST, serverRequest.method());
        assertEquals(clientRequest.metadata(), serverRequest.metadata());
        assertEquals(clientRequest.body(), serverRequest.body());
    }
}
