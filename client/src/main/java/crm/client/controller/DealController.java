package crm.client.controller;
import com.fasterxml.jackson.databind.JsonNode;
import crm.client.ClientApplication;
import crm.client.model.Session;
import crm.client.network.ServerException;
import crm.client.service.CrmService;
import java.io.IOException;
import java.util.concurrent.ExecutorService;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.concurrent.Task;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.scene.control.*;

public class DealController {
    @FXML private TableView<JsonNode> table;
    @FXML private TextField search;
    @FXML private ComboBox<String> stageFilter;
    private final javafx.collections.ObservableList<JsonNode> rows = FXCollections.observableArrayList();
    private final javafx.collections.transformation.FilteredList<JsonNode> filtered =
        new javafx.collections.transformation.FilteredList<>(rows);
    @FXML private TableColumn<JsonNode, String> title, stage, date;
    @FXML private Button refresh, open;
    @FXML private Label status;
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
        stageFilter.getItems().setAll("Все этапы", "Анализ потребности", "Предложение", "Переговоры",
            "Успешно завершена", "Закрыта с отказом");
        stageFilter.getSelectionModel().selectFirst();
        stageFilter.valueProperty().addListener((o, a, b) -> applyFilter());
        title.setCellValueFactory(c -> text(c.getValue().path("title").asText()));
        stage.setCellValueFactory(c -> text(stageName(c.getValue().path("stage").asText())));
        date.setCellValueFactory(c -> text(formatDate(c.getValue().path("plannedClose"))));
        open.disableProperty().bind(
            table.getSelectionModel().selectedItemProperty().isNull().or(table.disabledProperty()));
        load();
    }
    public static String stageName(String s) {
        return switch (s) {
            case "DISCOVERY" -> "Анализ потребности";
            case "PROPOSAL" -> "Предложение";
            case "NEGOTIATION" -> "Переговоры";
            case "WON" -> "Успешно завершена";
            case "LOST" -> "Закрыта с отказом";
            default -> "Неизвестно";
        };
    }
    private String formatDate(JsonNode value) {
        try {
            return java.time.LocalDate.parse(value.asText())
                .format(java.time.format.DateTimeFormatter.ofPattern("dd.MM.yyyy"));
        } catch (Exception e) {
            return "—";
        }
    }
    private SimpleStringProperty text(String s) {
        return new SimpleStringProperty(s);
    }
    private void applyFilter() {
        String query = search.getText().trim().toLowerCase(java.util.Locale.ROOT);
        filtered.setPredicate(item -> {
            String stage = stageName(item.path("stage").asText());
            boolean matches = item.path("title").asText("").toLowerCase(java.util.Locale.ROOT).contains(query)
                || stage.toLowerCase(java.util.Locale.ROOT).contains(query);
            return matches
                && (stageFilter.getValue() == null || "Все этапы".equals(stageFilter.getValue())
                    || stage.equals(stageFilter.getValue()));
        });
        status.setText("Показано: " + filtered.size());
    }
    @FXML
    private void load() {
        session.busyProperty().set(true);
        refresh.setDisable(true);
        table.setDisable(true);
        status.setText("Ожидание ответа сервера…");
        Task<JsonNode> t = new Task<>() {
            protected JsonNode call() throws Exception {
                return service.deals(!"MANAGER".equals(session.user().role()));
            }
        };
        t.setOnSucceeded(e -> {
            session.busyProperty().set(false);
            refresh.setDisable(false);
            table.setDisable(false);
            rows.clear();
            t.getValue().forEach(rows::add);
            applyFilter();
        });
        t.setOnFailed(e -> {
            session.busyProperty().set(false);
            refresh.setDisable(false);
            table.setDisable(false);
            Throwable ex = t.getException();
            app.updatePending();
            if (ex instanceof ServerException se && se.status() == 401) {
                try {
                    app.showLogin();
                } catch (Exception ignored) {
                    status.setText("Не удалось открыть окно входа.");
                }
            } else
                status.setText(ex instanceof ServerException se ? se.getMessage() : "Нет связи с сервером.");
        });
        executor.submit(t);
    }
    @FXML
    private void open() {
        JsonNode selected = table.getSelectionModel().getSelectedItem();
        if (selected == null)
            return;
        try {
            showDeal(
                app, service, session, executor, selected.path("id").asText(), table.getScene().getWindow());
            if (session.token() != null)
                load();
        } catch (IOException e) {
            status.setText("Не удалось открыть сделку.");
        }
    }
    public static void showDeal(ClientApplication app, CrmService service, Session session,
        ExecutorService executor, String id, javafx.stage.Window owner) throws IOException {
        FXMLLoader loader = new FXMLLoader(DealController.class.getResource("/crm/client/deal-detail.fxml"));
        DialogPane pane = loader.load();
        DealDetailController controller = loader.getController();
        pane.getStylesheets().add(DealController.class.getResource("/crm/client/app.css").toExternalForm());
        Dialog<ButtonType> d = new Dialog<>();
        d.setTitle("Сделка");
        d.setDialogPane(pane);
        d.initOwner(owner);
        pane.lookupButton(pane.getButtonTypes().getFirst()).disableProperty().bind(session.busyProperty());
        d.setOnCloseRequest(event -> {
            if (session.busyProperty().get())
                event.consume();
        });
        controller.init(app, service, session, executor, id);
        d.showAndWait();
    }
}
