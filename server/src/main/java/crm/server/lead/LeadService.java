package crm.server.lead;

import crm.common.dto.lead.ConvertLeadRequest;
import crm.common.dto.lead.ConvertLeadResult;
import crm.common.dto.lead.CustomerMatchView;
import crm.common.dto.lead.CreateLeadRequest;
import crm.common.dto.lead.LeadMatchesView;
import crm.common.dto.lead.LeadView;
import crm.common.dto.lead.RecordLeadContactRequest;
import crm.server.auth.CurrentUserProvider;
import crm.server.auth.User;
import crm.server.auth.UserRole;
import crm.server.auth.UserRepository;
import crm.server.customer.ContactPerson;
import crm.server.customer.ContactPersonRepository;
import crm.server.customer.Customer;
import crm.server.customer.CustomerRepository;
import crm.server.deal.Deal;
import crm.server.deal.DealRepository;
import crm.server.lead.mapper.LeadMapper;
import crm.server.persistence.AuditLog;
import crm.server.persistence.AuditLogRepository;
import crm.server.interaction.Interaction;
import crm.server.interaction.InteractionType;
import crm.server.interaction.InteractionOutcome;
import crm.server.interaction.InteractionRepository;
import crm.server.notification.Notification;
import crm.server.notification.NotificationRepository;
import crm.server.task.TaskService;
import crm.server.interaction.mapper.InteractionMapper;
import crm.common.dto.interaction.InteractionView;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

@Service
public class LeadService {
    private final LeadRepository leads;
    private final CustomerRepository customers;
    private final ContactPersonRepository contacts;
    private final DealRepository deals;
    private final AuditLogRepository audit;
    private final CurrentUserProvider currentUserProvider;
    private final LeadMapper mapper;
    private final UserRepository users;
    private final InteractionRepository interactions;
    private final NotificationRepository notifications;
    private final TaskService taskService;
    private final InteractionMapper interactionMapper;

    public LeadService(LeadRepository leads, CustomerRepository customers, ContactPersonRepository contacts,
                       DealRepository deals, AuditLogRepository audit, CurrentUserProvider currentUserProvider,
                       LeadMapper mapper, UserRepository users, InteractionRepository interactions,
                       NotificationRepository notifications, TaskService taskService, InteractionMapper interactionMapper) {
        this.leads = leads;
        this.customers = customers;
        this.contacts = contacts;
        this.deals = deals;
        this.audit = audit;
        this.currentUserProvider = currentUserProvider;
        this.mapper = mapper;
        this.users = users;
        this.interactions = interactions;
        this.notifications = notifications;
        this.taskService = taskService;
        this.interactionMapper = interactionMapper;
    }

    @Transactional(readOnly = true)
    public List<InteractionView> history(UUID id) {
        get(id);
        return interactionMapper.toViews(interactions.findAllByLeadIdOrderByOccurredAtDesc(id));
    }

    @Transactional(readOnly = true)
    public LeadMatchesView findRegistrationMatches(CreateLeadRequest request) {
        requireCommercialActor();
        Lead probe = newLead(request, null, Instant.now());
        return registrationMatches(probe);
    }

    @Transactional
    public LeadView create(CreateLeadRequest request) {
        User actor = requireCommercialActor();
        Instant now = Instant.now();
        User owner = actor.getRole() == UserRole.MANAGER ? actor : null;
        Lead lead = newLead(request, owner, now);
        LeadMatchesView matches = registrationMatches(lead);
        if ((!matches.leads().isEmpty() || !matches.customers().isEmpty()) && !request.confirmDespiteMatches())
            throw new IllegalStateException("Найдены возможные совпадения: проверьте их и подтвердите создание обращения");
        leads.save(lead);
        audit.save(new AuditLog(actor, "Lead", lead.getId(), "CREATE", now, "status", null, "NEW"));
        if (owner != null) {
            taskService.assignFirstContact(lead, actor, owner, now, true);
            notifications.save(new Notification(owner, UUID.randomUUID(), "LEAD_ASSIGNED", "Вам назначено обращение", now));
        }
        return mapper.toView(lead);
    }

    @Transactional(readOnly = true)
    public List<LeadView> listMine() {
        return mapper.toViews(leads.findAllByOwnerId(requireCommercialActor().getId()));
    }

    @Transactional(readOnly = true)
    public LeadView get(UUID id) {
        User actor = currentUserProvider.currentUser();
        Lead lead = actor.getRole() == UserRole.ADMIN
                ? leads.findById(id).orElseThrow(() -> new IllegalArgumentException("Обращение не найдено"))
                : requireLead(id, actor);
        return mapper.toView(lead);
    }

    @Transactional(readOnly = true)
    public List<LeadView> listAll() {
        User actor = currentUserProvider.currentUser();
        if (actor.getRole() != UserRole.TEAM_LEAD && actor.getRole() != UserRole.ADMIN)
            throw new AccessDeniedException("Просмотр обращений отдела доступен руководителю");
        return mapper.toViews(leads.findAll());
    }

    @Transactional(readOnly = true)
    public List<LeadView> listUnassigned() {
        User actor = requireCommercialActor();
        if (actor.getRole() != UserRole.TEAM_LEAD) throw new AccessDeniedException("Доступно руководителю");
        return mapper.toViews(leads.findAllByOwnerIsNull());
    }

    @Transactional
    public void assign(UUID id, long expectedVersion, UUID managerId, String reason) {
        User actor = requireCommercialActor();
        if (actor.getRole() != UserRole.TEAM_LEAD) throw new AccessDeniedException("Назначать менеджера может руководитель");
        Lead lead = leads.findById(id).orElseThrow(() -> new IllegalArgumentException("Обращение не найдено"));
        checkLeadVersion(lead, expectedVersion);
        if ("CONVERTED".equals(lead.getStatus()) || "DISQUALIFIED".equals(lead.getStatus()))
            throw new IllegalStateException("Нельзя назначить менеджера завершённому обращению");
        User manager = users.findById(managerId).orElseThrow(() -> new IllegalArgumentException("Менеджер не найден"));
        if (!manager.isActive() || manager.getRole() != UserRole.MANAGER)
            throw new IllegalArgumentException("Ответственным должен быть активный менеджер");
        UUID oldId = lead.getOwner() == null ? null : lead.getOwner().getId();
        if (managerId.equals(oldId)) return;
        if (oldId != null && (reason == null || reason.isBlank()))
            throw new IllegalArgumentException("Укажите причину переназначения");
        Instant now = Instant.now();
        lead.assignOwner(manager);
        taskService.assignFirstContact(lead, actor, manager, now, oldId == null);
        notifications.save(new Notification(manager, UUID.randomUUID(), "LEAD_ASSIGNED", "Вам назначено обращение", now));
        audit.save(new AuditLog(actor, "Lead", id, "UPDATE", now, "ownerId", oldId == null ? null : oldId.toString(), managerId.toString()));
        if (oldId != null) audit.save(new AuditLog(actor, "Lead", id, "UPDATE", now, "assignmentReason", null, reason));
    }

    @Transactional
    public void recordContact(UUID id, RecordLeadContactRequest request) {
        User actor = currentUserProvider.currentUser();
        Lead lead = requireLead(id, actor, true);
        checkLeadVersion(lead, request.expectedVersion());
        if (!"NEW".equals(lead.getStatus()) && !"CONTACTED".equals(lead.getStatus()))
            throw new IllegalStateException("Нельзя зарегистрировать контакт в текущем состоянии обращения");
        InteractionOutcome outcome = request.contactEstablished() ? InteractionOutcome.CONTACT_ESTABLISHED : InteractionOutcome.OTHER;
        interactions.save(Interaction.builder().author(actor).lead(lead).type(InteractionType.valueOf(request.type()))
                .outcome(outcome).occurredAt(request.occurredAt()).description(request.description()).result(request.result()).build());
        if (request.contactEstablished() && "NEW".equals(lead.getStatus())) {
            lead.changeStatus("CONTACTED");
            audit.save(new AuditLog(actor, "Lead", id, "UPDATE", Instant.now(), "status", "NEW", "CONTACTED"));
        }
    }

    @Transactional
    public void changeStatus(UUID id, long expectedVersion, String next, String reason,
                             boolean needConfirmed, boolean interestConfirmed) {
        User actor = currentUserProvider.currentUser();
        Lead lead = requireLead(id, actor);
        checkLeadVersion(lead, expectedVersion);
        String old = lead.getStatus();
        if ("QUALIFIED".equals(next)) {
            if (!"CONTACTED".equals(old) || !needConfirmed || !interestConfirmed || lead.getOwner() == null
                    || !lead.getOwner().isActive() || lead.getOwner().getRole() != UserRole.MANAGER
                    || !interactions.existsByLeadIdAndOutcome(id, InteractionOutcome.CONTACT_ESTABLISHED)
                    || (lead.getPhone() == null || lead.getPhone().isBlank()) && (lead.getEmail() == null || lead.getEmail().isBlank()))
                throw new IllegalStateException("Не выполнены условия квалификации обращения");
        } else if ("DISQUALIFIED".equals(next)) {
            if (!List.of("NEW", "CONTACTED", "QUALIFIED").contains(old) || reason == null || reason.isBlank())
                throw new IllegalArgumentException("Укажите причину отклонения активного обращения");
        } else if ("NEW".equals(next) || "CONTACTED".equals(next)) {
            if (!"DISQUALIFIED".equals(old) || actor.getRole() != UserRole.TEAM_LEAD || reason == null || reason.isBlank())
                throw new IllegalStateException("Возврат обращения в работу доступен руководителю с указанием причины");
            if ("CONTACTED".equals(next) && !interactions.existsByLeadIdAndOutcome(id, InteractionOutcome.CONTACT_ESTABLISHED))
                throw new IllegalStateException("Установленный контакт не зафиксирован");
        } else throw new IllegalStateException("Недопустимый переход обращения");
        lead.changeStatus(next);
        Instant now = Instant.now();
        audit.save(new AuditLog(actor, "Lead", id, "UPDATE", now, "status", old, next));
        if (reason != null && !reason.isBlank()) audit.save(new AuditLog(actor, "Lead", id, "UPDATE", now, "statusReason", null, reason));
    }

    private void checkLeadVersion(Lead lead, long version) {
        if (lead.getVersion() != version) throw new IllegalStateException("Обращение изменилось; обновите данные");
    }

    private User requireCommercialActor() {
        User actor = currentUserProvider.currentUser();
        if (actor.getRole() != UserRole.MANAGER && actor.getRole() != UserRole.TEAM_LEAD)
            throw new AccessDeniedException("Недостаточно прав для работы с обращениями");
        return actor;
    }

    private Lead newLead(CreateLeadRequest request, User owner, Instant now) {
        if (request == null || request.organizationName() == null || request.organizationName().isBlank()
                || request.organizationName().length() > 200 || request.contactName() == null || request.contactName().isBlank()
                || request.contactName().length() > 160 || request.source() == null || request.source().isBlank()
                || request.source().length() > 32 || request.need() == null || request.need().isBlank()
                || request.email() != null && request.email().length() > 254
                || request.phone() != null && request.phone().length() > 32
                || (request.email() == null || request.email().isBlank()) && (request.phone() == null || request.phone().isBlank()))
            throw new IllegalArgumentException("Укажите организацию, контактные данные, источник и потребность");
        return new Lead(owner, request.organizationName(), request.contactName(), request.phone(), request.email(), request.source(), request.need(), now);
    }

    private LeadMatchesView registrationMatches(Lead lead) {
        String email = normalize(lead.getEmail());
        String phone = lead.getPhone() == null ? "" : lead.getPhone().replaceAll("[^0-9]", "");
        int at = email == null ? -1 : email.lastIndexOf('@');
        String domain = at >= 0 && at < email.length() - 1 ? email.substring(at + 1) : "";
        return new LeadMatchesView(mapper.toLeadMatches(leads.findPossibleDuplicates(normalize(lead.getOrganizationName()),
                email == null ? "" : email, domain, phone)), mapper.toCustomerMatches(findMatches(lead)));
    }

    @Transactional(readOnly = true)
    public List<CustomerMatchView> findConversionCandidates(UUID leadId) {
        User actor = currentUserProvider.currentUser();
        Lead lead = requireLead(leadId, actor);
        return mapper.toCustomerMatches(findMatches(lead));
    }

    @Transactional
    public ConvertLeadResult convert(UUID leadId, ConvertLeadRequest request) {
        User actor = currentUserProvider.currentUser();
        Lead lead = requireLead(leadId, actor);
        if (request == null || request.expectedVersion() == null || request.expectedVersion() != lead.getVersion())
            throw new IllegalStateException("Обращение было изменено другим сотрудником; обновите данные");
        if (!"QUALIFIED".equals(lead.getStatus()) || lead.getConvertedCustomer() != null || lead.getConvertedDeal() != null)
            throw new IllegalStateException("Конверсия возможна только для квалифицированного обращения");
        if (lead.getOwner() == null || !lead.getOwner().isActive() || lead.getOwner().getRole() != UserRole.MANAGER)
            throw new IllegalStateException("Для конверсии необходим активный ответственный менеджер");
        if (request.dealTitle() == null || request.dealTitle().isBlank() || request.dealTitle().length() > 200)
            throw new IllegalArgumentException("Укажите название сделки длиной до 200 символов");

        List<Customer> matches = findMatches(lead);
        Customer customer;
        if (request.customerId() != null) {
            customer = customers.findForCommercialChange(request.customerId())
                    .orElseThrow(() -> new IllegalArgumentException("Организация не найдена"));
            if (customer.isArchived())
                throw new IllegalStateException("Перед конверсией восстановите архивную организацию");
        } else {
            if (request.contactId() != null)
                throw new IllegalArgumentException("Для существующего контакта необходимо выбрать организацию");
            if (matches.stream().anyMatch(Customer::isArchived))
                throw new IllegalStateException("Найдена архивная организация: восстановите существующую карточку");
            if (!matches.isEmpty() && !request.confirmNewCustomerDespiteMatches())
                throw new IllegalStateException("Найдены возможные совпадения: выберите организацию или подтвердите создание новой");
            customer = customers.save(Customer.builder().owner(lead.getOwner()).name(lead.getOrganizationName()).build());
        }

        ContactPerson contact;
        if (request.contactId() != null) {
            contact = contacts.findByIdAndCustomerId(request.contactId(), customer.getId())
                    .orElseThrow(() -> new IllegalArgumentException("Контактное лицо не относится к выбранной организации"));
        } else {
            if (lead.getContactName() == null || lead.getContactName().isBlank())
                throw new IllegalStateException("В обращении не указано контактное лицо");
            contact = contacts.save(ContactPerson.builder().customer(customer).fullName(lead.getContactName())
                    .phone(lead.getPhone()).email(lead.getEmail())
                    .primary(!contacts.existsByCustomerIdAndPrimaryTrue(customer.getId())).build());
        }

        Deal deal = deals.save(Deal.builder().customer(customer).owner(lead.getOwner()).lead(lead)
                .contact(contact).title(request.dealTitle()).build());
        lead.convert(customer, deal);
        audit.save(new AuditLog(actor, "Lead", lead.getId(), "CONVERT", Instant.now(),
                "status", "QUALIFIED", "CONVERTED"));

        return mapper.toConversionResult(lead, contact);
    }

    private Lead requireLead(UUID id, User actor) {
        return requireLead(id, actor, false);
    }

    private Lead requireLead(UUID id, User actor, boolean lock) {
        Lead lead = (lock ? leads.findForCommercialRead(id) : leads.findById(id))
                .orElseThrow(() -> new IllegalArgumentException("Обращение не найдено"));
        boolean owner = lead.getOwner() != null && actor.getId().equals(lead.getOwner().getId());
        if (actor.getRole() != UserRole.TEAM_LEAD && !(actor.getRole() == UserRole.MANAGER && owner))
            throw new AccessDeniedException("Недостаточно прав для работы с обращением");
        return lead;
    }

    private List<Customer> findMatches(Lead lead) {
        Map<UUID, Customer> matches = new LinkedHashMap<>();
        String name = normalize(lead.getOrganizationName());
        if (name != null) addMatches(matches, customers.findByNormalizedName(name));

        String email = normalize(lead.getEmail());
        if (email != null) {
            addMatches(matches, contacts.findCustomersByEmail(email));
            int at = email.lastIndexOf('@');
            if (at >= 0 && at < email.length() - 1)
                addMatches(matches, customers.findByNormalizedDomain(email.substring(at + 1)));
        }

        String phone = lead.getPhone() == null ? "" : lead.getPhone().replaceAll("[^0-9]", "");
        if (!phone.isEmpty()) addMatches(matches, contacts.findCustomersByPhoneDigits(phone));
        return new ArrayList<>(matches.values());
    }

    private void addMatches(Map<UUID, Customer> matches, List<Customer> found) {
        for (Customer customer : found) matches.putIfAbsent(customer.getId(), customer);
    }

    private String normalize(String value) {
        if (value == null || value.isBlank()) return null;
        return value.trim().toLowerCase(Locale.ROOT);
    }
}
