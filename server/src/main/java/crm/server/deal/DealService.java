package crm.server.deal;

import crm.common.dto.deal.DealItemView;
import crm.common.dto.deal.DealSummary;
import crm.common.dto.deal.DealView;
import crm.server.auth.CurrentUserProvider;
import crm.server.auth.User;
import crm.server.auth.UserRepository;
import crm.server.auth.UserRole;
import crm.server.customer.ContactPerson;
import crm.server.customer.ContactPersonRepository;
import crm.server.deal.mapper.DealMapper;
import crm.server.interaction.InteractionOutcome;
import crm.server.interaction.InteractionRepository;
import crm.server.notification.Notification;
import crm.server.notification.NotificationRepository;
import crm.server.persistence.AuditLog;
import crm.server.persistence.AuditLogRepository;
import org.springframework.security.access.AccessDeniedException;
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
    private final DealMapper dealMapper;
    private final CurrentUserProvider currentUserProvider;

    public DealService(DealRepository deals, DealItemRepository items, ServiceOfferingService offerings,
                       InteractionRepository interactions, UserRepository users, AuditLogRepository audit,
                       NotificationRepository notifications, ContactPersonRepository contacts, DealMapper dealMapper,
                       CurrentUserProvider currentUserProvider) {
        this.deals = deals;
        this.items = items;
        this.offerings = offerings;
        this.interactions = interactions;
        this.users = users;
        this.audit = audit;
        this.notifications = notifications;
        this.contacts = contacts;
        this.dealMapper = dealMapper;
        this.currentUserProvider = currentUserProvider;
    }

    @Transactional(readOnly = true)
    public DealView getDeal(UUID dealId) {
        User actor = currentUserProvider.currentUser();

        Deal deal = deals.findById(dealId).orElseThrow(() -> new IllegalArgumentException("Сделка не найдена"));

        checkReadAccess(deal, actor);

        List<DealItem> proposal = items.findAllByIdDealIdAndDeletedFalseOrderByIdPositionNo(dealId);

        List<DealItemView> itemViews = proposal.stream()
                .map(item -> dealMapper.toItemView(item, item.getAmount()))
                .toList();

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
                .proposalRevision(deal.getProposalRevision())
                .proposalAmount(deal.calculateTotal(proposal))
                .items(itemViews)
                .build();
    }

    @Transactional(readOnly = true)
    public List<DealSummary> getMyDeals() {
        User actor = currentUserProvider.currentUser();
        if (actor.getRole() != UserRole.MANAGER && actor.getRole() != UserRole.TEAM_LEAD)
            throw new AccessDeniedException("Недостаточно прав для просмотра сделок");
        return dealMapper.toSummaries(deals.findAllByOwnerId(actor.getId()));
    }

    @Transactional(readOnly = true)
    public List<DealSummary> getDepartmentDeals() {
        User actor = currentUserProvider.currentUser();
        if (actor.getRole() != UserRole.TEAM_LEAD && actor.getRole() != UserRole.ADMIN)
            throw new AccessDeniedException("Просмотр сделок отдела доступен руководителю");
        return dealMapper.toSummaries(deals.findAllForDepartment());
    }

    @Transactional(readOnly = true)
    public List<DealSummary> getMyActiveDeals() {
        User actor = currentUserProvider.currentUser();

        if (actor.getRole() != UserRole.MANAGER && actor.getRole() != UserRole.TEAM_LEAD)
            throw new AccessDeniedException("Недостаточно прав для просмотра своих сделок");

        return dealMapper.toSummaries(deals.findActiveByOwnerId(actor.getId()));
    }

    @Transactional
    public void addItem(UUID dealId, long expectedVersion, UUID serviceId, BigDecimal quantity) {
        addItem(dealId, expectedVersion, serviceId, quantity, null);
    }

    @Transactional
    public void addItem(UUID dealId, long expectedVersion, UUID serviceId, BigDecimal quantity, String reason) {
        User actor = currentUserProvider.currentUser();

        Deal deal = itemChangeDeal(dealId, expectedVersion, actor);

        int position = Math.addExact(items.findLastPositionNo(dealId), 1);

        ServiceOffering service = offerings.getAvailableForDeal(serviceId);

        requireProposalChangeReason(deal, reason);
        DealItem item = new DealItem(deal, position, service, quantity);
        items.save(item);
        checkProposalAfterChange(deal, items.findAllByIdDealIdAndDeletedFalseOrderByIdPositionNo(dealId));
        Instant now = Instant.now();
        logChange(actor, deal, now, "item." + position + ".added", null, serviceId.toString());
        logChange(actor, deal, now, "item." + position + ".quantity", null, quantity.toPlainString());
        logChange(actor, deal, now, "item." + position + ".agreedPrice", null, item.getAgreedPrice().toPlainString());
        advanceProposal(deal, actor, reason, now);
    }

    @Transactional
    public void reviseItem(UUID dealId, long expectedVersion, int position, BigDecimal quantity,
                           BigDecimal agreedPrice, String priceChangeReason) {
        reviseItem(dealId, expectedVersion, position, quantity, agreedPrice, priceChangeReason, null);
    }

    @Transactional
    public void reviseItem(UUID dealId, long expectedVersion, int position, BigDecimal quantity,
                           BigDecimal agreedPrice, String priceChangeReason, String reason) {
        reviseItem(dealId, expectedVersion, position, quantity, agreedPrice, priceChangeReason, reason, null);
    }

    @Transactional
    public void reviseItem(UUID dealId, long expectedVersion, int position, BigDecimal quantity,
                           BigDecimal agreedPrice, String priceChangeReason, String reason, UUID serviceId) {
        User actor = currentUserProvider.currentUser();
        Deal deal = itemChangeDeal(dealId, expectedVersion, actor);
        DealItem item = items.findByIdAndDeletedFalse(new DealItemId(dealId, position))
                .orElseThrow(() -> new IllegalArgumentException("Позиция сделки не найдена"));
        BigDecimal oldQuantity = item.getQuantity();
        BigDecimal oldPrice = item.getAgreedPrice();
        UUID oldServiceId = item.getService().getId();
        boolean serviceChanged = serviceId != null && !serviceId.equals(oldServiceId);
        boolean changed = serviceChanged || oldQuantity.compareTo(quantity) != 0 || oldPrice.compareTo(agreedPrice) != 0;
        if (changed) requireProposalChangeReason(deal, reason);
        item.revise(quantity, agreedPrice, priceChangeReason);
        if (serviceChanged) item.changeService(offerings.getAvailableForDeal(serviceId));

        if (!changed) return;
        checkProposalAfterChange(deal, items.findAllByIdDealIdAndDeletedFalseOrderByIdPositionNo(dealId));

        Instant now = Instant.now();
        if (serviceChanged) logChange(actor, deal, now, "item." + position + ".serviceId", oldServiceId.toString(), serviceId.toString());
        if (oldQuantity.compareTo(quantity) != 0)
            logChange(actor, deal, now, "item." + position + ".quantity", oldQuantity.toPlainString(), quantity.toPlainString());
        if (oldPrice.compareTo(agreedPrice) != 0) {
            logChange(actor, deal, now, "item." + position + ".agreedPrice", oldPrice.toPlainString(), agreedPrice.toPlainString());
            logChange(actor, deal, now, "item." + position + ".priceChangeReason", null, priceChangeReason);
        }
        advanceProposal(deal, actor, reason, now);
    }

    @Transactional
    public BigDecimal removeItem(UUID dealId, long expectedVersion, int position) {
        return removeItem(dealId, expectedVersion, position, null);
    }

    @Transactional
    public BigDecimal removeItem(UUID dealId, long expectedVersion, int position, String reason) {
        User actor = currentUserProvider.currentUser();
        Deal deal = itemChangeDeal(dealId, expectedVersion, actor);
        DealItem item = items.findByIdAndDeletedFalse(new DealItemId(dealId, position))
                .orElseThrow(() -> new IllegalArgumentException("Позиция сделки не найдена или уже удалена"));
        requireProposalChangeReason(deal, reason);
        item.markDeleted();
        logChange(actor, deal, Instant.now(), "item." + position + ".deleted", "false", "true");
        List<DealItem> proposal = items.findAllByIdDealIdAndDeletedFalseOrderByIdPositionNo(dealId);
        checkProposalAfterChange(deal, proposal);
        advanceProposal(deal, actor, reason, Instant.now());
        return deal.calculateTotal(proposal);
    }

    @Transactional
    public void reassign(UUID dealId, long expectedVersion, UUID newOwnerId) {
        User actor = currentUserProvider.currentUser();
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
        User actor = currentUserProvider.currentUser();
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
    public void changeStage(UUID dealId, long expectedVersion, Long expectedProposalRevision, DealStage nextStage, String reason) {
        User actor = currentUserProvider.currentUser();
        Deal deal = deals.findForItemChange(dealId).orElseThrow(() -> new IllegalArgumentException("Сделка не найдена"));
        checkAccess(deal, actor);
        checkVersion(deal, expectedVersion);
        if (expectedProposalRevision == null || expectedProposalRevision != deal.getProposalRevision())
            throw new IllegalStateException("Редакция предложения изменилась; обновите данные");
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
            requireOutcome(deal, InteractionOutcome.PROPOSAL_PRESENTED, "Не зафиксировано представление предложения заказчику");
            requireOutcome(deal, InteractionOutcome.NEGOTIATION_STARTED, "Не зафиксировано начало согласования условий");
        }
        if (nextStage == DealStage.WON) {
            if (deal.getCustomer() == null || deal.getContact() == null || deal.getOwner() == null)
                throw new IllegalStateException("Для завершения необходимы клиент, контактное лицо и ответственный менеджер");
            requireOutcome(deal, InteractionOutcome.PROPOSAL_PRESENTED, "Не зафиксировано представление предложения заказчику");
            requireOutcome(deal, InteractionOutcome.CLIENT_ACCEPTED_TERMS, "Не зафиксировано согласие заказчика");
        }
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

    private void requireOutcome(Deal deal, InteractionOutcome outcome, String message) {
        if (!interactions.existsByDealIdAndOutcomeAndProposalRevision(deal.getId(), outcome, deal.getProposalRevision()))
            throw new IllegalStateException(message);
    }

    private void requireProposalChangeReason(Deal deal, String reason) {
        if (deal.getStage() == DealStage.NEGOTIATION && (reason == null || reason.isBlank()))
            throw new IllegalArgumentException("Укажите причину изменения предложения во время согласования");
    }

    private void checkProposalAfterChange(Deal deal, List<DealItem> proposal) {
        BigDecimal total = deal.calculateTotal(proposal);
        if ((deal.getStage() == DealStage.PROPOSAL || deal.getStage() == DealStage.NEGOTIATION)
                && (proposal.isEmpty() || total.signum() <= 0))
            throw new IllegalStateException("Предложение должно содержать позиции с положительной стоимостью");
    }

    private void advanceProposal(Deal deal, User actor, String reason, Instant now) {
        long oldRevision = deal.getProposalRevision();
        deal.advanceProposalRevision();
        logChange(actor, deal, now, "proposalRevision", Long.toString(oldRevision), Long.toString(deal.getProposalRevision()));
        if (reason != null && !reason.isBlank()) logChange(actor, deal, now, "proposalChangeReason", null, reason);
        if (deal.getStage() == DealStage.NEGOTIATION) {
            deal.changeStage(DealStage.PROPOSAL, null, reason, now);
            logChange(actor, deal, now, "stage", DealStage.NEGOTIATION.name(), DealStage.PROPOSAL.name());
        }
    }

    private void logChange(User actor, Deal deal, Instant now, String attribute, String oldValue, String newValue) {
        audit.save(new AuditLog(actor, "Deal", deal.getId(), "UPDATE", now, attribute, oldValue, newValue));
    }

    private String asString(Object value) {
        return value == null ? null : value.toString();
    }
}
