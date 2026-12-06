package crm.server.deal;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.junit.jupiter.api.Assertions.assertEquals;

class DealStageParameterizedTest {
    @ParameterizedTest
    @CsvSource({
            "DISCOVERY, PROPOSAL, true",
            "DISCOVERY, WON, false",
            "PROPOSAL, NEGOTIATION, true",
            "PROPOSAL, WON, true",
            "NEGOTIATION, PROPOSAL, true",
            "NEGOTIATION, LOST, true",
            "WON, PROPOSAL, false",
            "LOST, DISCOVERY, false"
    })
    void checksAllowedAndForbiddenTransitions(
            DealStage current,
            DealStage next,
            boolean expected) {
        boolean actual = current.allowsTransitionTo(next);
        assertEquals(expected, actual);
    }
}
