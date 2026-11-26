package crm.server.deal;

import crm.server.config.PersistenceConfig;
import crm.server.auth.User;
import crm.server.auth.UserRole;
import crm.server.customer.Customer;
import crm.server.customer.ContactPerson;
import crm.server.interaction.Interaction;
import crm.server.interaction.InteractionOutcome;
import crm.server.interaction.InteractionRepository;
import crm.server.interaction.InteractionType;
import crm.server.notification.NotificationRepository;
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
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.authentication.AuthenticationCredentialsNotFoundException;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.Properties;
import java.util.List;
import java.util.UUID;
import java.time.Instant;
import java.time.LocalDate;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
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
        context = new AnnotationConfigApplicationContext(PersistenceConfig.class, ServiceOfferingService.class, DealService.class);
        transaction = new TransactionTemplate(context.getBean(PlatformTransactionManager.class));
        deals = context.getBean(DealRepository.class);
        items = context.getBean(DealItemRepository.class);
        services = context.getBean(ServiceOfferingRepository.class);
        dealService = context.getBean(DealService.class);
        interactions = context.getBean(InteractionRepository.class);
        notifications = context.getBean(NotificationRepository.class);
        audit = context.getBean(AuditLogRepository.class);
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
        dealService.changeStage(fixture.dealId(), 0, DealStage.PROPOSAL, null);
        long version = deals.findById(fixture.dealId()).orElseThrow().getVersion();

        assertThrows(IllegalStateException.class,
                () -> dealService.changeStage(fixture.dealId(), version, DealStage.WON, null));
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
                () -> dealService.changeStage(fixture.dealId(), version, DealStage.WON, null));
        assertEquals("Проверка актуальности подтверждений предложения ещё не настроена", error.getMessage());
        assertEquals(DealStage.PROPOSAL, deals.findById(fixture.dealId()).orElseThrow().getStage());
        assertEquals(before, notifications.count());
    }

    @Test
    void losingDealRequiresReasonAndPreventsChangingItsItems() {
        Fixture fixture = createFixture();
        authenticate(fixture.login());
        assertThrows(IllegalArgumentException.class,
                () -> dealService.changeStage(fixture.dealId(), 0, DealStage.LOST, " "));
        assertEquals(DealStage.DISCOVERY, deals.findById(fixture.dealId()).orElseThrow().getStage());

        dealService.changeStage(fixture.dealId(), 0, DealStage.LOST, "Заказчик отказался");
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
                () -> dealService.changeStage(fixture.dealId(), 0, DealStage.PROPOSAL, null));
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
        assertThrows(AccessDeniedException.class, () -> dealService.getDeal(fixture.dealId()));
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
        assertEquals(before + 3, audit.count());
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
        assertEquals(auditBefore + 1, audit.count());
        var deletion = audit.findAll().stream()
                .filter(entry -> fixture.dealId().equals(entry.getObjectId()) && "item.1.deleted".equals(entry.getAttribute()))
                .findFirst().orElseThrow();
        assertEquals(fixture.ownerId(), deletion.getActor().getId());
        assertEquals("false", deletion.getOldValue());
        assertEquals("true", deletion.getNewValue());

        long version = deals.findById(fixture.dealId()).orElseThrow().getVersion();
        assertThrows(IllegalStateException.class,
                () -> dealService.changeStage(fixture.dealId(), version, DealStage.PROPOSAL, null));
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
        SecurityContextHolder.getContext().setAuthentication(
                UsernamePasswordAuthenticationToken.authenticated(login, null, List.of()));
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
