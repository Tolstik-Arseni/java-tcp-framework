package crm.server.deal;

public interface DealStageTransitionStrategy {
    // Проверяет только допустимость направления; условия перехода проверяются в сервисе.
    boolean allowsTransitionTo(DealStage nextStage);
}
