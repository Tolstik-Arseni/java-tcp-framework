package crm.server.deal;

import crm.server.config.PersistenceConfig;
import crm.server.deal.mapper.DealMapperImpl;
import crm.server.deal.mapper.OfferingMapperImpl;
import crm.server.auth.User;
import crm.server.auth.UserRole;
import crm.server.auth.CurrentUserProvider;
import crm.server.auth.UserRepository;
import crm.server.auth.UserSession;
import crm.server.auth.UserSessionRepository;
import crm.server.auth.UserService;
import crm.server.auth.mapper.UserMapperImpl;
import crm.common.dto.user.CreateUserRequest;
import crm.common.dto.offering.OfferingRequest;
import crm.server.analytics.AnalyticsService;
import crm.server.customer.Customer;
import crm.server.customer.ContactPerson;
import crm.server.interaction.Interaction;
import crm.server.interaction.InteractionOutcome;
import crm.server.interaction.InteractionRepository;
import crm.server.interaction.InteractionType;
import crm.server.interaction.InteractionService;
import crm.server.interaction.mapper.InteractionMapperImpl;
import crm.common.dto.interaction.CreateDealInteractionRequest;
import crm.common.dto.interaction.CreateCustomerInteractionRequest;
import crm.server.lead.Lead;
import crm.server.lead.LeadRepository;
import crm.server.lead.LeadService;
import crm.server.lead.mapper.LeadMapperImpl;
import crm.server.customer.CustomerRepository;
import crm.server.customer.CustomerService;
import crm.server.customer.mapper.ContactMapperImpl;
import crm.common.dto.customer.ContactRequest;
import crm.common.dto.customer.UpdateCustomerRequest;
import crm.server.task.TaskService;
import crm.server.task.TaskReminderService;
import crm.server.task.mapper.TaskMapperImpl;
import crm.common.dto.task.CreateTaskRequest;
import crm.server.customer.ContactPersonRepository;
import crm.common.dto.lead.ConvertLeadRequest;
import crm.common.dto.lead.CreateLeadRequest;
import crm.common.dto.lead.RecordLeadContactRequest;
import crm.server.notification.NotificationRepository;
import crm.server.notification.Notification;
import crm.server.notification.NotificationService;
import crm.server.notification.mapper.NotificationMapperImpl;
import crm.common.dto.auth.LoginResponse;
import core.Framework;
import enums.RequestMethod;
import protocol.RequestFrame;
import crm.server.persistence.AuditLogRepository;
import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;
import jakarta.persistence.OptimisticLockException;
import jakarta.persistence.RollbackException;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.orm.jpa.SharedEntityManagerCreator;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.AuthenticationCredentialsNotFoundException;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.charset.StandardCharsets;
import java.security.KeyPairGenerator;
import java.util.Base64;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.Properties;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.UUID;
import java.time.Instant;
import java.time.LocalDate;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

class DealPersistenceIntegrationTest {
    private static AnnotationConfigApplicationContext context;
    private static TransactionTemplate transaction;
    private static DealRepository deals;
    private static DealItemRepository items;
    private static ServiceOfferingRepository services;
    private static DealService dealService;
    private static InteractionRepository interactions;
    private static NotificationRepository notifications;
    private static AuditLogRepository audit;
    private static LeadService leadService;
    private static NotificationService notificationService;
    private static InteractionService interactionService;
    private static CustomerService customerService;
    private static TaskService taskService;
    private static TaskReminderService taskReminderService;
    private static UserService userService;
    private static AnalyticsService analyticsService;

    @org.springframework.context.annotation.Configuration
    static class TestPasswordConfig {
        @org.springframework.context.annotation.Bean
        org.springframework.security.crypto.password.PasswordEncoder passwordEncoder() {
            return new BCryptPasswordEncoder();
        }
    }
    private static String url;
    private static String username;
    private static String password;
    private static String schema;
    private static String previousConfig;
    private static Path configFile;

    @BeforeAll
    static void setUp() throws Exception {
        url = System.getenv("CRM_TEST_DB_URL");
        username = System.getenv("CRM_TEST_DB_USERNAME");
        password = System.getenv("CRM_TEST_DB_PASSWORD");
        assumeTrue(url != null && username != null && password != null,
                "Не заданы параметры отдельной тестовой базы PostgreSQL");
        if (!url.startsWith("jdbc:postgresql:") || url.toLowerCase().contains("currentschema="))
            throw new IllegalArgumentException("Для тестов нужен URL PostgreSQL без currentSchema");

        schema = "crm_test_" + UUID.randomUUID().toString().replace("-", "");
        try (Connection connection = DriverManager.getConnection(url, username, password);
             var statement = connection.createStatement()) {
            statement.execute("create schema " + schema);
            connection.setSchema(schema);
            try (var schemaScript = DealPersistenceIntegrationTest.class.getResourceAsStream("/db/schema.sql")) {
                if (schemaScript == null) throw new IllegalStateException("Не найден скрипт схемы");
                statement.execute(new String(schemaScript.readAllBytes(), StandardCharsets.UTF_8));
            }
        }

        configFile = Files.createTempFile("crm-test-", ".properties");
        Properties properties = new Properties();
        properties.setProperty("db.url", url + (url.contains("?") ? "&" : "?") + "currentSchema=" + schema);
        properties.setProperty("db.username", username);
        properties.setProperty("db.password", password);
        properties.setProperty("db.driver", "org.postgresql.Driver");
        properties.setProperty("db.pool.maximumSize", "3");
        properties.setProperty("hibernate.hbm2ddl.auto", "validate");
        try (var writer = Files.newBufferedWriter(configFile)) {
            properties.store(writer, null);
        }

        previousConfig = System.getProperty("crm.config");
        System.setProperty("crm.config", configFile.toAbsolutePath().toString());
        context = new AnnotationConfigApplicationContext(PersistenceConfig.class, ServiceOfferingService.class, OfferingMapperImpl.class,
                DealService.class, DealMapperImpl.class, CurrentUserProvider.class, LeadService.class, LeadMapperImpl.class,
                NotificationService.class, NotificationMapperImpl.class, InteractionService.class, InteractionMapperImpl.class,
                CustomerService.class, ContactMapperImpl.class, TaskService.class, TaskMapperImpl.class, TaskReminderService.class,
                UserService.class, UserMapperImpl.class, TestPasswordConfig.class, AnalyticsService.class);
        transaction = new TransactionTemplate(context.getBean(PlatformTransactionManager.class));
        deals = context.getBean(DealRepository.class);
        items = context.getBean(DealItemRepository.class);
        services = context.getBean(ServiceOfferingRepository.class);
        dealService = context.getBean(DealService.class);
        interactions = context.getBean(InteractionRepository.class);
        notifications = context.getBean(NotificationRepository.class);
        audit = context.getBean(AuditLogRepository.class);
        leadService = context.getBean(LeadService.class);
        notificationService = context.getBean(NotificationService.class);
        interactionService = context.getBean(InteractionService.class);
        customerService = context.getBean(CustomerService.class);
        taskService = context.getBean(TaskService.class);
        taskReminderService = context.getBean(TaskReminderService.class);
        userService = context.getBean(UserService.class);
        analyticsService = context.getBean(AnalyticsService.class);
    }

    @AfterEach
    void clearAuthentication() {
        SecurityContextHolder.clearContext();
    }

    @AfterAll
    static void cleanUp() throws Exception {
        if (context != null) context.close();
        if (configFile != null) {
            if (previousConfig == null) System.clearProperty("crm.config");
            else System.setProperty("crm.config", previousConfig);
            Files.deleteIfExists(configFile);
        }
        if (schema != null) {
            try (Connection connection = DriverManager.getConnection(url, username, password);
                 var statement = connection.createStatement()) {
                statement.execute("drop schema if exists " + schema + " cascade");
            }
        }
    }

    @Test
    void savesDealAndItemAndFiltersActiveDealsByOwner() {
        AtomicReference<UUID> owner = new AtomicReference<>();
        AtomicReference<UUID> serviceId = new AtomicReference<>();
        UUID dealId = transaction.execute(status -> {
            EntityManager entityManager = SharedEntityManagerCreator.createSharedEntityManager(context.getBean(EntityManagerFactory.class));
            User user = User.builder().login("manager-" + UUID.randomUUID()).passwordHash("hash")
                    .fullName("Менеджер").role(UserRole.MANAGER).active(true).build();
            entityManager.persist(user);
            Customer customer = Customer.builder().owner(user).name("Заказчик").build();
            entityManager.persist(customer);
            owner.set(user.getId());
            ServiceOffering service = services.save(ServiceOffering.builder()
                    .name("Разработка").basePrice(new BigDecimal("19.95")).active(true).build());
            serviceId.set(service.getId());
            Deal deal = deals.save(Deal.builder().customer(customer).owner(user).title("Проект").build());
            items.save(new DealItem(deal, 1, service, new BigDecimal("2.50")));
            return deal.getId();
        });

        assertEquals(1, deals.findActiveByOwnerId(owner.get()).size());
        assertTrue(deals.findActiveByOwnerId(UUID.randomUUID()).isEmpty());
        assertEquals(new BigDecimal("49.87"), items.findAllByIdDealIdAndDeletedFalseOrderByIdPositionNo(dealId).getFirst().getAmount());
        transaction.executeWithoutResult(status -> services.findById(serviceId.get()).orElseThrow().deactivate());
        assertTrue(services.findByIdAndActiveTrue(serviceId.get()).isEmpty());
        assertEquals(new BigDecimal("49.87"), items.findAllByIdDealIdAndDeletedFalseOrderByIdPositionNo(dealId).getFirst().getAmount());
    }

    @Test
    void rollsBackSavedDataWhenTransactionFails() {
        AtomicReference<UUID> id = new AtomicReference<>();
        assertThrows(IllegalStateException.class, () -> transaction.executeWithoutResult(status -> {
            ServiceOffering service = services.save(ServiceOffering.builder()
                    .name("Откат").basePrice(BigDecimal.ONE).active(true).build());
            id.set(service.getId());
            services.flush();
            throw new IllegalStateException("Отмена операции");
        }));
        assertFalse(services.findById(id.get()).isPresent());
    }

    @Test
    void rejectsConcurrentUpdateWithOldVersion() {
        UUID id = transaction.execute(status -> services.save(ServiceOffering.builder()
                .name("Проверка версии").basePrice(BigDecimal.ONE).active(true).build()).getId());
        EntityManagerFactory factory = context.getBean(EntityManagerFactory.class);
        EntityManager first = factory.createEntityManager();
        EntityManager second = factory.createEntityManager();
        try {
            first.getTransaction().begin();
            second.getTransaction().begin();
            ServiceOffering firstCopy = first.find(ServiceOffering.class, id);
            ServiceOffering secondCopy = second.find(ServiceOffering.class, id);
            firstCopy.deactivate();
            first.getTransaction().commit();
            secondCopy.deactivate();
            RollbackException error = assertThrows(RollbackException.class, () -> second.getTransaction().commit());
            assertTrue(hasOptimisticLockCause(error));
        } finally {
            if (first.getTransaction().isActive()) first.getTransaction().rollback();
            if (second.getTransaction().isActive()) second.getTransaction().rollback();
            first.close();
            second.close();
        }
    }

    @Test
    void rejectsConcurrentChangesToSameDealItem() {
        DealItemId itemId = transaction.execute(status -> {
            EntityManager entityManager = SharedEntityManagerCreator.createSharedEntityManager(context.getBean(EntityManagerFactory.class));
            User user = User.builder().login("owner-" + UUID.randomUUID()).passwordHash("hash")
                    .fullName("Менеджер").role(UserRole.MANAGER).active(true).build();
            entityManager.persist(user);
            Customer customer = Customer.builder().owner(user).name("Заказчик").build();
            entityManager.persist(customer);
            ServiceOffering service = services.save(ServiceOffering.builder()
                    .name("Услуга").basePrice(BigDecimal.TEN).active(true).build());
            Deal deal = deals.save(Deal.builder().customer(customer).owner(user).title("Проект").build());
            DealItem item = items.save(new DealItem(deal, 1, service, BigDecimal.ONE));
            items.flush();
            return item.getId();
        });

        EntityManagerFactory factory = context.getBean(EntityManagerFactory.class);
        EntityManager first = factory.createEntityManager();
        EntityManager second = factory.createEntityManager();
        try {
            first.getTransaction().begin();
            second.getTransaction().begin();
            DealItem firstCopy = first.find(DealItem.class, itemId);
            DealItem secondCopy = second.find(DealItem.class, itemId);
            firstCopy.revise(new BigDecimal("2.00"), BigDecimal.TEN, null);
            first.getTransaction().commit();
            secondCopy.revise(new BigDecimal("3.00"), BigDecimal.TEN, null);
            RollbackException error = assertThrows(RollbackException.class, () -> second.getTransaction().commit());
            assertTrue(hasOptimisticLockCause(error));
        } finally {
            if (first.getTransaction().isActive()) first.getTransaction().rollback();
            if (second.getTransaction().isActive()) second.getTransaction().rollback();
            first.close();
            second.close();
        }
    }

    @Test
    void databaseRejectsDealWithMissingCustomerAndOwner() {
        RuntimeException error = assertThrows(RuntimeException.class, () -> transaction.executeWithoutResult(status -> {
            EntityManager entityManager = SharedEntityManagerCreator.createSharedEntityManager(context.getBean(EntityManagerFactory.class));
            entityManager.createNativeQuery("""
                            insert into deal (id, customer_id, owner_id, title, stage, version)
                            values (:id, :customerId, :ownerId, :title, :stage, :version)
                            """)
                    .setParameter("id", UUID.randomUUID())
                    .setParameter("customerId", UUID.randomUUID())
                    .setParameter("ownerId", UUID.randomUUID())
                    .setParameter("title", "Несуществующие связи")
                    .setParameter("stage", "DISCOVERY")
                    .setParameter("version", 0L)
                    .executeUpdate();
        }));
        assertTrue(hasSqlState(error, "23503"), "Ожидалось нарушение внешнего ключа PostgreSQL");
    }

    @Test
    void databaseRejectsNonPositiveQuantity() {
        Fixture fixture = createFixture();
        UUID serviceId = items.findAllByIdDealIdAndDeletedFalseOrderByIdPositionNo(fixture.dealId()).getFirst().getService().getId();
        RuntimeException error = assertThrows(RuntimeException.class, () -> transaction.executeWithoutResult(status -> {
            EntityManager em = SharedEntityManagerCreator.createSharedEntityManager(context.getBean(EntityManagerFactory.class));
            em.createNativeQuery("""
                            insert into deal_item (deal_id, position_no, service_id, quantity, agreed_price, deleted, version)
                            values (:dealId, 99, :serviceId, 0, 1, false, 0)
                            """)
                    .setParameter("dealId", fixture.dealId())
                    .setParameter("serviceId", serviceId)
                    .executeUpdate();
        }));
        assertTrue(hasSqlState(error, "23514"), "Ожидалось нарушение ограничения количества PostgreSQL");
    }

    @Test
    void databaseRejectsContactFromAnotherCustomer() {
        Fixture fixture = createFixture();
        UUID contactId = transaction.execute(status -> {
            EntityManager em = SharedEntityManagerCreator.createSharedEntityManager(context.getBean(EntityManagerFactory.class));
            User owner = em.find(User.class, fixture.ownerId());
            Customer other = Customer.builder().owner(owner).name("Другая организация").build();
            em.persist(other);
            ContactPerson contact = ContactPerson.builder().customer(other).fullName("Контакт").build();
            em.persist(contact);
            return contact.getId();
        });
        RuntimeException error = assertThrows(RuntimeException.class, () -> transaction.executeWithoutResult(status -> {
            EntityManager em = SharedEntityManagerCreator.createSharedEntityManager(context.getBean(EntityManagerFactory.class));
            em.createNativeQuery("update deal set contact_id = :contactId where id = :dealId")
                    .setParameter("contactId", contactId)
                    .setParameter("dealId", fixture.dealId())
                    .executeUpdate();
        }));
        assertTrue(hasSqlState(error, "23503"), "Ожидалось ограничение принадлежности контакта клиенту");
    }

    @Test
    void doesNotCloseDealUntilConfirmationFreshnessCanBeChecked() {
        Fixture fixture = createFixture();
        authenticate(fixture.login());
        dealService.changeStage(fixture.dealId(), 0, deals.findById(fixture.dealId()).orElseThrow().getProposalRevision(), DealStage.PROPOSAL, null);
        long version = deals.findById(fixture.dealId()).orElseThrow().getVersion();

        assertThrows(IllegalStateException.class,
                () -> dealService.changeStage(fixture.dealId(), version, deals.findById(fixture.dealId()).orElseThrow().getProposalRevision(), DealStage.WON, null));
        assertEquals(DealStage.PROPOSAL, deals.findById(fixture.dealId()).orElseThrow().getStage());

        transaction.executeWithoutResult(status -> {
            EntityManager em = SharedEntityManagerCreator.createSharedEntityManager(context.getBean(EntityManagerFactory.class));
            User author = em.find(User.class, fixture.ownerId());
            Deal deal = em.find(Deal.class, fixture.dealId());
            interactions.save(Interaction.builder().author(author).deal(deal).type(InteractionType.MEETING)
                    .outcome(InteractionOutcome.PROPOSAL_PRESENTED).occurredAt(Instant.now())
                    .description("Предложение представлено").build());
            interactions.save(Interaction.builder().author(author).deal(deal).type(InteractionType.EMAIL)
                    .outcome(InteractionOutcome.CLIENT_ACCEPTED_TERMS).occurredAt(Instant.now())
                    .description("Условия приняты").build());
        });
        long before = notifications.count();
        IllegalStateException error = assertThrows(IllegalStateException.class,
                () -> dealService.changeStage(fixture.dealId(), version, deals.findById(fixture.dealId()).orElseThrow().getProposalRevision(), DealStage.WON, null));
        assertEquals("Не зафиксировано представление предложения заказчику", error.getMessage());
        assertEquals(DealStage.PROPOSAL, deals.findById(fixture.dealId()).orElseThrow().getStage());
        assertEquals(before, notifications.count());
    }

    @Test
    void revisionsInvalidateOldConfirmationAndAllowNewAcceptance() {
        Fixture fixture = createFixture();
        authenticate(fixture.login());
        UUID id = fixture.dealId();
        Instant now = Instant.now();
        dealService.changeStage(id, 0, 0L, DealStage.PROPOSAL, null);
        interactionService.recordDealInteraction(id, new CreateDealInteractionRequest(
                "EMAIL", "PROPOSAL_PRESENTED", now, "Представлено", null, 0L));
        interactionService.recordDealInteraction(id, new CreateDealInteractionRequest(
                "EMAIL", "CLIENT_ACCEPTED_TERMS", now.plusSeconds(1), "Согласовано", null, 0L));

        Deal current = deals.findById(id).orElseThrow();
        dealService.reviseItem(id, current.getVersion(), 1, new BigDecimal("3.00"),
                new BigDecimal("19.95"), null);
        Deal revised = deals.findById(id).orElseThrow();
        assertEquals(1L, revised.getProposalRevision());
        assertThrows(IllegalStateException.class, () -> interactionService.recordDealInteraction(id,
                new CreateDealInteractionRequest("EMAIL", "CLIENT_ACCEPTED_TERMS", now.plusSeconds(2), "Устарело", null, 0L)));
        assertThrows(IllegalStateException.class,
                () -> dealService.changeStage(id, revised.getVersion(), 1L, DealStage.WON, null));

        interactionService.recordDealInteraction(id, new CreateDealInteractionRequest(
                "EMAIL", "PROPOSAL_PRESENTED", now.plusSeconds(3), "Новое предложение", null, 1L));
        interactionService.recordDealInteraction(id, new CreateDealInteractionRequest(
                "EMAIL", "CLIENT_ACCEPTED_TERMS", now.plusSeconds(4), "Новое согласие", null, 1L));
        current = deals.findById(id).orElseThrow();
        dealService.changeStage(id, current.getVersion(), 1L, DealStage.WON, null);
        assertEquals(DealStage.WON, deals.findById(id).orElseThrow().getStage());
        Deal won = deals.findById(id).orElseThrow();
        assertThrows(IllegalStateException.class, () -> dealService.removeItem(id, won.getVersion(), 1));
        assertEquals(1, items.findAllByIdDealIdAndDeletedFalseOrderByIdPositionNo(id).size());
    }

    @Test
    void changingNegotiatedProposalReturnsItToProposalAndRequiresReason() {
        Fixture fixture = createFixture();
        authenticate(fixture.login());
        UUID id = fixture.dealId();
        Instant now = Instant.now();
        dealService.changeStage(id, 0, 0L, DealStage.PROPOSAL, null);
        interactionService.recordDealInteraction(id, new CreateDealInteractionRequest(
                "EMAIL", "PROPOSAL_PRESENTED", now, "Представлено", null, 0L));
        interactionService.recordDealInteraction(id, new CreateDealInteractionRequest(
                "EMAIL", "NEGOTIATION_STARTED", now.plusSeconds(1), "Начато согласование", null, 0L));
        Deal current = deals.findById(id).orElseThrow();
        dealService.changeStage(id, current.getVersion(), 0L, DealStage.NEGOTIATION, null);
        Deal negotiating = deals.findById(id).orElseThrow();

        assertThrows(IllegalArgumentException.class, () -> dealService.reviseItem(id, negotiating.getVersion(), 1,
                new BigDecimal("3.00"), new BigDecimal("19.95"), null, null));
        assertThrows(IllegalStateException.class, () -> dealService.removeItem(id, negotiating.getVersion(), 1, "Изменение"));
        assertEquals(DealStage.NEGOTIATION, deals.findById(id).orElseThrow().getStage());

        dealService.reviseItem(id, negotiating.getVersion(), 1, new BigDecimal("3.00"),
                new BigDecimal("19.95"), null, "Заказчик изменил объём");
        Deal revised = deals.findById(id).orElseThrow();
        assertEquals(DealStage.PROPOSAL, revised.getStage());
        assertEquals(1L, revised.getProposalRevision());
        dealService.reviseItem(id, revised.getVersion(), 1, new BigDecimal("3.00"),
                new BigDecimal("19.95"), null, null);
        assertEquals(1L, deals.findById(id).orElseThrow().getProposalRevision());
    }

    @Test
    void archiveRejectsActiveDealAndRetainsClosedDealHistory() {
        Fixture fixture = createFixture();
        authenticate(fixture.login());
        UUID customerId = dealService.getDeal(fixture.dealId()).customerId();
        long version = customerService.get(customerId).version();
        assertThrows(IllegalStateException.class, () -> customerService.changeArchiveState(customerId, version, true));

        dealService.changeStage(fixture.dealId(), 0, 0L, DealStage.LOST, "Отказ");
        customerService.changeArchiveState(customerId, version, true);
        assertTrue(customerService.get(customerId).archived());
        assertTrue(customerService.list(true).stream().anyMatch(c -> c.id().equals(customerId)));
        assertFalse(customerService.list(false).stream().anyMatch(c -> c.id().equals(customerId)));
        assertEquals(DealStage.LOST.name(), dealService.getDeal(fixture.dealId()).stage());

        customerService.changeArchiveState(customerId, customerService.get(customerId).version(), false);
        assertFalse(customerService.get(customerId).archived());
    }

    @Test
    void archiveRejectsUnfinishedCustomerTask() {
        Fixture fixture = createFixture();
        authenticate(fixture.login());
        UUID customerId = dealService.getDeal(fixture.dealId()).customerId();
        dealService.changeStage(fixture.dealId(), 0, 0L, DealStage.LOST, "Отказ");
        UUID taskId = UUID.randomUUID();
        transaction.executeWithoutResult(status -> {
            EntityManager em = SharedEntityManagerCreator.createSharedEntityManager(context.getBean(EntityManagerFactory.class));
            em.createNativeQuery("""
                    insert into task(id, author_id, assignee_id, customer_id, title, due_at, priority, status, version)
                    values (:id, :actor, :actor, :customer, 'Связаться', current_timestamp, 'NORMAL', 'NEW', 0)
                    """).setParameter("id", taskId).setParameter("actor", fixture.ownerId())
                    .setParameter("customer", customerId).executeUpdate();
        });
        long version = customerService.get(customerId).version();
        assertThrows(IllegalStateException.class, () -> customerService.changeArchiveState(customerId, version, true));
        transaction.executeWithoutResult(status -> {
            EntityManager em = SharedEntityManagerCreator.createSharedEntityManager(context.getBean(EntityManagerFactory.class));
            em.createNativeQuery("update task set status='COMPLETED', result='Выполнено' where id=:id")
                    .setParameter("id", taskId).executeUpdate();
        });
        customerService.changeArchiveState(customerId, version, true);
        assertTrue(customerService.get(customerId).archived());
    }

    @Test
    void taskRequiresAssigneeAndResultAndPreventsCustomerArchive() {
        Fixture fixture = createFixture();
        authenticate(fixture.login());
        UUID customerId = dealService.getDeal(fixture.dealId()).customerId();
        dealService.changeStage(fixture.dealId(), 0, 0L, DealStage.LOST, "Отказ");
        var task = taskService.create(new CreateTaskRequest(fixture.ownerId(), null, customerId, null,
                "Уточнить сведения", Instant.now().plusSeconds(3600), "NORMAL"));
        assertEquals("NEW", task.status());
        assertThrows(IllegalArgumentException.class, () -> taskService.complete(task.id(), task.version(), " "));
        assertThrows(IllegalStateException.class, () -> customerService.changeArchiveState(customerId,
                customerService.get(customerId).version(), true));
        taskService.complete(task.id(), task.version(), "Сведения уточнены");
        assertEquals("COMPLETED", taskService.mine().stream().filter(t -> t.id().equals(task.id())).findFirst().orElseThrow().status());
        customerService.changeArchiveState(customerId, customerService.get(customerId).version(), true);
        assertTrue(customerService.get(customerId).archived());
    }

    @Test
    void identifiesOverdueActiveTasksWithoutChangingStatus() {
        Fixture fixture = createFixture();
        authenticate(fixture.login());
        UUID customerId = dealService.getDeal(fixture.dealId()).customerId();
        var active = taskService.create(new CreateTaskRequest(fixture.ownerId(), null, customerId, null,
                "Просроченная задача", Instant.now().minusSeconds(3600), "NORMAL"));
        var completed = taskService.create(new CreateTaskRequest(fixture.ownerId(), null, customerId, null,
                "Завершённая задача", Instant.now().minusSeconds(3600), "NORMAL"));
        taskService.complete(completed.id(), completed.version(), "Выполнено");
        authenticate(fixture.leaderLogin());
        var overdue = taskService.overdue();
        assertTrue(overdue.stream().anyMatch(t -> t.id().equals(active.id()) && t.status().equals("NEW")));
        assertFalse(overdue.stream().anyMatch(t -> t.id().equals(completed.id())));
        authenticate(fixture.login());
        assertEquals("NEW", taskService.mine().stream().filter(t -> t.id().equals(active.id())).findFirst().orElseThrow().status());
    }

    @Test
    void taskRemindersAreDeduplicatedAndRescheduleCreatesNewEvents() {
        Fixture fixture = createFixture();
        authenticate(fixture.login());
        UUID customerId = dealService.getDeal(fixture.dealId()).customerId();
        Instant now = Instant.now();
        var task = taskService.create(new CreateTaskRequest(fixture.ownerId(), null, customerId, null,
                "Уточнить сведения", now.plusSeconds(1800), "NORMAL"));
        long before = notifications.findAllByRecipientIdOrderByCreatedAtDesc(fixture.ownerId()).size();
        taskReminderService.process(now);
        taskReminderService.process(now);
        assertEquals(before + 1, notifications.findAllByRecipientIdOrderByCreatedAtDesc(fixture.ownerId()).size());

        taskService.reschedule(task.id(), task.version(), now.minusSeconds(25 * 3600), "Перенос срока");
        taskReminderService.process(now);
        long after = notifications.findAllByRecipientIdOrderByCreatedAtDesc(fixture.ownerId()).size();
        assertEquals(before + 2, after);
        taskReminderService.process(now);
        assertEquals(after, notifications.findAllByRecipientIdOrderByCreatedAtDesc(fixture.ownerId()).size());
    }

    @Test
    void adminCreatesUserWithHashedPasswordAndChangesAccess() {
        Fixture fixture = createFixture();
        String adminLogin = "admin-" + UUID.randomUUID();
        transaction.executeWithoutResult(status -> {
            EntityManager em = SharedEntityManagerCreator.createSharedEntityManager(context.getBean(EntityManagerFactory.class));
            em.persist(User.builder().login(adminLogin).passwordHash("hash").fullName("Администратор")
                    .role(UserRole.ADMIN).active(true).build());
        });
        authenticate(fixture.login());
        assertThrows(AccessDeniedException.class, () -> userService.create(
                new CreateUserRequest("forbidden", "password", "Сотрудник", "MANAGER")));
        authenticate(adminLogin);
        String login = "created-" + UUID.randomUUID();
        var created = userService.create(new CreateUserRequest(login, "password", "Сотрудник", "MANAGER"));
        User stored = context.getBean(UserRepository.class).findById(created.id()).orElseThrow();
        assertTrue(new BCryptPasswordEncoder().matches("password", stored.getPasswordHash()));
        userService.change(created.id(), created.version(), "EXECUTOR", false);
        stored = context.getBean(UserRepository.class).findById(created.id()).orElseThrow();
        assertEquals(UserRole.EXECUTOR, stored.getRole());
        assertFalse(stored.isActive());
    }

    @Test
    void analyticsLimitsManagerToOwnDataAndHandlesEmptyRatios() {
        Fixture fixture = createFixture();
        Fixture other = createFixture();
        authenticate(fixture.login());
        Instant from = Instant.now().minusSeconds(60);
        Instant to = Instant.now().plusSeconds(60);
        var empty = analyticsService.sales(from, to);
        assertNull(empty.wonPercent());
        assertNull(empty.leadConversionPercent());
        assertEquals(1L, empty.stages().get("DISCOVERY"));

        dealService.changeStage(fixture.dealId(), 0, 0L, DealStage.LOST, "Цена");
        var report = analyticsService.sales(from, to);
        assertEquals(1, report.lost());
        assertEquals(new BigDecimal("0.00"), report.wonPercent());
        assertEquals(1L, report.lossReasons().get("Цена"));
        assertTrue(report.averageCycleSeconds() != null);
        authenticate(other.login());
        assertEquals(0, analyticsService.sales(from, to).lost());
    }

    @Test
    void customerContactChangesPreservePrimaryAndAreBlockedInArchive() {
        Fixture fixture = createFixture();
        authenticate(fixture.login());
        UUID customerId = dealService.getDeal(fixture.dealId()).customerId();
        customerService.update(customerId, new UpdateCustomerRequest("Изменённая организация", null, null,
                customerService.get(customerId).version()));
        customerService.createContact(customerId, new ContactRequest("Первый основной", null, null, null, true, null));
        var newContact = customerService.createContact(customerId,
                new ContactRequest("Новый контакт", null, null, null, true, null));
        assertTrue(newContact.primary());
        assertEquals(1, customerService.contacts(customerId).stream().filter(c -> c.primary()).count());
        var interaction = new CreateCustomerInteractionRequest("NOTE", Instant.now(), "Обсуждение", null);
        interactionService.recordCustomerInteraction(customerId, interaction);
        dealService.changeStage(fixture.dealId(), 0, 0L, DealStage.LOST, "Отказ");
        customerService.changeArchiveState(customerId, customerService.get(customerId).version(), true);
        assertThrows(IllegalStateException.class, () -> customerService.createContact(customerId,
                new ContactRequest("Ещё контакт", null, null, null, false, null)));
        assertThrows(IllegalStateException.class, () -> interactionService.recordCustomerInteraction(customerId, interaction));
        assertThrows(IllegalStateException.class, () -> customerService.update(customerId,
                new UpdateCustomerRequest("Изменить архив", null, null, customerService.get(customerId).version())));
        assertThrows(IllegalStateException.class, () -> customerService.updateContact(customerId, newContact.id(),
                new ContactRequest("Изменить архивный контакт", null, null, null, false, newContact.version())));
        assertEquals(1, interactionService.getCustomerHistory(customerId).size());
        assertEquals(3, customerService.contacts(customerId).size());
    }

    @Test
    void catalogChangesDoNotAlterExistingDealPrices() {
        Fixture fixture = createFixture();
        authenticate(fixture.login());
        var existingItem = dealService.getDeal(fixture.dealId()).items().getFirst();
        String adminLogin = "catalog-admin-" + UUID.randomUUID();
        transaction.executeWithoutResult(status -> {
            EntityManager em = SharedEntityManagerCreator.createSharedEntityManager(context.getBean(EntityManagerFactory.class));
            em.persist(User.builder().login(adminLogin).passwordHash("hash").fullName("Администратор")
                    .role(UserRole.ADMIN).active(true).build());
        });
        authenticate(adminLogin);
        ServiceOffering offering = services.findById(existingItem.serviceId()).orElseThrow();
        context.getBean(ServiceOfferingService.class).update(offering.getId(),
                new OfferingRequest(offering.getName(), offering.getDescription(), new BigDecimal("100.00"), false, offering.getVersion()));
        authenticate(fixture.login());
        assertEquals(new BigDecimal("19.95"), dealService.getDeal(fixture.dealId()).items().getFirst().agreedPrice());
        assertThrows(IllegalArgumentException.class,
                () -> dealService.addItem(fixture.dealId(), 0, offering.getId(), BigDecimal.ONE));
    }

    @Test
    void simultaneousProposalChangeAndClosingCannotBothCommit() throws Exception {
        Fixture fixture = createFixture();
        authenticate(fixture.login());
        UUID id = fixture.dealId();
        Instant now = Instant.now();
        dealService.changeStage(id, 0, 0L, DealStage.PROPOSAL, null);
        interactionService.recordDealInteraction(id, new CreateDealInteractionRequest(
                "EMAIL", "PROPOSAL_PRESENTED", now, "Представлено", null, 0L));
        interactionService.recordDealInteraction(id, new CreateDealInteractionRequest(
                "EMAIL", "CLIENT_ACCEPTED_TERMS", now.plusSeconds(1), "Согласовано", null, 0L));
        long version = deals.findById(id).orElseThrow().getVersion();
        var authentication = SecurityContextHolder.getContext().getAuthentication();
        var edited = new java.util.concurrent.CountDownLatch(1);
        var finish = new java.util.concurrent.CountDownLatch(1);
        try (var pool = java.util.concurrent.Executors.newSingleThreadExecutor()) {
            var change = pool.submit(() -> {
                SecurityContextHolder.getContext().setAuthentication(authentication);
                try {
                    transaction.executeWithoutResult(status -> {
                        dealService.reviseItem(id, version, 1, new BigDecimal("3.00"), new BigDecimal("19.95"), null);
                        edited.countDown();
                        try { if (!finish.await(10, java.util.concurrent.TimeUnit.SECONDS)) throw new IllegalStateException("Тайм-аут проверки"); }
                        catch (InterruptedException e) { Thread.currentThread().interrupt(); throw new IllegalStateException(e); }
                    });
                    return false;
                } catch (RuntimeException expected) {
                    return true;
                } finally {
                    SecurityContextHolder.clearContext();
                }
            });
            try {
                assertTrue(edited.await(10, java.util.concurrent.TimeUnit.SECONDS));
                dealService.changeStage(id, version, 0L, DealStage.WON, null);
            } finally {
                finish.countDown();
            }
            assertTrue(change.get());
        }
        assertEquals(DealStage.WON, deals.findById(id).orElseThrow().getStage());
        assertEquals(new BigDecimal("2.50"), items.findById(new DealItemId(id, 1)).orElseThrow().getQuantity());
    }

    @Test
    void simultaneousArchiveAndCustomerTaskCannotBothCommit() throws Exception {
        Fixture fixture = createFixture();
        authenticate(fixture.login());
        UUID customerId = dealService.getDeal(fixture.dealId()).customerId();
        dealService.changeStage(fixture.dealId(), 0, 0L, DealStage.LOST, "Отказ");
        long version = customerService.get(customerId).version();
        var authentication = SecurityContextHolder.getContext().getAuthentication();
        var archived = new java.util.concurrent.CountDownLatch(1);
        var finish = new java.util.concurrent.CountDownLatch(1);
        try (var pool = java.util.concurrent.Executors.newSingleThreadExecutor()) {
            var archive = pool.submit(() -> {
                SecurityContextHolder.getContext().setAuthentication(authentication);
                try {
                    transaction.executeWithoutResult(status -> {
                        customerService.changeArchiveState(customerId, version, true);
                        archived.countDown();
                        try { if (!finish.await(10, java.util.concurrent.TimeUnit.SECONDS)) throw new IllegalStateException("Тайм-аут проверки"); }
                        catch (InterruptedException e) { Thread.currentThread().interrupt(); throw new IllegalStateException(e); }
                    });
                    return false;
                } catch (RuntimeException expected) {
                    return true;
                } finally {
                    SecurityContextHolder.clearContext();
                }
            });
            try {
                assertTrue(archived.await(10, java.util.concurrent.TimeUnit.SECONDS));
                taskService.create(new CreateTaskRequest(fixture.ownerId(), null, customerId, null,
                        "Действующая задача", Instant.now().plusSeconds(3600), "NORMAL"));
            } finally {
                finish.countDown();
            }
            assertTrue(archive.get());
        }
        assertFalse(customerService.get(customerId).archived());
        assertTrue(taskService.mine().stream().anyMatch(task -> customerId.equals(task.customerId()) && task.status().equals("NEW")));
    }

    @Test
    void changingServiceIncrementsProposalRevisionWithoutChangingPrice() {
        Fixture fixture = createFixture();
        authenticate(fixture.login());
        UUID replacement = transaction.execute(status -> services.save(ServiceOffering.builder()
                .name("Другая услуга").basePrice(new BigDecimal("100.00")).active(true).build()).getId());
        dealService.reviseItem(fixture.dealId(), 0, 1, new BigDecimal("2.50"),
                new BigDecimal("19.95"), null, null, replacement);
        var view = dealService.getDeal(fixture.dealId());
        assertEquals(1, view.proposalRevision());
        assertEquals(replacement, view.items().getFirst().serviceId());
        assertEquals(new BigDecimal("19.95"), view.items().getFirst().agreedPrice());
    }

    @Test
    void simultaneousArchiveAndDealConversionCannotBothCommit() throws Exception {
        Fixture fixture = createFixture();
        LeadFixture lead = createQualifiedLead("Конкурентная организация " + UUID.randomUUID());
        authenticate(fixture.login());
        UUID customerId = dealService.getDeal(fixture.dealId()).customerId();
        dealService.changeStage(fixture.dealId(), 0, 0L, DealStage.LOST, "Отказ");
        long version = customerService.get(customerId).version();
        var archiveAuth = SecurityContextHolder.getContext().getAuthentication();
        var ready = new java.util.concurrent.CountDownLatch(1);
        var finish = new java.util.concurrent.CountDownLatch(1);
        try (var pool = java.util.concurrent.Executors.newSingleThreadExecutor()) {
            var archive = pool.submit(() -> {
                SecurityContextHolder.getContext().setAuthentication(archiveAuth);
                try {
                    transaction.executeWithoutResult(status -> {
                        customerService.changeArchiveState(customerId, version, true);
                        ready.countDown();
                        try { if (!finish.await(10, java.util.concurrent.TimeUnit.SECONDS)) throw new IllegalStateException("Тайм-аут проверки"); }
                        catch (InterruptedException e) { Thread.currentThread().interrupt(); throw new IllegalStateException(e); }
                    });
                    return false;
                } catch (RuntimeException expected) {
                    return true;
                } finally {
                    SecurityContextHolder.clearContext();
                }
            });
            try {
                assertTrue(ready.await(10, java.util.concurrent.TimeUnit.SECONDS));
                authenticate(lead.login());
                var result = leadService.convert(lead.leadId(), ConvertLeadRequest.builder()
                        .customerId(customerId).dealTitle("Новая сделка").expectedVersion(0L).build());
                assertEquals(customerId, result.customerId());
            } finally {
                finish.countDown();
            }
            assertTrue(archive.get());
        }
        authenticate(fixture.login());
        assertFalse(customerService.get(customerId).archived());
    }

    @Test
    void proposalOverflowRollsBackItemAndRevision() {
        Fixture fixture = createFixture();
        authenticate(fixture.login());
        UUID serviceId = transaction.execute(status -> services.save(ServiceOffering.builder()
                .name("Дорогая услуга").basePrice(new BigDecimal("1000.00")).active(true).build()).getId());
        assertThrows(IllegalArgumentException.class, () -> dealService.addItem(fixture.dealId(), 0, serviceId,
                new BigDecimal("9999999999.99")));
        assertEquals(1, items.findAllByIdDealIdAndDeletedFalseOrderByIdPositionNo(fixture.dealId()).size());
        assertEquals(0, deals.findById(fixture.dealId()).orElseThrow().getProposalRevision());
    }

    @Test
    void executorSeesOnlyNecessaryContextOfAssignedTask() {
        Fixture fixture = createFixture();
        String executorLogin = "executor-" + UUID.randomUUID();
        UUID executorId = transaction.execute(status -> {
            EntityManager em = SharedEntityManagerCreator.createSharedEntityManager(context.getBean(EntityManagerFactory.class));
            User executor = User.builder().login(executorLogin).passwordHash("hash").fullName("Исполнитель")
                    .role(UserRole.EXECUTOR).active(true).build();
            em.persist(executor);
            return executor.getId();
        });
        authenticate(fixture.login());
        UUID customerId = dealService.getDeal(fixture.dealId()).customerId();
        var task = taskService.create(new CreateTaskRequest(executorId, null, null, fixture.dealId(),
                "Оценить требования", Instant.now().plusSeconds(3600), "NORMAL"));
        authenticate(executorLogin);
        assertEquals("Организация", taskService.context(task.id()).organizationName());
        assertEquals("Представитель", taskService.context(task.id()).contactName());
        assertThrows(AccessDeniedException.class, () -> customerService.get(customerId));
    }

    @Test
    void taskReassignmentRequiresReasonAndChangesAssigneeAccess() {
        Fixture fixture = createFixture();
        String executorLogin = "executor-reassigned-" + UUID.randomUUID();
        UUID executorId = transaction.execute(status -> {
            EntityManager em = SharedEntityManagerCreator.createSharedEntityManager(context.getBean(EntityManagerFactory.class));
            User executor = User.builder().login(executorLogin).passwordHash("hash").fullName("Исполнитель")
                    .role(UserRole.EXECUTOR).active(true).build();
            em.persist(executor);
            return executor.getId();
        });
        authenticate(fixture.login());
        var task = taskService.create(new CreateTaskRequest(fixture.ownerId(), null, null, fixture.dealId(),
                "Задача", Instant.now().plusSeconds(3600), "NORMAL"));
        assertThrows(IllegalArgumentException.class, () -> taskService.reassign(task.id(), task.version(), executorId, " "));
        taskService.reassign(task.id(), task.version(), executorId, "Передача специалисту");
        assertThrows(AccessDeniedException.class, () -> taskService.context(task.id()));
        authenticate(executorLogin);
        assertEquals(task.id(), taskService.mine().stream().filter(t -> t.id().equals(task.id())).findFirst().orElseThrow().id());
        assertEquals("Организация", taskService.context(task.id()).organizationName());
    }

    @Test
    void losingDealRequiresReasonAndPreventsChangingItsItems() {
        Fixture fixture = createFixture();
        authenticate(fixture.login());
        assertThrows(IllegalArgumentException.class,
                () -> dealService.changeStage(fixture.dealId(), 0, deals.findById(fixture.dealId()).orElseThrow().getProposalRevision(), DealStage.LOST, " "));
        assertEquals(DealStage.DISCOVERY, deals.findById(fixture.dealId()).orElseThrow().getStage());

        dealService.changeStage(fixture.dealId(), 0, deals.findById(fixture.dealId()).orElseThrow().getProposalRevision(), DealStage.LOST, "Заказчик отказался");
        Deal closed = deals.findById(fixture.dealId()).orElseThrow();
        assertEquals(DealStage.LOST, closed.getStage());
        assertEquals("Заказчик отказался", closed.getLossReason());
        assertTrue(closed.getClosedAt() != null);
        assertThrows(IllegalStateException.class, () -> dealService.removeItem(fixture.dealId(), closed.getVersion(), 1));
        assertEquals(1, items.findAllByIdDealIdAndDeletedFalseOrderByIdPositionNo(fixture.dealId()).size());
    }

    @Test
    void managerCannotChangeAnotherManagersDeal() {
        Fixture fixture = createFixture();
        String anotherLogin = "other-" + UUID.randomUUID();
        transaction.executeWithoutResult(status -> {
            EntityManager em = SharedEntityManagerCreator.createSharedEntityManager(context.getBean(EntityManagerFactory.class));
            em.persist(User.builder().login(anotherLogin).passwordHash("hash").fullName("Другой менеджер")
                    .role(UserRole.MANAGER).active(true).build());
        });
        authenticate(anotherLogin);

        assertThrows(AccessDeniedException.class,
                () -> dealService.changeStage(fixture.dealId(), 0, deals.findById(fixture.dealId()).orElseThrow().getProposalRevision(), DealStage.PROPOSAL, null));
        assertThrows(AccessDeniedException.class, () -> dealService.getDeal(fixture.dealId()));
        assertEquals(DealStage.DISCOVERY, deals.findById(fixture.dealId()).orElseThrow().getStage());
    }

    @Test
    void requiresAuthenticatedActiveUserWithCommercialPermissions() {
        Fixture fixture = createFixture();
        assertThrows(AuthenticationCredentialsNotFoundException.class, () -> dealService.getDeal(fixture.dealId()));

        String executorLogin = "executor-" + UUID.randomUUID();
        String blockedLogin = "blocked-" + UUID.randomUUID();
        transaction.executeWithoutResult(status -> {
            EntityManager em = SharedEntityManagerCreator.createSharedEntityManager(context.getBean(EntityManagerFactory.class));
            em.persist(User.builder().login(executorLogin).passwordHash("hash").fullName("Исполнитель")
                    .role(UserRole.EXECUTOR).active(true).build());
            em.persist(User.builder().login(blockedLogin).passwordHash("hash").fullName("Заблокированный")
                    .role(UserRole.MANAGER).active(false).build());
        });
        authenticate(executorLogin);
        assertThrows(AccessDeniedException.class, () -> dealService.getDeal(fixture.dealId()));
        authenticate(blockedLogin);
        assertThrows(AuthenticationCredentialsNotFoundException.class, () -> dealService.getDeal(fixture.dealId()));
    }

    @Test
    void managerReadsOnlyOwnDealAndItsProposalAsDto() {
        Fixture fixture = createFixture();
        authenticate(fixture.login());

        var view = dealService.getDeal(fixture.dealId());
        assertEquals(fixture.dealId(), view.id());
        assertEquals(new BigDecimal("49.87"), view.proposalAmount());
        assertEquals(new BigDecimal("19.95"), view.items().getFirst().agreedPrice());
        assertEquals(fixture.dealId(), dealService.getMyActiveDeals().getFirst().id());
    }

    @Test
    void changingItemsChecksDealVersionAndAuditsAgreedPriceAndReason() {
        Fixture fixture = createFixture();
        authenticate(fixture.login());
        UUID offeringId = transaction.execute(status -> services.save(ServiceOffering.builder()
                .name("Дополнительная услуга").basePrice(new BigDecimal("10.00")).active(true).build()).getId());

        dealService.addItem(fixture.dealId(), 0, offeringId, BigDecimal.ONE);
        Deal updated = deals.findById(fixture.dealId()).orElseThrow();
        assertTrue(updated.getVersion() > 0);
        assertEquals(2, items.findAllByIdDealIdAndDeletedFalseOrderByIdPositionNo(fixture.dealId()).size());
        assertThrows(IllegalStateException.class,
                () -> dealService.addItem(fixture.dealId(), 0, offeringId, BigDecimal.ONE));
        assertEquals(2, items.findAllByIdDealIdAndDeletedFalseOrderByIdPositionNo(fixture.dealId()).size());

        long before = audit.count();
        dealService.reviseItem(fixture.dealId(), updated.getVersion(), 2, new BigDecimal("2.00"),
                new BigDecimal("12.00"), "Согласовано с заказчиком");
        assertEquals(before + 4, audit.count());
        assertEquals(new BigDecimal("24.00"), items.findAllByIdDealIdAndDeletedFalseOrderByIdPositionNo(fixture.dealId()).getLast().getAmount());
    }

    @Test
    void deletingItemPreservesHistoryAndPositionNumber() {
        Fixture fixture = createFixture();
        authenticate(fixture.login());
        long auditBefore = audit.count();

        assertEquals(new BigDecimal("0.00"), dealService.removeItem(fixture.dealId(), 0, 1));
        DealItem deleted = items.findById(new DealItemId(fixture.dealId(), 1)).orElseThrow();
        assertTrue(deleted.isDeleted());
        assertTrue(items.findAllByIdDealIdAndDeletedFalseOrderByIdPositionNo(fixture.dealId()).isEmpty());
        assertEquals(auditBefore + 2, audit.count());
        var deletion = audit.findAll().stream()
                .filter(entry -> fixture.dealId().equals(entry.getObjectId()) && "item.1.deleted".equals(entry.getAttribute()))
                .findFirst().orElseThrow();
        assertEquals(fixture.ownerId(), deletion.getActor().getId());
        assertEquals("false", deletion.getOldValue());
        assertEquals("true", deletion.getNewValue());

        long version = deals.findById(fixture.dealId()).orElseThrow().getVersion();
        assertThrows(IllegalStateException.class,
                () -> dealService.changeStage(fixture.dealId(), version, deals.findById(fixture.dealId()).orElseThrow().getProposalRevision(), DealStage.PROPOSAL, null));
        UUID serviceId = transaction.execute(status -> services.save(ServiceOffering.builder()
                .name("Новая позиция").basePrice(BigDecimal.TEN).active(true).build()).getId());
        dealService.addItem(fixture.dealId(), version, serviceId, BigDecimal.ONE);
        assertEquals(2, items.findAllByIdDealIdAndDeletedFalseOrderByIdPositionNo(fixture.dealId()).getFirst().getId().getPositionNo());
        assertTrue(items.findById(new DealItemId(fixture.dealId(), 1)).orElseThrow().isDeleted());
        assertThrows(RuntimeException.class, () -> items.deleteById(new DealItemId(fixture.dealId(), 1)));
        assertThrows(UnsupportedOperationException.class, () -> items.deleteAllInBatch());
        assertTrue(items.findById(new DealItemId(fixture.dealId(), 1)).isPresent());
    }

    @Test
    void leaderReassignsDealAndNotifiesNewManagerWithoutChangingCustomerOwner() {
        Fixture fixture = createFixture();
        UUID newOwnerId = transaction.execute(status -> {
            EntityManager em = SharedEntityManagerCreator.createSharedEntityManager(context.getBean(EntityManagerFactory.class));
            User newOwner = User.builder().login("new-" + UUID.randomUUID()).passwordHash("hash")
                    .fullName("Новый менеджер").role(UserRole.MANAGER).active(true).build();
            em.persist(newOwner);
            return newOwner.getId();
        });
        authenticate(fixture.login());
        assertThrows(AccessDeniedException.class, () -> dealService.reassign(fixture.dealId(), 0, newOwnerId));

        authenticate(fixture.leaderLogin());
        long notificationCount = notifications.count();
        long auditCount = audit.count();
        dealService.reassign(fixture.dealId(), 0, newOwnerId);

        UUID ownerId = transaction.execute(status -> deals.findById(fixture.dealId()).orElseThrow().getOwner().getId());
        UUID customerOwnerId = transaction.execute(status -> deals.findById(fixture.dealId()).orElseThrow().getCustomer().getOwner().getId());
        assertEquals(newOwnerId, ownerId);
        assertEquals(fixture.ownerId(), customerOwnerId);
        assertEquals(notificationCount + 1, notifications.count());
        assertEquals(auditCount + 1, audit.count());
    }

    @Test
    void editingDealChecksCustomerContactAndAuditsChanges() {
        Fixture fixture = createFixture();
        Fixture other = createFixture();
        authenticate(fixture.login());
        UUID contactId = dealService.getDeal(fixture.dealId()).contactId();
        UUID otherContactId = transaction.execute(status -> deals.findById(other.dealId()).orElseThrow().getContact().getId());
        long auditBefore = audit.count();

        assertThrows(IllegalArgumentException.class,
                () -> dealService.updateDetails(fixture.dealId(), 0, "Новое название", otherContactId, null));
        assertEquals("Сделка", dealService.getDeal(fixture.dealId()).title());

        LocalDate plannedDate = LocalDate.of(2027, 1, 15);
        dealService.updateDetails(fixture.dealId(), 0, "Новое название", contactId, plannedDate);
        var updated = dealService.getDeal(fixture.dealId());
        assertEquals("Новое название", updated.title());
        assertEquals(plannedDate, updated.plannedClose());
        assertEquals(auditBefore + 2, audit.count());
    }

    @Test
    void leadLifecycleCreatesFirstContactAndChecksQualification() {
        Fixture fixture = createFixture();
        Fixture other = createFixture();
        authenticate(fixture.login());
        String domain = UUID.randomUUID() + ".test";
        var lead = leadService.create(new CreateLeadRequest("Организация " + UUID.randomUUID(), "Контакт",
                null, "person@" + domain, "PHONE", "Разработка", false));
        assertEquals("NEW", lead.status());
        var matches = leadService.findRegistrationMatches(new CreateLeadRequest("Другая " + UUID.randomUUID(), "Контакт",
                null, "other@" + domain, "EMAIL", "Другая потребность", false));
        assertTrue(matches.leads().stream().anyMatch(match -> match.id().equals(lead.id())));
        assertTrue(taskService.mine().stream().anyMatch(t -> lead.id().equals(t.leadId())));
        assertThrows(IllegalStateException.class, () -> leadService.changeStatus(
                lead.id(), lead.version(), "QUALIFIED", null, true, true));
        leadService.recordContact(lead.id(), new RecordLeadContactRequest("CALL", Instant.now(),
                "Не дозвонился", null, false, lead.version()));
        assertEquals("NEW", context.getBean(LeadRepository.class).findById(lead.id()).orElseThrow().getStatus());
        leadService.recordContact(lead.id(), new RecordLeadContactRequest("CALL", Instant.now(),
                "Связались", null, true, lead.version()));
        Lead contacted = context.getBean(LeadRepository.class).findById(lead.id()).orElseThrow();
        assertEquals("CONTACTED", contacted.getStatus());
        assertThrows(IllegalStateException.class, () -> leadService.changeStatus(lead.id(), contacted.getVersion(),
                "QUALIFIED", null, true, false));

        authenticate(fixture.leaderLogin());
        leadService.assign(lead.id(), contacted.getVersion(), other.ownerId(), "Передача обращения");
        authenticate(other.login());
        assertTrue(taskService.mine().stream().anyMatch(t -> lead.id().equals(t.leadId())));
        Lead assigned = context.getBean(LeadRepository.class).findById(lead.id()).orElseThrow();
        leadService.changeStatus(lead.id(), assigned.getVersion(), "QUALIFIED", null, true, true);
        assertEquals("QUALIFIED", context.getBean(LeadRepository.class).findById(lead.id()).orElseThrow().getStatus());
    }

    @Test
    void reassignmentConflictsWithConcurrentContactByFormerManager() throws Exception {
        Fixture fixture = createFixture();
        Fixture other = createFixture();
        authenticate(fixture.login());
        var lead = leadService.create(new CreateLeadRequest("Новая " + UUID.randomUUID(), "Контакт", null,
                "contact@" + UUID.randomUUID() + ".test", "EMAIL", "Услуга", false));
        var previousAuth = SecurityContextHolder.getContext().getAuthentication();
        var ready = new java.util.concurrent.CountDownLatch(1);
        var finish = new java.util.concurrent.CountDownLatch(1);
        try (var pool = java.util.concurrent.Executors.newSingleThreadExecutor()) {
            var contact = pool.submit(() -> {
                SecurityContextHolder.getContext().setAuthentication(previousAuth);
                try {
                    transaction.executeWithoutResult(status -> {
                        leadService.recordContact(lead.id(), new RecordLeadContactRequest("CALL", Instant.now(),
                                "Попытка связи", null, false, lead.version()));
                        ready.countDown();
                        try { if (!finish.await(10, java.util.concurrent.TimeUnit.SECONDS)) throw new IllegalStateException("Тайм-аут проверки"); }
                        catch (InterruptedException e) { Thread.currentThread().interrupt(); throw new IllegalStateException(e); }
                    });
                    return false;
                } catch (RuntimeException expected) {
                    return true;
                } finally {
                    SecurityContextHolder.clearContext();
                }
            });
            try {
                assertTrue(ready.await(10, java.util.concurrent.TimeUnit.SECONDS));
                authenticate(fixture.leaderLogin());
                leadService.assign(lead.id(), lead.version(), other.ownerId(), "Передача обращения");
            } finally {
                finish.countDown();
            }
            assertTrue(contact.get());
        }
        authenticate(other.login());
        assertTrue(leadService.history(lead.id()).isEmpty());
    }

    @Test
    void convertsQualifiedLeadAndPreservesOriginalRecord() {
        LeadFixture fixture = createQualifiedLead("Компания " + UUID.randomUUID());
        authenticate(fixture.login());
        long beforeAudit = audit.count();

        var result = leadService.convert(fixture.leadId(), ConvertLeadRequest.builder()
                .dealTitle("Разработка").expectedVersion(0L).build());

        assertEquals(fixture.leadId(), result.leadId());
        assertTrue(result.customerId() != null && result.contactId() != null && result.dealId() != null);
        Lead lead = context.getBean(LeadRepository.class).findById(fixture.leadId()).orElseThrow();
        assertEquals("CONVERTED", lead.getStatus());
        assertEquals(result.customerId(), lead.getConvertedCustomer().getId());
        assertEquals(result.dealId(), lead.getConvertedDeal().getId());
        Deal deal = deals.findById(result.dealId()).orElseThrow();
        assertEquals(DealStage.DISCOVERY, deal.getStage());
        assertEquals(fixture.ownerId(), deal.getOwner().getId());
        assertEquals(beforeAudit + 1, audit.count());
        assertThrows(IllegalStateException.class, () -> leadService.convert(fixture.leadId(), ConvertLeadRequest.builder()
                .dealTitle("Повтор").expectedVersion(lead.getVersion()).build()));
    }

    @Test
    void conversionFindsArchivedCustomerAndRequiresRestoration() {
        String organization = "Архивная компания " + UUID.randomUUID();
        LeadFixture fixture = createQualifiedLead(organization);
        UUID customerId = transaction.execute(status -> {
            EntityManager em = SharedEntityManagerCreator.createSharedEntityManager(context.getBean(EntityManagerFactory.class));
            Customer customer = Customer.builder().owner(em.find(User.class, fixture.ownerId())).name(organization).build();
            em.persist(customer);
            return customer.getId();
        });
        authenticate(fixture.login());
        customerService.changeArchiveState(customerId, 0, true);
        assertTrue(leadService.findConversionCandidates(fixture.leadId()).getFirst().archived());
        assertThrows(IllegalStateException.class, () -> leadService.convert(fixture.leadId(), ConvertLeadRequest.builder()
                .customerId(customerId).dealTitle("Сделка").expectedVersion(0L).build()));
        assertThrows(IllegalStateException.class, () -> leadService.convert(fixture.leadId(), ConvertLeadRequest.builder()
                .confirmNewCustomerDespiteMatches(true).dealTitle("Сделка").expectedVersion(0L).build()));
        customerService.changeArchiveState(customerId, customerService.get(customerId).version(), false);
        assertEquals(customerId, leadService.convert(fixture.leadId(), ConvertLeadRequest.builder()
                .customerId(customerId).dealTitle("Сделка").expectedVersion(0L).build()).customerId());
    }

    @Test
    void warnsAboutPossibleDuplicateAndAllowsSelectingExistingCustomer() {
        String organization = "Компания " + UUID.randomUUID();
        LeadFixture fixture = createQualifiedLead(organization);
        UUID existingId = transaction.execute(status -> {
            EntityManager em = SharedEntityManagerCreator.createSharedEntityManager(context.getBean(EntityManagerFactory.class));
            User owner = em.find(User.class, fixture.ownerId());
            Customer customer = Customer.builder().owner(owner).name("  " + organization.toUpperCase() + "  ").build();
            em.persist(customer);
            return customer.getId();
        });
        authenticate(fixture.login());

        assertEquals(existingId, leadService.findConversionCandidates(fixture.leadId()).getFirst().id());
        assertThrows(IllegalStateException.class, () -> leadService.convert(fixture.leadId(), ConvertLeadRequest.builder()
                .dealTitle("Сделка").expectedVersion(0L).build()));
        var result = leadService.convert(fixture.leadId(), ConvertLeadRequest.builder().customerId(existingId)
                .dealTitle("Сделка").expectedVersion(0L).build());
        assertEquals(existingId, result.customerId());
    }

    @Test
    void findsPossibleCustomersByNormalizedEmailPhoneAndDomain() {
        LeadFixture fixture = createQualifiedLead("Уникальная организация " + UUID.randomUUID());
        Set<UUID> expected = transaction.execute(status -> {
            EntityManager em = SharedEntityManagerCreator.createSharedEntityManager(context.getBean(EntityManagerFactory.class));
            User owner = em.find(User.class, fixture.ownerId());
            Customer emailCustomer = Customer.builder().owner(owner).name("По почте").build();
            Customer phoneCustomer = Customer.builder().owner(owner).name("По телефону").build();
            Customer domainCustomer = Customer.builder().owner(owner).name("По домену").domain("EXAMPLE.ORG").build();
            em.persist(emailCustomer);
            em.persist(phoneCustomer);
            em.persist(domainCustomer);
            em.persist(ContactPerson.builder().customer(emailCustomer).fullName("Первый")
                    .email(" ADMIN@example.org ").build());
            em.persist(ContactPerson.builder().customer(phoneCustomer).fullName("Второй")
                    .phone("+375 (29) 123-45-67").build());
            em.createNativeQuery("update lead set email = 'admin@EXAMPLE.org', phone = '+375291234567' where id = :id")
                    .setParameter("id", fixture.leadId()).executeUpdate();
            return Set.of(emailCustomer.getId(), phoneCustomer.getId(), domainCustomer.getId());
        });
        authenticate(fixture.login());

        Set<UUID> found = leadService.findConversionCandidates(fixture.leadId()).stream()
                .map(match -> match.id()).collect(Collectors.toSet());
        assertEquals(expected, found);
    }

    @Test
    void failedConversionRollsBackNewCustomerContactAndLeadChange() {
        LeadFixture fixture = createQualifiedLead("Организация " + UUID.randomUUID());
        transaction.executeWithoutResult(status -> {
            EntityManager em = SharedEntityManagerCreator.createSharedEntityManager(context.getBean(EntityManagerFactory.class));
            User owner = em.find(User.class, fixture.ownerId());
            Customer customer = Customer.builder().owner(owner).name("Существующий").build();
            em.persist(customer);
            Lead lead = em.find(Lead.class, fixture.leadId());
            deals.save(Deal.builder().owner(owner).customer(customer).lead(lead).title("Другая сделка").build());
        });
        authenticate(fixture.login());
        long customerCount = context.getBean(CustomerRepository.class).count();
        long contactCount = context.getBean(ContactPersonRepository.class).count();
        long dealCount = deals.count();
        long auditCount = audit.count();

        assertThrows(RuntimeException.class, () -> leadService.convert(fixture.leadId(), ConvertLeadRequest.builder()
                .dealTitle("Конверсия").expectedVersion(0L).build()));
        assertEquals(customerCount, context.getBean(CustomerRepository.class).count());
        assertEquals(contactCount, context.getBean(ContactPersonRepository.class).count());
        assertEquals(dealCount, deals.count());
        assertEquals(auditCount, audit.count());
        assertEquals("QUALIFIED", context.getBean(LeadRepository.class).findById(fixture.leadId()).orElseThrow().getStatus());
    }

    @Test
    void conversionRejectsWrongStatusAndAnotherManager() {
        LeadFixture fixture = createQualifiedLead("Компания " + UUID.randomUUID());
        LeadFixture another = createQualifiedLead("Другая " + UUID.randomUUID());
        authenticate(another.login());
        var request = ConvertLeadRequest.builder().dealTitle("Сделка").expectedVersion(0L).build();
        assertThrows(AccessDeniedException.class, () -> leadService.convert(fixture.leadId(), request));

        transaction.executeWithoutResult(status -> {
            EntityManager em = SharedEntityManagerCreator.createSharedEntityManager(context.getBean(EntityManagerFactory.class));
            em.createNativeQuery("update lead set status = 'NEW' where id = :id")
                    .setParameter("id", fixture.leadId()).executeUpdate();
        });
        authenticate(fixture.login());
        assertThrows(IllegalStateException.class, () -> leadService.convert(fixture.leadId(), request));
        assertEquals("NEW", context.getBean(LeadRepository.class).findById(fixture.leadId()).orElseThrow().getStatus());
    }

    @Test
    void notificationsAreVisibleOnlyToTheirRecipientAndReadingIsIdempotent() {
        Fixture fixture = createFixture();
        UUID[] ids = transaction.execute(status -> {
            EntityManager em = SharedEntityManagerCreator.createSharedEntityManager(context.getBean(EntityManagerFactory.class));
            User recipient = em.find(User.class, fixture.ownerId());
            User another = User.builder().login("notice-" + UUID.randomUUID()).passwordHash("hash")
                    .fullName("Другой").role(UserRole.MANAGER).active(true).build();
            em.persist(another);
            Notification own = notifications.save(new Notification(recipient, UUID.randomUUID(), "TEST", "Своё", Instant.now()));
            Notification other = notifications.save(new Notification(another, UUID.randomUUID(), "TEST", "Чужое", Instant.now()));
            return new UUID[]{own.getId(), other.getId()};
        });
        authenticate(fixture.login());

        assertEquals(1, notificationService.getMyNotifications().size());
        assertEquals(ids[0], notificationService.getMyNotifications().getFirst().id());
        assertThrows(IllegalArgumentException.class, () -> notificationService.markRead(ids[1]));
        notificationService.markRead(ids[0]);
        notificationService.markRead(ids[0]);
        assertTrue(notificationService.getMyNotifications().getFirst().read());
        assertFalse(notifications.findById(ids[1]).orElseThrow().isRead());
    }

    @Test
    void dealInteractionsKeepHistoryAndEnforceOwnership() {
        Fixture fixture = createFixture();
        Fixture other = createFixture();
        authenticate(fixture.login());
        var request = new CreateDealInteractionRequest("MEETING", "PROPOSAL_PRESENTED", Instant.now(),
                "Предложение представлено", "Обсуждение завершено", 0L);

        var created = interactionService.recordDealInteraction(fixture.dealId(), request);
        assertEquals(fixture.ownerId(), created.authorId());
        assertEquals("PROPOSAL_PRESENTED", created.outcome());
        assertEquals(created.id(), interactionService.getDealHistory(fixture.dealId()).getFirst().id());

        authenticate(other.login());
        assertThrows(AccessDeniedException.class, () -> interactionService.getDealHistory(fixture.dealId()));
        assertThrows(AccessDeniedException.class, () -> interactionService.recordDealInteraction(fixture.dealId(), request));
    }

    private LeadFixture createQualifiedLead(String organization) {
        return transaction.execute(status -> {
            EntityManager em = SharedEntityManagerCreator.createSharedEntityManager(context.getBean(EntityManagerFactory.class));
            String login = "lead-owner-" + UUID.randomUUID();
            User owner = User.builder().login(login).passwordHash("hash").fullName("Менеджер")
                    .role(UserRole.MANAGER).active(true).build();
            em.persist(owner);
            UUID id = UUID.randomUUID();
            em.createNativeQuery("""
                            insert into lead (id, owner_id, organization_name, contact_name, source, need, status, created_at, version)
                            values (:id, :ownerId, :name, 'Представитель', 'OTHER', 'Разработка', 'QUALIFIED', current_timestamp, 0)
                            """)
                    .setParameter("id", id).setParameter("ownerId", owner.getId()).setParameter("name", organization)
                    .executeUpdate();
            return new LeadFixture(id, owner.getId(), login);
        });
    }

    private record LeadFixture(UUID leadId, UUID ownerId, String login) { }

    @Test
    void fullSpringContextAuthenticatesCommandsAndRevokesSession() throws Exception {
        var generator = KeyPairGenerator.getInstance("RSA");
        generator.initialize(2048);
        var keyPair = generator.generateKeyPair();
        Path publicKey = Files.createTempFile("crm-public-", ".pem");
        Path privateKey = Files.createTempFile("crm-private-", ".pem");
        String oldPublic = System.getProperty("jwt.publicKeyPath");
        String oldPrivate = System.getProperty("jwt.privateKeyPath");
        try {
            Files.writeString(publicKey, pem("PUBLIC KEY", keyPair.getPublic().getEncoded()));
            Files.writeString(privateKey, pem("PRIVATE KEY", keyPair.getPrivate().getEncoded()));
            System.setProperty("jwt.publicKeyPath", publicKey.toString());
            System.setProperty("jwt.privateKeyPath", privateKey.toString());

            String login = "tcp-" + UUID.randomUUID();
            UUID dealId = transaction.execute(status -> {
                EntityManager em = SharedEntityManagerCreator.createSharedEntityManager(context.getBean(EntityManagerFactory.class));
                User user = User.builder().login(login).passwordHash(new BCryptPasswordEncoder().encode("test-password"))
                        .fullName("Менеджер").role(UserRole.MANAGER).active(true).build();
                em.persist(user);
                Customer customer = Customer.builder().owner(user).name("Заказчик").build();
                em.persist(customer);
                return deals.save(Deal.builder().owner(user).customer(customer).title("TCP-сделка").build()).getId();
            });

            try (var fullContext = new AnnotationConfigApplicationContext("crm.server")) {
                Framework framework = fullContext.getBean(Framework.class);
                assertEquals(401, framework.handle(new RequestFrame(RequestMethod.POST, "/auth/login",
                        "{\"login\":\"" + login + "\",\"password\":\"wrong\"}", null)).getStatus());
                assertEquals(400, framework.handle(new RequestFrame(RequestMethod.POST, "/auth/login",
                        "{\"login\":\"\",\"password\":\"\"}", null)).getStatus());
                var loginResponse = framework.handle(new RequestFrame(RequestMethod.POST, "/auth/login",
                        "{\"login\":\"" + login + "\",\"password\":\"test-password\"}", null));
                assertEquals(200, loginResponse.getStatus());
                String token = ((LoginResponse) loginResponse.getBody()).token();
                assertEquals(401, framework.handle(new RequestFrame(RequestMethod.GET, "/auth/me", null, null)).getStatus());
                var profile = framework.handle(new RequestFrame(RequestMethod.GET, "/auth/me", null, token));
                assertEquals(200, profile.getStatus());
                var current = (crm.common.dto.auth.CurrentUserView) profile.getBody();
                assertEquals(login, current.login());
                assertEquals("Менеджер", current.fullName());
                assertEquals("MANAGER", current.role());
                var json = fullContext.getBean(com.fasterxml.jackson.databind.ObjectMapper.class).valueToTree(current);
                assertEquals(Set.of("id", "login", "fullName", "role"),
                        java.util.stream.StreamSupport.stream(((Iterable<String>) () -> json.fieldNames()).spliterator(), false)
                                .collect(Collectors.toSet()));

                String uniqueStaff = UUID.randomUUID().toString();
                var staffIds = transaction.execute(status -> {
                    EntityManager em = SharedEntityManagerCreator.createSharedEntityManager(context.getBean(EntityManagerFactory.class));
                    User manager = User.builder().login("directory-manager-" + uniqueStaff).passwordHash("hash")
                            .fullName("Справочник менеджер").role(UserRole.MANAGER).active(true).build();
                    User leader = User.builder().login("directory-leader-" + uniqueStaff).passwordHash("hash")
                            .fullName("Справочник руководитель").role(UserRole.TEAM_LEAD).active(true).build();
                    User executor = User.builder().login("directory-executor-" + uniqueStaff).passwordHash("hash")
                            .fullName("Справочник исполнитель").role(UserRole.EXECUTOR).active(true).build();
                    User blocked = User.builder().login("directory-blocked-" + uniqueStaff).passwordHash("hash")
                            .fullName("Справочник заблокированный").role(UserRole.MANAGER).active(false).build();
                    User admin = User.builder().login("directory-admin-" + uniqueStaff).passwordHash("hash")
                            .fullName("Справочник администратор").role(UserRole.ADMIN).active(true).build();
                    for (User user : List.of(manager, leader, executor, blocked, admin)) em.persist(user);
                    return List.of(manager.getId(), leader.getId(), executor.getId(), blocked.getId(), admin.getId());
                });
                assertEquals(403, framework.handle(new RequestFrame(RequestMethod.GET, "/staff/managers", null, token)).getStatus());
                var assignees = framework.handle(new RequestFrame(RequestMethod.GET, "/staff/task-assignees", null, token));
                assertEquals(200, assignees.getStatus());
                var visibleStaff = ((List<?>) assignees.getBody()).stream()
                        .map(crm.common.dto.user.StaffView.class::cast).toList();
                Set<UUID> visibleIds = visibleStaff.stream().map(crm.common.dto.user.StaffView::id).collect(Collectors.toSet());
                assertTrue(visibleIds.containsAll(staffIds.subList(0, 3)));
                assertFalse(visibleIds.contains(staffIds.get(3)));
                assertFalse(visibleIds.contains(staffIds.get(4)));
                var staffJson = fullContext.getBean(com.fasterxml.jackson.databind.ObjectMapper.class).valueToTree(visibleStaff.getFirst());
                assertEquals(Set.of("id", "login", "fullName", "role"),
                        java.util.stream.StreamSupport.stream(((Iterable<String>) () -> staffJson.fieldNames()).spliterator(), false)
                                .collect(Collectors.toSet()));

                transaction.executeWithoutResult(status -> {
                    EntityManager em = SharedEntityManagerCreator.createSharedEntityManager(context.getBean(EntityManagerFactory.class));
                    em.createNativeQuery("update crm_user set role = 'TEAM_LEAD', version = version + 1 where login = :login")
                            .setParameter("login", login).executeUpdate();
                });
                assertEquals("TEAM_LEAD", ((crm.common.dto.auth.CurrentUserView) framework.handle(
                        new RequestFrame(RequestMethod.GET, "/auth/me", null, token)).getBody()).role());
                var managers = framework.handle(new RequestFrame(RequestMethod.GET, "/staff/managers", null, token));
                assertEquals(200, managers.getStatus());
                var managersList = ((List<?>) managers.getBody()).stream().map(crm.common.dto.user.StaffView.class::cast).toList();
                assertTrue(managersList.stream().anyMatch(user -> user.id().equals(staffIds.get(0))));
                assertTrue(managersList.stream().allMatch(user -> user.role().equals("MANAGER")));
                assertTrue(managersList.stream().noneMatch(user -> user.id().equals(staffIds.get(3))));
                assertEquals(200, framework.handle(new RequestFrame(RequestMethod.GET, "/staff/task-assignees", null, token)).getStatus());
                transaction.executeWithoutResult(status -> {
                    EntityManager em = SharedEntityManagerCreator.createSharedEntityManager(context.getBean(EntityManagerFactory.class));
                    em.createNativeQuery("update crm_user set active = false, version = version + 1 where id = :id")
                            .setParameter("id", staffIds.get(0)).executeUpdate();
                });
                var refreshedManagers = framework.handle(new RequestFrame(RequestMethod.GET, "/staff/managers", null, token));
                assertTrue(((List<?>) refreshedManagers.getBody()).stream().map(crm.common.dto.user.StaffView.class::cast)
                        .noneMatch(user -> user.id().equals(staffIds.get(0))));
                UUID unassignedLeadId = UUID.randomUUID();
                transaction.executeWithoutResult(status -> {
                    EntityManager em = SharedEntityManagerCreator.createSharedEntityManager(context.getBean(EntityManagerFactory.class));
                    em.createNativeQuery("""
                            insert into lead (id, organization_name, contact_name, source, need, status, created_at, version)
                            values (:id, 'Организация', 'Представитель', 'OTHER', 'Потребность', 'NEW', current_timestamp, 0)
                            """).setParameter("id", unassignedLeadId).executeUpdate();
                });
                assertEquals(400, framework.handle(new RequestFrame(RequestMethod.PUT,
                        "/leads/" + unassignedLeadId + "/owner",
                        "{\"managerId\":\"" + staffIds.get(0) + "\",\"expectedVersion\":0}", token,
                        java.util.Map.of("requestId", UUID.randomUUID().toString()))).getStatus());
                assertEquals(400, framework.handle(new RequestFrame(RequestMethod.POST, "/tasks",
                        "{\"assigneeId\":\"" + staffIds.get(0) + "\",\"dealId\":\"" + dealId
                                + "\",\"title\":\"Задача\",\"dueAt\":\"2027-01-01T00:00:00Z\",\"priority\":\"NORMAL\"}", token,
                        java.util.Map.of("requestId", UUID.randomUUID().toString()))).getStatus());
                transaction.executeWithoutResult(status -> {
                    EntityManager em = SharedEntityManagerCreator.createSharedEntityManager(context.getBean(EntityManagerFactory.class));
                    em.createNativeQuery("update crm_user set role = 'MANAGER', version = version + 1 where login = :login")
                            .setParameter("login", login).executeUpdate();
                });
                assertEquals(200, framework.handle(new RequestFrame(RequestMethod.GET, "/deals/" + dealId, null, token)).getStatus());
                assertEquals(401, framework.handle(new RequestFrame(RequestMethod.GET, "/deals/" + dealId, null, null)).getStatus());
                assertEquals(401, framework.handle(new RequestFrame(RequestMethod.GET, "/deals/" + dealId, null, token + "x")).getStatus());

                String requestId = UUID.randomUUID().toString();
                String path = "/deals/" + dealId;
                String body = "{\"title\":\"Обновлённая сделка\",\"expectedVersion\":0}";
                RequestFrame command = new RequestFrame(RequestMethod.PUT, path, body, token, java.util.Map.of("requestId", requestId));
                assertEquals(400, framework.handle(new RequestFrame(RequestMethod.PUT, path, body, token)).getStatus());
                var start = new java.util.concurrent.CountDownLatch(1);
                try (var pool = java.util.concurrent.Executors.newFixedThreadPool(2)) {
                    var first = pool.submit(() -> { start.await(); return framework.handle(command); });
                    var second = pool.submit(() -> { start.await(); return framework.handle(command); });
                    start.countDown();
                    assertEquals(204, first.get().getStatus());
                    assertEquals(204, second.get().getStatus());
                }
                assertEquals(1, deals.findById(dealId).orElseThrow().getVersion());
                assertEquals(204, framework.handle(command).getStatus());
                assertEquals(409, framework.handle(new RequestFrame(RequestMethod.PUT, path,
                        "{\"title\":\"Другая сделка\",\"expectedVersion\":0}", token,
                        java.util.Map.of("requestId", requestId))).getStatus());
                String retryId = UUID.randomUUID().toString();
                assertEquals(400, framework.handle(new RequestFrame(RequestMethod.PUT, path,
                        "{\"title\":\"\",\"expectedVersion\":1}", token,
                        java.util.Map.of("requestId", retryId))).getStatus());
                assertEquals(204, framework.handle(new RequestFrame(RequestMethod.PUT, path,
                        "{\"title\":\"Исправлено\",\"expectedVersion\":1}", token,
                        java.util.Map.of("requestId", retryId))).getStatus());

                UUID leadId = UUID.randomUUID();
                transaction.executeWithoutResult(status -> {
                    EntityManager em = SharedEntityManagerCreator.createSharedEntityManager(context.getBean(EntityManagerFactory.class));
                    UUID ownerId = context.getBean(UserRepository.class).findByLogin(login).orElseThrow().getId();
                    em.createNativeQuery("""
                            insert into lead (id, owner_id, organization_name, contact_name, email, source, need, status, created_at, version)
                            values (:id, :owner, :name, 'Представитель', :email, 'OTHER', 'Разработка', 'QUALIFIED', current_timestamp, 0)
                            """).setParameter("id", leadId).setParameter("owner", ownerId)
                            .setParameter("name", "Конверсия " + leadId).setParameter("email", "lead@" + leadId + ".test")
                            .executeUpdate();
                });
                var conversion = new RequestFrame(RequestMethod.POST, "/leads/" + leadId + "/convert",
                        "{\"dealTitle\":\"Новая сделка\",\"expectedVersion\":0}", token,
                        java.util.Map.of("requestId", UUID.randomUUID().toString()));
                var converted = framework.handle(conversion);
                assertEquals(200, converted.getStatus());
                UUID convertedDealId = ((crm.common.dto.lead.ConvertLeadResult) converted.getBody()).dealId();
                var replay = framework.handle(conversion);
                assertEquals(200, replay.getStatus());
                assertEquals(convertedDealId.toString(), ((java.util.Map<?, ?>) replay.getBody()).get("dealId"));
                assertEquals(convertedDealId, context.getBean(LeadRepository.class).findById(leadId).orElseThrow().getConvertedDeal().getId());

                transaction.executeWithoutResult(status -> {
                    EntityManager em = SharedEntityManagerCreator.createSharedEntityManager(context.getBean(EntityManagerFactory.class));
                    em.createNativeQuery("update crm_user set role = 'ADMIN', version = version + 1 where login = :login")
                            .setParameter("login", login).executeUpdate();
                });
                assertEquals("ADMIN", ((crm.common.dto.auth.CurrentUserView) framework.handle(
                        new RequestFrame(RequestMethod.GET, "/auth/me", null, token)).getBody()).role());
                assertEquals(403, framework.handle(new RequestFrame(RequestMethod.GET, "/staff/managers", null, token)).getStatus());
                assertEquals(403, framework.handle(new RequestFrame(RequestMethod.GET, "/staff/task-assignees", null, token)).getStatus());
                assertEquals(200, framework.handle(new RequestFrame(RequestMethod.GET, "/users", null, token)).getStatus());
                UUID createUserId = UUID.randomUUID();
                String createdLogin = "new-user-" + UUID.randomUUID();
                var createUser = new RequestFrame(RequestMethod.POST, "/users",
                        "{\"login\":\"" + createdLogin + "\",\"password\":\"private-password\",\"fullName\":\"User\",\"role\":\"MANAGER\"}",
                        token, java.util.Map.of("requestId", createUserId.toString()));
                assertEquals(200, framework.handle(createUser).getStatus());
                assertEquals(200, framework.handle(createUser).getStatus());
                var storedRequest = fullContext.getBean(crm.server.idempotency.ProcessedRequestRepository.class)
                        .findById(createUserId).orElseThrow();
                assertTrue(storedRequest.getRequestHash().startsWith("$2"));
                assertFalse(storedRequest.getResponse().contains("private-password"));

                transaction.executeWithoutResult(status -> {
                    EntityManager em = SharedEntityManagerCreator.createSharedEntityManager(context.getBean(EntityManagerFactory.class));
                    em.createNativeQuery("update crm_user set role = 'EXECUTOR', version = version + 1 where login = :login")
                            .setParameter("login", login).executeUpdate();
                });
                assertEquals("EXECUTOR", ((crm.common.dto.auth.CurrentUserView) framework.handle(
                        new RequestFrame(RequestMethod.GET, "/auth/me", null, token)).getBody()).role());
                assertEquals(403, framework.handle(new RequestFrame(RequestMethod.GET, "/staff/managers", null, token)).getStatus());
                assertEquals(403, framework.handle(new RequestFrame(RequestMethod.GET, "/staff/task-assignees", null, token)).getStatus());
                assertEquals(403, framework.handle(new RequestFrame(RequestMethod.GET, "/users", null, token)).getStatus());
                assertEquals(403, framework.handle(new RequestFrame(RequestMethod.GET, "/deals/" + dealId, null, token)).getStatus());
                assertEquals(403, framework.handle(command).getStatus());
                assertEquals(403, framework.handle(conversion).getStatus());
                transaction.executeWithoutResult(status -> {
                    EntityManager em = SharedEntityManagerCreator.createSharedEntityManager(context.getBean(EntityManagerFactory.class));
                    em.createNativeQuery("update crm_user set active = false, version = version + 1 where login = :login")
                            .setParameter("login", login).executeUpdate();
                });
                assertEquals(401, framework.handle(new RequestFrame(RequestMethod.GET, "/auth/me", null, token)).getStatus());
                transaction.executeWithoutResult(status -> {
                    EntityManager em = SharedEntityManagerCreator.createSharedEntityManager(context.getBean(EntityManagerFactory.class));
                    em.createNativeQuery("update crm_user set active = true, version = version + 1 where login = :login")
                            .setParameter("login", login).executeUpdate();
                });
                assertEquals(204, framework.handle(new RequestFrame(RequestMethod.POST, "/auth/logout", null, token,
                        java.util.Map.of("requestId", UUID.randomUUID().toString()))).getStatus());
                assertEquals(401, framework.handle(new RequestFrame(RequestMethod.GET, "/deals/" + dealId, null, token)).getStatus());
                assertEquals(401, framework.handle(new RequestFrame(RequestMethod.GET, "/auth/me", null, token)).getStatus());
                assertNull(SecurityContextHolder.getContext().getAuthentication());
            }
        } finally {
            restoreProperty("jwt.publicKeyPath", oldPublic);
            restoreProperty("jwt.privateKeyPath", oldPrivate);
            Files.deleteIfExists(publicKey);
            Files.deleteIfExists(privateKey);
        }
    }

    private String pem(String label, byte[] encoded) {
        return "-----BEGIN " + label + "-----\n"
                + Base64.getMimeEncoder(64, new byte[]{'\n'}).encodeToString(encoded)
                + "\n-----END " + label + "-----\n";
    }

    private void restoreProperty(String key, String value) {
        if (value == null) System.clearProperty(key);
        else System.setProperty(key, value);
    }

    private Fixture createFixture() {
        return transaction.execute(status -> {
            EntityManager em = SharedEntityManagerCreator.createSharedEntityManager(context.getBean(EntityManagerFactory.class));
            String login = "manager-" + UUID.randomUUID();
            User manager = User.builder().login(login).passwordHash("hash").fullName("Менеджер")
                    .role(UserRole.MANAGER).active(true).build();
            String leaderLogin = "lead-" + UUID.randomUUID();
            User leader = User.builder().login(leaderLogin).passwordHash("hash").fullName("Руководитель")
                    .role(UserRole.TEAM_LEAD).active(true).build();
            em.persist(manager);
            em.persist(leader);
            Customer customer = Customer.builder().owner(manager).name("Организация").build();
            em.persist(customer);
            ContactPerson contact = ContactPerson.builder().customer(customer).fullName("Представитель").build();
            em.persist(contact);
            Deal deal = deals.save(Deal.builder().owner(manager).customer(customer).contact(contact).title("Сделка").build());
            ServiceOffering offering = services.save(ServiceOffering.builder().name("Услуга")
                    .basePrice(new BigDecimal("19.95")).active(true).build());
            items.save(new DealItem(deal, 1, offering, new BigDecimal("2.50")));
            return new Fixture(deal.getId(), manager.getId(), login, leaderLogin);
        });
    }

    private void authenticate(String login) {
        User user = context.getBean(UserRepository.class).findByLogin(login).orElseThrow();
        Instant now = Instant.now();
        UUID sessionId = transaction.execute(status -> context.getBean(UserSessionRepository.class)
                .save(new UserSession(user, now, now.plusSeconds(600))).getId());
        Jwt jwt = Jwt.withTokenValue("verified-in-test").header("alg", "RS256")
                .subject(user.getId().toString()).claim("jti", sessionId.toString())
                .issuedAt(now).expiresAt(now.plusSeconds(600)).build();
        SecurityContextHolder.getContext().setAuthentication(new JwtAuthenticationToken(jwt, List.of()));
    }

    private record Fixture(UUID dealId, UUID ownerId, String login, String leaderLogin) { }

    private boolean hasOptimisticLockCause(Throwable error) {
        for (Throwable cause = error; cause != null; cause = cause.getCause())
            if (cause instanceof OptimisticLockException) return true;
        return false;
    }

    private boolean hasSqlState(Throwable error, String expectedState) {
        for (Throwable cause = error; cause != null; cause = cause.getCause())
            if (cause instanceof SQLException sqlException && expectedState.equals(sqlException.getSQLState())) return true;
        return false;
    }
}
