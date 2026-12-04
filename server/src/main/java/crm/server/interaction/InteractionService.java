package crm.server.interaction;

import crm.common.dto.interaction.CreateDealInteractionRequest;
import crm.common.dto.interaction.InteractionView;
import crm.common.dto.interaction.CreateCustomerInteractionRequest;
import crm.server.auth.CurrentUserProvider;
import crm.server.auth.User;
import crm.server.auth.UserRole;
import crm.server.deal.Deal;
import crm.server.deal.DealRepository;
import crm.server.customer.Customer;
import crm.server.customer.CustomerRepository;
import crm.server.interaction.mapper.InteractionMapper;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
public class InteractionService {
    private final InteractionRepository interactions;
    private final DealRepository deals;
    private final CurrentUserProvider currentUserProvider;
    private final InteractionMapper mapper;
    private final CustomerRepository customers;

    public InteractionService(InteractionRepository interactions, DealRepository deals,
                              CurrentUserProvider currentUserProvider, InteractionMapper mapper, CustomerRepository customers) {
        this.interactions = interactions;
        this.deals = deals;
        this.currentUserProvider = currentUserProvider;
        this.mapper = mapper;
        this.customers = customers;
    }

    @Transactional
    public InteractionView recordCustomerInteraction(UUID customerId, CreateCustomerInteractionRequest request) {
        User actor = currentUserProvider.currentUser();
        Customer customer = requireCustomer(customerId, actor, true);
        if (request == null || request.type() == null || request.occurredAt() == null
                || request.description() == null || request.description().isBlank())
            throw new IllegalArgumentException("Укажите тип, дату и описание взаимодействия");
        Interaction interaction = Interaction.builder().author(actor).customer(customer)
                .type(InteractionType.valueOf(request.type())).outcome(InteractionOutcome.OTHER)
                .occurredAt(request.occurredAt()).description(request.description()).result(request.result()).build();
        return mapper.toView(interactions.save(interaction));
    }

    @Transactional(readOnly = true)
    public List<InteractionView> getCustomerHistory(UUID customerId) {
        requireCustomer(customerId, currentUserProvider.currentUser(), false);
        return mapper.toViews(interactions.findAllByCustomerIdOrderByOccurredAtDesc(customerId));
    }

    private Customer requireCustomer(UUID id, User actor, boolean modifying) {
        Customer customer = (modifying ? customers.findForCommercialChange(id) : customers.findById(id))
                .orElseThrow(() -> new IllegalArgumentException("Клиент не найден"));
        boolean manager = actor.getRole() == UserRole.MANAGER && (actor.getId().equals(customer.getOwner().getId())
                || !modifying && deals.existsByCustomerIdAndOwnerId(id, actor.getId()));
        if (!manager && actor.getRole() != UserRole.TEAM_LEAD && !(!modifying && actor.getRole() == UserRole.ADMIN))
            throw new AccessDeniedException("Недостаточно прав для работы с историей клиента");
        if (modifying && customer.isArchived()) throw new IllegalStateException("Клиент находится в архиве");
        return customer;
    }

    @Transactional
    public InteractionView recordDealInteraction(UUID dealId, CreateDealInteractionRequest request) {
        User actor = currentUserProvider.currentUser();
        Deal deal = requireDeal(dealId, actor, true);
        if (request == null || request.type() == null || request.outcome() == null
                || request.occurredAt() == null || request.description() == null || request.description().isBlank())
            throw new IllegalArgumentException("Укажите тип, результат, дату и описание взаимодействия");

        InteractionOutcome outcome = InteractionOutcome.valueOf(request.outcome());
        boolean confirmation = outcome == InteractionOutcome.PROPOSAL_PRESENTED
                || outcome == InteractionOutcome.NEGOTIATION_STARTED || outcome == InteractionOutcome.CLIENT_ACCEPTED_TERMS;
        Long revision = null;
        if (confirmation) {
            if (deal.getStage().isClosed()) throw new IllegalStateException("Сделка закрыта");
            if (request.expectedProposalRevision() == null || request.expectedProposalRevision() != deal.getProposalRevision())
                throw new IllegalStateException("Редакция предложения изменилась; обновите данные");
            revision = deal.getProposalRevision();
            if (outcome != InteractionOutcome.PROPOSAL_PRESENTED
                    && !interactions.existsByDealIdAndOutcomeAndProposalRevisionAndOccurredAtLessThanEqual(
                            dealId, InteractionOutcome.PROPOSAL_PRESENTED, revision, request.occurredAt()))
                throw new IllegalStateException("Предложение этой редакции ещё не представлено заказчику");
        }

        Interaction interaction = Interaction.builder().author(actor).deal(deal)
                .type(InteractionType.valueOf(request.type())).outcome(outcome).proposalRevision(revision)
                .occurredAt(request.occurredAt()).description(request.description()).result(request.result()).build();
        return mapper.toView(interactions.save(interaction));
    }

    @Transactional(readOnly = true)
    public List<InteractionView> getDealHistory(UUID dealId) {
        User actor = currentUserProvider.currentUser();
        requireDeal(dealId, actor, false);
        return mapper.toViews(interactions.findAllByDealIdOrderByOccurredAtDesc(dealId));
    }

    private Deal requireDeal(UUID dealId, User actor, boolean modifying) {
        Deal deal = (modifying ? deals.findForItemChange(dealId) : deals.findById(dealId))
                .orElseThrow(() -> new IllegalArgumentException("Сделка не найдена"));
        boolean owner = actor.getId().equals(deal.getOwner().getId());
        boolean allowed = actor.getRole() == UserRole.TEAM_LEAD || actor.getRole() == UserRole.MANAGER && owner
                || !modifying && actor.getRole() == UserRole.ADMIN;
        if (!allowed) throw new AccessDeniedException("Недостаточно прав для работы с историей сделки");

        return deal;
    }
}
