package crm.server.deal;

import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

class DealStageTest {
    @Test
    void checksEveryTransitionAgainstTheApprovedLifecycle() {
        Map<DealStage, Set<DealStage>> allowedTransitions = Map.of(
                DealStage.DISCOVERY, Set.of(DealStage.PROPOSAL, DealStage.LOST),
                DealStage.PROPOSAL, Set.of(DealStage.NEGOTIATION, DealStage.WON, DealStage.LOST),
                DealStage.NEGOTIATION, Set.of(DealStage.PROPOSAL, DealStage.WON, DealStage.LOST),
                DealStage.WON, Set.of(),
                DealStage.LOST, Set.of()
        );

        for (DealStage current : DealStage.values()) {
            for (DealStage next : DealStage.values()) {
                assertEquals(allowedTransitions.get(current).contains(next), current.allowsTransitionTo(next),
                        () -> "Неверное правило перехода " + current + " → " + next);
            }
            assertFalse(current.allowsTransitionTo(null));
        }
    }

    @Test
    void identifiesOnlyWonAndLostAsClosed() {
        for (DealStage stage : DealStage.values())
            assertEquals(stage == DealStage.WON || stage == DealStage.LOST, stage.isClosed(), stage.name());
    }
}
