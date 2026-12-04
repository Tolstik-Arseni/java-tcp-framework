package crm.server.customer;

import crm.common.dto.customer.CustomerView;
import crm.common.dto.customer.ContactRequest;
import crm.common.dto.customer.ContactView;
import crm.common.dto.customer.UpdateCustomerRequest;
import crm.server.customer.mapper.ContactMapper;
import crm.server.auth.CurrentUserProvider;
import crm.server.auth.User;
import crm.server.auth.UserRole;
import crm.server.deal.DealRepository;
import crm.server.deal.DealStage;
import crm.server.persistence.AuditLog;
import crm.server.persistence.AuditLogRepository;
import crm.server.task.TaskRepository;
import crm.server.task.TaskStatus;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Service
public class CustomerService {
    private final CustomerRepository customers;
    private final DealRepository deals;
    private final TaskRepository tasks;
    private final AuditLogRepository audit;
    private final CurrentUserProvider currentUserProvider;
    private final ContactPersonRepository contacts;
    private final ContactMapper contactMapper;

    public CustomerService(CustomerRepository customers, DealRepository deals, TaskRepository tasks,
                           AuditLogRepository audit, CurrentUserProvider currentUserProvider,
                           ContactPersonRepository contacts, ContactMapper contactMapper) {
        this.customers = customers;
        this.deals = deals;
        this.tasks = tasks;
        this.audit = audit;
        this.currentUserProvider = currentUserProvider;
        this.contacts = contacts;
        this.contactMapper = contactMapper;
    }

    @Transactional
    public void update(UUID id, UpdateCustomerRequest request) {
        User actor = currentUserProvider.currentUser();
        Customer customer = editableCustomer(id, actor);
        if (request.expectedVersion() == null || request.expectedVersion() != customer.getVersion())
            throw new IllegalStateException("Карточка клиента изменилась; обновите данные");
        String oldName = customer.getName();
        String oldIndustry = customer.getIndustry();
        String oldDomain = customer.getDomain();
        customer.revise(request.name(), request.industry(), request.domain());
        auditChange(actor, id, "name", oldName, customer.getName());
        auditChange(actor, id, "industry", oldIndustry, customer.getIndustry());
        auditChange(actor, id, "domain", oldDomain, customer.getDomain());
    }

    @Transactional(readOnly = true)
    public List<ContactView> contacts(UUID customerId) {
        get(customerId);
        return contactMapper.toViews(contacts.findAllByCustomerId(customerId));
    }

    @Transactional
    public ContactView createContact(UUID customerId, ContactRequest request) {
        User actor = currentUserProvider.currentUser();
        Customer customer = editableCustomer(customerId, actor);
        ContactPerson contact = new ContactPerson(customer, request.fullName(), request.phone(), request.email(), request.position(), request.primary());
        contact.revise(request.fullName(), request.phone(), request.email(), request.position(), request.primary());
        if (request.primary()) clearPreviousPrimary(customerId, null, actor);
        contacts.save(contact);
        audit.save(new AuditLog(actor, "ContactPerson", contact.getId(), "CREATE", Instant.now(), "customerId", null, customerId.toString()));
        return contactMapper.toView(contact);
    }

    @Transactional
    public void updateContact(UUID customerId, UUID contactId, ContactRequest request) {
        User actor = currentUserProvider.currentUser();
        editableCustomer(customerId, actor);
        ContactPerson contact = contacts.findByIdAndCustomerId(contactId, customerId)
                .orElseThrow(() -> new IllegalArgumentException("Контактное лицо не найдено"));
        if (request.expectedVersion() == null || request.expectedVersion() != contact.getVersion())
            throw new IllegalStateException("Контакт изменился; обновите данные");
        String oldName = contact.getFullName();
        String oldPhone = contact.getPhone();
        String oldEmail = contact.getEmail();
        String oldPosition = contact.getPosition();
        boolean oldPrimary = contact.isPrimary();
        if (request.primary()) clearPreviousPrimary(customerId, contactId, actor);
        contact.revise(request.fullName(), request.phone(), request.email(), request.position(), request.primary());
        auditContactChange(actor, contactId, "fullName", oldName, contact.getFullName());
        auditContactChange(actor, contactId, "phone", oldPhone, contact.getPhone());
        auditContactChange(actor, contactId, "email", oldEmail, contact.getEmail());
        auditContactChange(actor, contactId, "position", oldPosition, contact.getPosition());
        auditContactChange(actor, contactId, "primary", Boolean.toString(oldPrimary), Boolean.toString(contact.isPrimary()));
    }

    private void clearPreviousPrimary(UUID customerId, UUID except, User actor) {
        contacts.findByCustomerIdAndPrimaryTrue(customerId).filter(contact -> !contact.getId().equals(except)).ifPresent(contact -> {
            contact.clearPrimary();
            contacts.flush();
            audit.save(new AuditLog(actor, "ContactPerson", contact.getId(), "UPDATE", Instant.now(), "primary", "true", "false"));
        });
    }

    private Customer editableCustomer(UUID id, User actor) {
        Customer customer = customers.findForCommercialChange(id)
                .orElseThrow(() -> new IllegalArgumentException("Клиент не найден"));
        if (actor.getRole() != UserRole.TEAM_LEAD
                && !(actor.getRole() == UserRole.MANAGER && actor.getId().equals(customer.getOwner().getId())))
            throw new AccessDeniedException("Недостаточно прав для изменения клиента");
        if (customer.isArchived()) throw new IllegalStateException("Клиент находится в архиве");
        return customer;
    }

    private void auditChange(User actor, UUID id, String attribute, String oldValue, String newValue) {
        if (!java.util.Objects.equals(oldValue, newValue))
            audit.save(new AuditLog(actor, "Customer", id, "UPDATE", Instant.now(), attribute, oldValue, newValue));
    }

    private void auditContactChange(User actor, UUID id, String attribute, String oldValue, String newValue) {
        if (!java.util.Objects.equals(oldValue, newValue))
            audit.save(new AuditLog(actor, "ContactPerson", id, "UPDATE", Instant.now(), attribute, oldValue, newValue));
    }

    @Transactional(readOnly = true)
    public CustomerView get(UUID id) {
        User actor = currentUserProvider.currentUser();
        Customer customer = customers.findById(id).orElseThrow(() -> new IllegalArgumentException("Клиент не найден"));
        boolean managerHasAccess = actor.getRole() == UserRole.MANAGER
                && (actor.getId().equals(customer.getOwner().getId()) || deals.existsByCustomerIdAndOwnerId(id, actor.getId()));
        if (!managerHasAccess && actor.getRole() != UserRole.TEAM_LEAD && actor.getRole() != UserRole.ADMIN)
            throw new AccessDeniedException("Недостаточно прав для просмотра клиента");
        return view(customer);
    }

    @Transactional(readOnly = true)
    public List<CustomerView> list(boolean archived) {
        User actor = currentUserProvider.currentUser();
        List<Customer> result;
        if (actor.getRole() == UserRole.MANAGER) result = customers.findVisibleToManager(archived, actor.getId());
        else if (actor.getRole() == UserRole.TEAM_LEAD || actor.getRole() == UserRole.ADMIN)
            result = customers.findAllByArchived(archived);
        else throw new AccessDeniedException("Недостаточно прав для просмотра клиентов");

        return result.stream().map(this::view).toList();
    }

    @Transactional
    public void changeArchiveState(UUID id, long expectedVersion, boolean archived) {
        User actor = currentUserProvider.currentUser();
        Customer customer = customers.findForCommercialChange(id)
                .orElseThrow(() -> new IllegalArgumentException("Клиент не найден"));
        if (actor.getRole() != UserRole.TEAM_LEAD
                && !(actor.getRole() == UserRole.MANAGER && actor.getId().equals(customer.getOwner().getId())))
            throw new AccessDeniedException("Недостаточно прав для изменения клиента");
        if (customer.getVersion() != expectedVersion)
            throw new IllegalStateException("Карточка клиента изменилась; обновите данные");
        if (customer.isArchived() == archived) return;

        if (archived && (deals.existsByCustomerIdAndStageIn(id,
                List.of(DealStage.DISCOVERY, DealStage.PROPOSAL, DealStage.NEGOTIATION))
                || tasks.existsByCustomerIdAndStatusIn(id, List.of(TaskStatus.NEW, TaskStatus.IN_PROGRESS))))
            throw new IllegalStateException("Нельзя архивировать клиента с активными сделками или незавершёнными задачами");

        customer.setArchived(archived);
        audit.save(new AuditLog(actor, "Customer", id, "UPDATE", Instant.now(),
                "archived", Boolean.toString(!archived), Boolean.toString(archived)));
    }

    private CustomerView view(Customer customer) {
        return new CustomerView(customer.getId(), customer.getOwner().getId(), customer.getName(),
                customer.getIndustry(), customer.getDomain(), customer.isArchived(), customer.getVersion());
    }
}
