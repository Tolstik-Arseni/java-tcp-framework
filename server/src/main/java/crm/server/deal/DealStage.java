package crm.server.deal;

public enum DealStage implements DealStageTransitionStrategy {
    DISCOVERY {
        @Override
        public boolean allowsTransitionTo(DealStage nextStage) {
            return nextStage == PROPOSAL || nextStage == LOST;
        }
    },
    PROPOSAL {
        @Override
        public boolean allowsTransitionTo(DealStage nextStage) {
            return nextStage == NEGOTIATION || nextStage == WON || nextStage == LOST;
        }
    },
    NEGOTIATION {
        @Override
        public boolean allowsTransitionTo(DealStage nextStage) {
            return nextStage == PROPOSAL || nextStage == WON || nextStage == LOST;
        }
    },
    WON {
        @Override
        public boolean allowsTransitionTo(DealStage nextStage) {
            return false;
        }
    },
    LOST {
        @Override
        public boolean allowsTransitionTo(DealStage nextStage) {
            return false;
        }
    };

    public boolean isClosed() {
        return this == WON || this == LOST;
    }
}
