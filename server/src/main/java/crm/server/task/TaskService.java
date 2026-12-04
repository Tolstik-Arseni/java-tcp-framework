package crm.server.task;

import crm.common.dto.task.CreateTaskRequest;
import crm.common.dto.task.TaskView;
import crm.common.dto.task.TaskContextView;
import crm.server.auth.CurrentUserProvider;
import crm.server.auth.User;
import crm.server.auth.UserRepository;
import crm.server.auth.UserRole;
import crm.server.customer.Customer;
import crm.server.customer.CustomerRepository;
import crm.server.customer.ContactPerson;
import crm.server.customer.ContactPersonRepository;
import crm.server.deal.Deal;
import crm.server.deal.DealRepository;
import crm.server.lead.Lead;
import crm.server.lead.LeadRepository;
import crm.server.persistence.AuditLog;
import crm.server.persistence.AuditLogRepository;
import crm.server.task.mapper.TaskMapper;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.core.env.Environment;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Service
public class TaskService {
    private final TaskRepository tasks;
    private final UserRepository users;
    private final LeadRepository leads;
    private final CustomerRepository customers;
    private final DealRepository deals;
    private final AuditLogRepository audit;
    private final CurrentUserProvider currentUserProvider;
    private final TaskMapper mapper;
    private final ContactPersonRepository contacts;
    private final String firstContactPriority;

    public TaskService(TaskRepository tasks, UserRepository users, LeadRepository leads, CustomerRepository customers,
                       DealRepository deals, AuditLogRepository audit, CurrentUserProvider currentUserProvider, TaskMapper mapper,
                       ContactPersonRepository contacts, Environment environment) {
        this.tasks = tasks;
        this.users = users;
        this.leads = leads;
        this.customers = customers;
        this.deals = deals;
        this.audit = audit;
        this.currentUserProvider = currentUserProvider;
        this.mapper = mapper;
        this.contacts = contacts;
        this.firstContactPriority = environment.getProperty("task.firstContact.priority", "NORMAL");
        if (firstContactPriority.isBlank() || firstContactPriority.length() > 24)
            throw new IllegalArgumentException("Некорректный приоритет задачи первого контакта");
    }

    @Transactional(readOnly = true)
    public TaskContextView context(UUID id) {
        User actor = currentUserProvider.currentUser();
        Task task = tasks.findById(id).orElseThrow(() -> new IllegalArgumentException("Задача не найдена"));
        requireAssignee(actor, task);
        if (task.getLead() != null) {
            Lead lead = task.getLead();
            return new TaskContextView(id, "Lead", lead.getId(), lead.getOrganizationName(),
                    lead.getContactName(), lead.getPhone(), lead.getEmail());
        }
        Deal deal = task.getDeal();
        Customer customer = deal == null ? task.getCustomer() : deal.getCustomer();
        ContactPerson contact = deal == null ? contacts.findByCustomerIdAndPrimaryTrue(customer.getId()).orElse(null) : deal.getContact();
        return new TaskContextView(id, deal == null ? "Customer" : "Deal", deal == null ? customer.getId() : deal.getId(),
                customer.getName(), contact == null ? null : contact.getFullName(), contact == null ? null : contact.getPhone(),
                contact == null ? null : contact.getEmail());
    }

    @Transactional
    public void assignFirstContact(Lead lead, User actor, User assignee, Instant now, boolean firstAssignment) {
        List<Task> existing = tasks.findAllByLeadIdAndKindAndStatusIn(lead.getId(), TaskKind.FIRST_CONTACT,
                List.of(TaskStatus.NEW, TaskStatus.IN_PROGRESS));
        for (Task task : existing) {
            UUID old = task.getAssignee().getId();
            if (!old.equals(assignee.getId())) {
                task.reassign(assignee);
                log(actor, task, "ASSIGNEE", old.toString(), assignee.getId().toString());
            }
        }
        if (existing.isEmpty() && firstAssignment) {
            Task task = tasks.save(Task.firstContact(actor, assignee, lead, now.plus(java.time.Duration.ofHours(24)), firstContactPriority));
            log(actor, task, "CREATE", null, task.getStatus().name());
        }
    }

    @Transactional
    public TaskView create(CreateTaskRequest request) {
        User actor = currentUserProvider.currentUser();
        if (actor.getRole() != UserRole.MANAGER && actor.getRole() != UserRole.TEAM_LEAD)
            throw new AccessDeniedException("Создавать задачи могут менеджер и руководитель");
        if (request == null || (request.leadId() == null ? 0 : 1) + (request.customerId() == null ? 0 : 1)
                + (request.dealId() == null ? 0 : 1) != 1)
            throw new IllegalArgumentException("Укажите ровно один объект задачи");

        User assignee = users.findById(request.assigneeId()).orElseThrow(() -> new IllegalArgumentException("Исполнитель не найден"));
        if (!assignee.isActive() || assignee.getRole() == UserRole.ADMIN)
            throw new IllegalArgumentException("Исполнитель задачи должен быть активным сотрудником");
        Lead lead = request.leadId() == null ? null : leads.findForCommercialRead(request.leadId())
                .orElseThrow(() -> new IllegalArgumentException("Обращение не найдено"));
        Customer customer = request.customerId() == null ? null : customers.findForCommercialChange(request.customerId())
                .orElseThrow(() -> new IllegalArgumentException("Клиент не найден"));
        Deal deal = request.dealId() == null ? null : deals.findForCommercialRead(request.dealId())
                .orElseThrow(() -> new IllegalArgumentException("Сделка не найдена"));
        if (lead != null && lead.getConvertedCustomer() != null) {
            Customer converted = customers.findForCommercialChange(lead.getConvertedCustomer().getId()).orElseThrow();
            if (converted.isArchived()) throw new IllegalStateException("Клиент находится в архиве");
        }
        if (deal != null) {
            Customer dealCustomer = customers.findForCommercialChange(deal.getCustomer().getId()).orElseThrow();
            if (dealCustomer.isArchived()) throw new IllegalStateException("Клиент находится в архиве");
        }
        if (customer != null && customer.isArchived()) throw new IllegalStateException("Клиент находится в архиве");
        UUID ownerId = lead != null && lead.getOwner() != null ? lead.getOwner().getId()
                : customer != null ? customer.getOwner().getId() : deal != null ? deal.getOwner().getId() : null;
        if (actor.getRole() == UserRole.MANAGER && !actor.getId().equals(ownerId))
            throw new AccessDeniedException("Недостаточно прав для создания задачи по этому объекту");

        Task task = tasks.save(new Task(actor, assignee, lead, customer, deal, request.title(), request.dueAt(), request.priority()));
        log(actor, task, "CREATE", null, task.getStatus().name());
        return mapper.toView(task);
    }

    @Transactional(readOnly = true)
    public List<TaskView> mine() {
        return mapper.toViews(tasks.findAllByAssigneeIdOrderByDueAt(currentUserProvider.currentUser().getId()));
    }

    @Transactional(readOnly = true)
    public List<TaskView> overdue() {
        User actor = currentUserProvider.currentUser();
        if (actor.getRole() != UserRole.TEAM_LEAD && actor.getRole() != UserRole.ADMIN)
            throw new AccessDeniedException("Просмотр просроченных задач отдела доступен руководителю");
        return mapper.toViews(tasks.findAllByStatusInAndDueAtBeforeOrderByDueAt(
                List.of(TaskStatus.NEW, TaskStatus.IN_PROGRESS), Instant.now()));
    }

    @Transactional
    public void start(UUID id, long expectedVersion) {
        User actor = currentUserProvider.currentUser();
        Task task = requireTask(id, expectedVersion);
        requireAssignee(actor, task);
        String old = task.getStatus().name();
        task.start();
        log(actor, task, "STATUS", old, task.getStatus().name());
    }

    @Transactional
    public void complete(UUID id, long expectedVersion, String result) {
        User actor = currentUserProvider.currentUser();
        Task task = requireTask(id, expectedVersion);
        requireAssignee(actor, task);
        String old = task.getStatus().name();
        task.complete(result);
        log(actor, task, "STATUS", old, task.getStatus().name());
    }

    @Transactional
    public void cancel(UUID id, long expectedVersion, String reason) {
        User actor = currentUserProvider.currentUser();
        Task task = requireTask(id, expectedVersion);
        if (actor.getRole() != UserRole.ADMIN && actor.getId().equals(task.getAssignee().getId())) {
            requireAssignee(actor, task);
        } else {
            requireAuthorOrLeader(actor, task);
        }
        String old = task.getStatus().name();
        task.cancel(reason);
        log(actor, task, "STATUS", old, task.getStatus().name());
        log(actor, task, "CANCEL_REASON", null, reason);
    }

    @Transactional
    public void reassign(UUID id, long expectedVersion, UUID assigneeId, String reason) {
        User actor = currentUserProvider.currentUser();
        Task task = requireTask(id, expectedVersion);
        requireAuthorOrLeader(actor, task);
        User assignee = users.findById(assigneeId).orElseThrow(() -> new IllegalArgumentException("Исполнитель не найден"));
        if (!assignee.isActive() || assignee.getRole() == UserRole.ADMIN)
            throw new IllegalArgumentException("Исполнитель задачи должен быть активным сотрудником");
        UUID oldId = task.getAssignee().getId();
        if (oldId.equals(assigneeId)) return;
        if (reason == null || reason.isBlank()) throw new IllegalArgumentException("Укажите причину переназначения задачи");
        task.reassign(assignee);
        log(actor, task, "ASSIGNEE", oldId.toString(), assigneeId.toString());
        log(actor, task, "REASSIGN_REASON", null, reason);
    }

    @Transactional
    public void reschedule(UUID id, long expectedVersion, Instant dueAt, String reason) {
        User actor = currentUserProvider.currentUser();
        Task task = requireTask(id, expectedVersion);
        requireAuthorOrLeader(actor, task);
        Instant old = task.getDueAt();
        task.reschedule(dueAt, reason);
        log(actor, task, "DUE_AT", old.toString(), dueAt.toString());
        log(actor, task, "RESCHEDULE_REASON", null, reason);
    }

    private Task requireTask(UUID id, long expectedVersion) {
        Task task = tasks.findById(id).orElseThrow(() -> new IllegalArgumentException("Задача не найдена"));
        if (task.getVersion() != expectedVersion) throw new IllegalStateException("Задача изменилась; обновите данные");
        return task;
    }

    private void requireAssignee(User actor, Task task) {
        if (actor.getRole() == UserRole.ADMIN || !actor.getId().equals(task.getAssignee().getId()))
            throw new AccessDeniedException("Задача назначена другому сотруднику");
    }

    private void requireAuthorOrLeader(User actor, Task task) {
        if (actor.getRole() != UserRole.TEAM_LEAD && !(actor.getRole() == UserRole.MANAGER
                && actor.getId().equals(task.getAuthor().getId())))
            throw new AccessDeniedException("Недостаточно прав для изменения задачи");
    }

    private void log(User actor, Task task, String attribute, String oldValue, String newValue) {
        audit.save(new AuditLog(actor, "Task", task.getId(), "UPDATE", Instant.now(), attribute, oldValue, newValue));
    }
}
