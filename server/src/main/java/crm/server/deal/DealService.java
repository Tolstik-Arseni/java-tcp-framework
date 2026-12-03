package crm.server.deal;

import crm.common.dto.deal.DealItemView;
import crm.common.dto.deal.DealSummary;
import crm.common.dto.deal.DealView;
import crm.server.auth.User;
import crm.server.auth.UserRepository;
import crm.server.auth.UserRole;
import crm.server.customer.ContactPerson;
import crm.server.customer.ContactPersonRepository;
import crm.server.interaction.InteractionOutcome;
import crm.server.interaction.InteractionRepository;
import crm.server.notification.Notification;
import crm.server.notification.NotificationRepository;
import crm.server.persistence.AuditLog;
import crm.server.persistence.AuditLogRepository;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.authentication.AuthenticationCredentialsNotFoundException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import java.util.Objects;

@Service
public class DealService {
    private final DealRepository deals;
    private final DealItemRepository items;
    private final ServiceOfferingService offerings;
    private final InteractionRepository interactions;
    private final UserRepository users;
    private final AuditLogRepository audit;
    private final NotificationRepository notifications;
    private final ContactPersonRepository contacts;

    public DealService(DealRepository deals, DealItemRepository items, ServiceOfferingService offerings,
                       InteractionRepository interactions, UserRepository users, AuditLogRepository audit,
                       NotificationRepository notifications, ContactPersonRepository contacts) {
        this.deals = deals;
        this.items = items;
        this.offerings = offerings;
        this.interactions = interactions;
        this.users = users;
        this.audit = audit;
        this.notifications = notifications;
        this.contacts = contacts;
    }

    @Transactional(readOnly = true)
    public DealView getDeal(UUID dealId) {
        User actor = currentUser();

        Deal deal = deals.findById(dealId).orElseThrow(() -> new IllegalArgumentException("Сделка не найдена"));

        checkReadAccess(deal, actor);

        List<DealItem> proposal = items.findAllByIdDealIdAndDeletedFalseOrderByIdPositionNo(dealId);

        List<DealItemView> itemViews = proposal.stream().map(item -> DealItemView.builder()
                .positionNo(item.getId().getPositionNo())
                .serviceId(item.getService().getId())
                .serviceName(item.getService().getName())
                .quantity(item.getQuantity())
                .agreedPrice(item.getAgreedPrice())
                .amount(item.getAmount())
                .version(item.getVersion())
                .build()).toList();

        return DealView.builder()
                .id(deal.getId())
                .customerId(deal.getCustomer().getId())
                .ownerId(deal.getOwner().getId())
                .leadId(deal.getLead() == null ? null : deal.getLead().getId())
                .contactId(deal.getContact() == null ? null : deal.getContact().getId())
                .title(deal.getTitle())
                .stage(deal.getStage().name())
                .plannedClose(deal.getPlannedClose())
                .closedAt(deal.getClosedAt())
                .finalAmount(deal.getFinalAmount())
                .lossReason(deal.getLossReason())
                .version(deal.getVersion())
                .proposalAmount(deal.calculateTotal(proposal))
                .items(itemViews)
                .build();
    }

    @Transactional(readOnly = true)
    public List<DealSummary> getMyActiveDeals() {
        User actor = currentUser();

        if (actor.getRole() != UserRole.MANAGER && actor.getRole() != UserRole.TEAM_LEAD)
            throw new AccessDeniedException("Недостаточно прав для просмотра своих сделок");

        return deals.findActiveByOwnerId(actor.getId()).stream().map(deal -> DealSummary.builder()
                .id(deal.getId())
                .customerId(deal.getCustomer().getId())
                .title(deal.getTitle())
                .stage(deal.getStage().name())
                .plannedClose(deal.getPlannedClose())
                .version(deal.getVersion())
                .build()).toList();
    }

    @Transactional
    public void addItem(UUID dealId, long expectedVersion, UUID serviceId, BigDecimal quantity) {
        User actor = currentUser();

        Deal deal = itemChangeDeal(dealId, expectedVersion, actor);

        int position = Math.addExact(items.findLastPositionNo(dealId), 1);

        ServiceOffering service = offerings.getAvailableForDeal(serviceId);

        items.save(new DealItem(deal, position, service, quantity));
    }

    @Transactional
    public void reviseItem(UUID dealId, long expectedVersion, int position, BigDecimal quantity,
                           BigDecimal agreedPrice, String priceChangeReason) {
        User actor = currentUser();
        Deal deal = itemChangeDeal(dealId, expectedVersion, actor);
        DealItem item = items.findByIdAndDeletedFalse(new DealItemId(dealId, position))
                .orElseThrow(() -> new IllegalArgumentException("Позиция сделки не найдена"));
        BigDecimal oldQuantity = item.getQuantity();
        BigDecimal oldPrice = item.getAgreedPrice();
        item.revise(quantity, agreedPrice, priceChangeReason);

        Instant now = Instant.now();
        if (oldQuantity.compareTo(quantity) != 0)
            logChange(actor, deal, now, "item." + position + ".quantity", oldQuantity.toPlainString(), quantity.toPlainString());
        if (oldPrice.compareTo(agreedPrice) != 0) {
            logChange(actor, deal, now, "item." + position + ".agreedPrice", oldPrice.toPlainString(), agreedPrice.toPlainString());
            logChange(actor, deal, now, "item." + position + ".priceChangeReason", null, priceChangeReason);
        }
    }

    @Transactional
    public BigDecimal removeItem(UUID dealId, long expectedVersion, int position) {
        User actor = currentUser();
        Deal deal = itemChangeDeal(dealId, expectedVersion, actor);
        DealItem item = items.findByIdAndDeletedFalse(new DealItemId(dealId, position))
                .orElseThrow(() -> new IllegalArgumentException("Позиция сделки не найдена или уже удалена"));
        item.markDeleted();
        logChange(actor, deal, Instant.now(), "item." + position + ".deleted", "false", "true");
        List<DealItem> proposal = items.findAllByIdDealIdAndDeletedFalseOrderByIdPositionNo(dealId);
        return deal.calculateTotal(proposal);
    }

    @Transactional
    public void reassign(UUID dealId, long expectedVersion, UUID newOwnerId) {
        User actor = currentUser();
        if (actor.getRole() != UserRole.TEAM_LEAD)
            throw new AccessDeniedException("Переназначать сделки может только руководитель");
        Deal deal = deals.findById(dealId).orElseThrow(() -> new IllegalArgumentException("Сделка не найдена"));
        checkVersion(deal, expectedVersion);
        if (deal.getStage().isClosed()) throw new IllegalStateException("Нельзя переназначить закрытую сделку");
        User newOwner = users.findById(newOwnerId).orElseThrow(() -> new IllegalArgumentException("Менеджер не найден"));
        UUID oldOwnerId = deal.getOwner().getId();
        if (oldOwnerId.equals(newOwnerId)) return;
        deal.assignOwner(newOwner);

        Instant now = Instant.now();
        logChange(actor, deal, now, "ownerId", oldOwnerId.toString(), newOwnerId.toString());
        notifications.save(new Notification(newOwner, UUID.randomUUID(), "DEAL_TRANSFERRED", "Вам передана сделка", now));
    }

    @Transactional
    public void updateDetails(UUID dealId, long expectedVersion, String title, UUID contactId, LocalDate plannedClose) {
        User actor = currentUser();
        Deal deal = deals.findById(dealId).orElseThrow(() -> new IllegalArgumentException("Сделка не найдена"));
        checkAccess(deal, actor);
        checkVersion(deal, expectedVersion);
        ContactPerson contact = contactId == null ? null : contacts.findByIdAndCustomerId(contactId, deal.getCustomer().getId())
                .orElseThrow(() -> new IllegalArgumentException("Контактное лицо не найдено у выбранного клиента"));
        String oldTitle = deal.getTitle();
        UUID oldContact = deal.getContact() == null ? null : deal.getContact().getId();
        LocalDate oldDate = deal.getPlannedClose();
        deal.updateDetails(title, contact, plannedClose);

        Instant now = Instant.now();
        if (!Objects.equals(oldTitle, title)) logChange(actor, deal, now, "title", oldTitle, title);
        if (!Objects.equals(oldContact, contactId)) logChange(actor, deal, now, "contactId", asString(oldContact), asString(contactId));
        if (!Objects.equals(oldDate, plannedClose)) logChange(actor, deal, now, "plannedClose", asString(oldDate), asString(plannedClose));
    }

    @Transactional
    public void changeStage(UUID dealId, long expectedVersion, DealStage nextStage, String reason) {
        User actor = currentUser();
        Deal deal = deals.findById(dealId).orElseThrow(() -> new IllegalArgumentException("Сделка не найдена"));
        checkAccess(deal, actor);
        checkVersion(deal, expectedVersion);
        DealStage current = deal.getStage();
        if (nextStage == null || !current.allowsTransitionTo(nextStage))
            throw new IllegalStateException("Переход сделки из " + current + " в " + nextStage + " недопустим");

        List<DealItem> proposal = items.findAllByIdDealIdAndDeletedFalseOrderByIdPositionNo(dealId);
        BigDecimal total = deal.calculateTotal(proposal);
        if (nextStage == DealStage.PROPOSAL || nextStage == DealStage.WON) {
            if (proposal.isEmpty() || total.signum() <= 0)
                throw new IllegalStateException("Для перехода необходимо предложение с положительной стоимостью");
        }
        if (nextStage == DealStage.NEGOTIATION) {
            requireOutcome(dealId, InteractionOutcome.PROPOSAL_PRESENTED, "Не зафиксировано представление предложения заказчику");
            requireOutcome(dealId, InteractionOutcome.NEGOTIATION_STARTED, "Не зафиксировано начало согласования условий");
        }
        if (nextStage == DealStage.WON) {
            if (deal.getCustomer() == null || deal.getContact() == null || deal.getOwner() == null)
                throw new IllegalStateException("Для завершения необходимы клиент, контактное лицо и ответственный менеджер");
            requireOutcome(dealId, InteractionOutcome.PROPOSAL_PRESENTED, "Не зафиксировано представление предложения заказчику");
            requireOutcome(dealId, InteractionOutcome.CLIENT_ACCEPTED_TERMS, "Не зафиксировано согласие заказчика");
        }
        if (nextStage == DealStage.NEGOTIATION || nextStage == DealStage.WON)
            throw new IllegalStateException("Проверка актуальности подтверждений предложения ещё не настроена");
        if ((nextStage == DealStage.LOST || current == DealStage.NEGOTIATION && nextStage == DealStage.PROPOSAL)
                && (reason == null || reason.isBlank()))
            throw new IllegalArgumentException("Укажите причину изменения этапа сделки");

        Instant now = Instant.now();
        deal.changeStage(nextStage, total, reason, now);
        logChange(actor, deal, now, "stage", current.name(), nextStage.name());
        if (reason != null && !reason.isBlank())
            logChange(actor, deal, now, "stageChangeReason", null, reason);
        if (nextStage == DealStage.WON || nextStage == DealStage.LOST) {
            UUID eventId = UUID.randomUUID();
            String message = nextStage == DealStage.WON ? "Сделка успешно завершена" : "Сделка завершена отказом";
            for (User manager : users.findAllByRoleAndActiveTrue(UserRole.TEAM_LEAD))
                notifications.save(new Notification(manager, eventId, "DEAL_" + nextStage.name(), message, now));
        }
    }

    private Deal itemChangeDeal(UUID id, long expectedVersion, User actor) {
        Deal deal = deals.findForItemChange(id).orElseThrow(() -> new IllegalArgumentException("Сделка не найдена"));
        checkAccess(deal, actor);
        checkVersion(deal, expectedVersion);

        if (deal.getStage().isClosed())
            throw new IllegalStateException("Нельзя изменить состав закрытой сделки");
        return deal;
    }

    private User currentUser() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();

        if (authentication == null || !authentication.isAuthenticated() || authentication instanceof AnonymousAuthenticationToken)
            throw new AuthenticationCredentialsNotFoundException("Требуется вход в систему");

        User user = users.findByLogin(authentication.getName())
                .orElseThrow(() -> new AccessDeniedException("Учётная запись не найдена"));

        if (!user.isActive()) throw new AccessDeniedException("Учётная запись заблокирована");

        return user;
    }

    private void checkAccess(Deal deal, User actor) {
        boolean ownDeal = actor.getId().equals(deal.getOwner().getId());

        if (actor.getRole() != UserRole.TEAM_LEAD && !(actor.getRole() == UserRole.MANAGER && ownDeal))
            throw new AccessDeniedException("Недостаточно прав для изменения сделки");
    }

    private void checkReadAccess(Deal deal, User actor) {
        if (actor.getRole() == UserRole.ADMIN) return;

        checkAccess(deal, actor);
    }

    private void checkVersion(Deal deal, long expectedVersion) {
        if (deal.getVersion() != expectedVersion)
            throw new IllegalStateException("Сделка была изменена другим сотрудником; обновите данные");
    }

    private void requireOutcome(UUID dealId, InteractionOutcome outcome, String message) {
        if (!interactions.existsByDealIdAndOutcome(dealId, outcome)) throw new IllegalStateException(message);
    }

    private void logChange(User actor, Deal deal, Instant now, String attribute, String oldValue, String newValue) {
        audit.save(new AuditLog(actor, "Deal", deal.getId(), "UPDATE", now, attribute, oldValue, newValue));
    }

    private String asString(Object value) {
        return value == null ? null : value.toString();
    }
}
