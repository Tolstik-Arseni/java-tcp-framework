package crm.client.controller;

import com.fasterxml.jackson.databind.JsonNode;
import crm.client.ClientApplication;
import crm.client.model.Session;
import crm.client.network.ServerException;
import crm.client.service.CrmService;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.concurrent.ExecutorService;
import java.util.function.Consumer;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.concurrent.Task;
import javafx.fxml.FXML;
import javafx.scene.control.*;

public class NotificationController {
    @FXML private TableView<JsonNode> table;
    @FXML private TextField search;
    @FXML private ComboBox<String> filter;
    private final javafx.collections.ObservableList<JsonNode> rows = FXCollections.observableArrayList();
    private final javafx.collections.transformation.FilteredList<JsonNode> filtered =
        new javafx.collections.transformation.FilteredList<>(rows);
    @FXML private TableColumn<JsonNode, String> date, message, read;
    @FXML private Button refresh, mark;
    @FXML private Label status;
    private final SimpleBooleanProperty busy = new SimpleBooleanProperty();
    private ClientApplication app;
    private CrmService service;
    private Session session;
    private ExecutorService executor;
    public void init(ClientApplication app, CrmService service, Session session, ExecutorService executor) {
        this.app = app;
        this.service = service;
        this.session = session;
        this.executor = executor;
        table.setItems(filtered);
        table.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        search.textProperty().addListener((o, a, b) -> applyFilter());
        filter.getItems().setAll("Все уведомления", "Новое", "Прочитано");
        filter.getSelectionModel().selectFirst();
        filter.valueProperty().addListener((o, a, b) -> applyFilter());
        date.setCellValueFactory(
            c -> new SimpleStringProperty(format(c.getValue().path("createdAt").asText())));
        message.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().path("message").asText()));
        read.setCellValueFactory(
            c -> new SimpleStringProperty(c.getValue().path("read").asBoolean() ? "Прочитано" : "Новое"));
        mark.disableProperty().bind(table.getSelectionModel().selectedItemProperty().isNull().or(busy));
        load();
    }
    private String format(String value) {
        try {
            return DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm")
                .withZone(ZoneId.systemDefault())
                .format(Instant.parse(value));
        } catch (Exception e) {
            return "—";
        }
    }
    private void applyFilter() {
        String query = search.getText().trim().toLowerCase(java.util.Locale.ROOT);
        filtered.setPredicate(item
            -> (item.path("message").asText("").toLowerCase(java.util.Locale.ROOT).contains(query))
                && (filter.getValue() == null || filter.getSelectionModel().getSelectedIndex() == 0
                    || filter.getValue().equals((item.path("read").asBoolean() ? "Прочитано" : "Новое"))));
        status.setText("Показано: " + filtered.size());
    }
    @FXML
    private void load() {
        run(() -> service.notifications(), result -> {
            rows.clear();
            result.forEach(rows::add);
            applyFilter();
        });
    }
    @FXML
    private void markRead() {
        JsonNode item = table.getSelectionModel().getSelectedItem();
        if (item != null)
            run(() -> {
                service.markRead(item.path("id").asText());
                return null;
            }, result -> load());
    }
    private <T> void run(Work<T> operation, Consumer<T> success) {
        busy.set(true);
        session.busyProperty().set(true);
        refresh.setDisable(true);
        table.setDisable(true);
        status.setText("Ожидание ответа сервера…");
        Task<T> task = new Task<>() {
            @Override
            protected T call() throws Exception {
                return operation.call();
            }
        };
        task.setOnSucceeded(e -> {
            busy.set(false);
            session.busyProperty().set(false);
            refresh.setDisable(false);
            table.setDisable(false);
            status.setText("");
            success.accept(task.getValue());
        });
        task.setOnFailed(e -> {
            busy.set(false);
            session.busyProperty().set(false);
            refresh.setDisable(false);
            table.setDisable(false);
            Throwable ex = task.getException();
            app.updatePending();
            if (ex instanceof ServerException se && se.status() == 401) {
                try {
                    app.showLogin();
                } catch (Exception ignored) {
                    status.setText("Не удалось открыть окно входа.");
                }
            } else if (ex instanceof ServerException se)
                status.setText(se.status() == 403 ? "Недостаточно прав для операции." : se.getMessage());
            else
                status.setText("Нет связи с сервером. Обновите данные после восстановления соединения.");
        });
        executor.submit(task);
    }
    @FunctionalInterface
    private interface Work<T> {
        T call() throws Exception;
    }
}
