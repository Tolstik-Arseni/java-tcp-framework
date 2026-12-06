package crm.client.controller;

import crm.client.ClientApplication;
import crm.client.model.Session;
import crm.client.service.CrmService;
import java.io.IOException;
import java.util.concurrent.ExecutorService;
import javafx.concurrent.Task;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.StackPane;

public class WorkspaceController {
    @FXML private Label employee, message;
    @FXML private StackPane content;
    @FXML
    private Button leads, customers, deals, catalog, analytics, users, tasks, notifications, logout, retry;
    private ClientApplication app;
    private CrmService service;
    private Session session;
    private ExecutorService executor;
    private String currentView;
    public void init(ClientApplication app, CrmService service, Session session, ExecutorService executor) {
        this.app = app;
        this.service = service;
        this.session = session;
        this.executor = executor;
        employee.setText(session.user().fullName());
        retry.setVisible(false);
        retry.setManaged(false);
        retry.disableProperty().bind(session.busyProperty());
        leads.disableProperty().bind(session.busyProperty());
        customers.disableProperty().bind(session.busyProperty());
        deals.disableProperty().bind(session.busyProperty());
        catalog.disableProperty().bind(session.busyProperty());
        analytics.disableProperty().bind(session.busyProperty());
        users.disableProperty().bind(session.busyProperty());
        tasks.disableProperty().bind(session.busyProperty());
        notifications.disableProperty().bind(session.busyProperty());
        logout.disableProperty().bind(session.busyProperty());
        boolean commercial = !"EXECUTOR".equals(session.user().role());
        leads.setVisible(commercial);
        leads.setManaged(commercial);
        customers.setVisible(commercial);
        customers.setManaged(commercial);
        deals.setVisible(commercial);
        deals.setManaged(commercial);
        catalog.setVisible(commercial);
        catalog.setManaged(commercial);
        analytics.setVisible(commercial);
        analytics.setManaged(commercial);
        boolean admin = "ADMIN".equals(session.user().role());
        users.setVisible(admin);
        users.setManaged(admin);
        if (commercial)
            showLeads();
        else
            showTasks();
    }
    @FXML
    private void showLeads() {
        show("leads");
    }
    @FXML
    private void showCustomers() {
        show("customers");
    }
    @FXML
    private void showDeals() {
        show("deals");
    }
    @FXML
    private void showCatalog() {
        show("catalog");
    }
    @FXML
    private void showAnalytics() {
        show("analytics");
    }
    @FXML
    private void showUsers() {
        show("users");
    }
    @FXML
    private void showTasks() {
        show("tasks");
    }
    @FXML
    private void showNotifications() {
        show("notifications");
    }
    private void show(String name) {
        try {
            FXMLLoader loader = new FXMLLoader(getClass().getResource("/crm/client/" + name + ".fxml"));
            Parent view = loader.load();
            switch (name) {
                case "leads" ->
                    ((LeadController) loader.getController()).init(app, service, session, executor);
                case "customers" ->
                    ((CustomerController) loader.getController()).init(app, service, session, executor);
                case "deals" ->
                    ((DealController) loader.getController()).init(app, service, session, executor);
                case "catalog" ->
                    ((CatalogController) loader.getController()).init(app, service, session, executor);
                case "analytics" ->
                    ((AnalyticsController) loader.getController()).init(app, service, session, executor);
                case "users" ->
                    ((UserController) loader.getController()).init(app, service, session, executor);
                case "tasks" ->
                    ((TaskController) loader.getController()).init(app, service, session, executor);
                case "notifications" ->
                    ((NotificationController) loader.getController()).init(app, service, session, executor);
                default -> throw new IllegalArgumentException("Неизвестный раздел");
            }
            content.getChildren().setAll(view);
            currentView = name;
            leads.getStyleClass().remove("selected-nav");
            customers.getStyleClass().remove("selected-nav");
            deals.getStyleClass().remove("selected-nav");
            catalog.getStyleClass().remove("selected-nav");
            analytics.getStyleClass().remove("selected-nav");
            users.getStyleClass().remove("selected-nav");
            tasks.getStyleClass().remove("selected-nav");
            notifications.getStyleClass().remove("selected-nav");
            (switch (name) {
                case "leads" -> leads;
                case "customers" -> customers;
                case "deals" -> deals;
                case "catalog" -> catalog;
                case "analytics" -> analytics;
                case "users" -> users;
                case "tasks" -> tasks;
                default -> notifications;
            })
                .getStyleClass()
                .add("selected-nav");
            if (service.hasPendingCommand())
                updatePending();
            else
                message.setText("");
        } catch (IOException ex) {
            message.setText("Не удалось открыть раздел.");
        }
    }
    public void updatePending() {
        boolean pending = service.hasPendingCommand();
        retry.setVisible(pending);
        retry.setManaged(pending);
        if (pending)
            message.setText("Ответ на команду не получен. Повторите её с прежним идентификатором.");
    }
    @FXML
    private void retryPending() {
        session.busyProperty().set(true);
        content.setDisable(true);
        message.setText("Повтор команды…");
        Task<Void> work = new Task<>() {
            @Override
            protected Void call() throws Exception {
                service.retryPendingCommand();
                return null;
            }
        };
        work.setOnSucceeded(e -> {
            session.busyProperty().set(false);
            content.setDisable(false);
            updatePending();
            show(currentView);
            message.setText("Ответ получен; данные обновляются.");
        });
        work.setOnFailed(e -> {
            session.busyProperty().set(false);
            content.setDisable(false);
            updatePending();
            Throwable error = work.getException();
            if (error instanceof crm.client.network.ServerException se && se.status() == 401) {
                backToLogin();
                return;
            }
            message.setText(error instanceof crm.client.network.ServerException se
                    ? se.getMessage()
                    : "Ответ не получен. Повторите команду после восстановления связи.");
        });
        executor.submit(work);
    }
    @FXML
    private void signOut() {
        if (service.hasPendingCommand()) {
            message.setText("Сначала повторите неподтверждённую команду.");
            return;
        }
        session.busyProperty().set(true);
        content.setDisable(true);
        message.setText("Выход из системы…");
        Task<Void> work = new Task<>() {
            @Override
            protected Void call() throws Exception {
                service.logout();
                return null;
            }
        };
        work.setOnSucceeded(e -> backToLogin());
        work.setOnFailed(e -> {
            session.busyProperty().set(false);
            content.setDisable(false);
            if (work.getException() instanceof crm.client.network.ServerException se && se.status() == 401) {
                backToLogin();
                return;
            }
            message.setText("Не удалось подтвердить выход. Проверьте соединение и повторите попытку.");
        });
        executor.submit(work);
    }
    private void backToLogin() {
        session.busyProperty().set(false);
        try {
            app.showLogin();
        } catch (Exception e) {
            message.setText("Не удалось открыть окно входа.");
        }
    }
}
