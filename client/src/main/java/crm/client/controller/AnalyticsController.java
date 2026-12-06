package crm.client.controller;
import com.fasterxml.jackson.databind.JsonNode;
import crm.client.ClientApplication;
import crm.client.model.Session;
import crm.client.network.ServerException;
import crm.client.service.CrmService;
import java.time.*;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.concurrent.Task;
import javafx.fxml.FXML;
import javafx.scene.control.*;
public class AnalyticsController {
    @FXML private DatePicker from, to;
    @FXML private Button refresh;
    @FXML private Label won, lost, amount, wonPercent, leads, converted, conversion, overdue, cycle, status;
    @FXML private TableView<Map.Entry<String, JsonNode>> stages, reasons;
    @FXML
    private TableColumn<Map.Entry<String, JsonNode>, String> stageName, stageCount, reasonName, reasonCount;
    private ClientApplication app;
    private CrmService service;
    private Session session;
    private ExecutorService executor;
    public void init(ClientApplication app, CrmService service, Session session, ExecutorService executor) {
        this.app = app;
        this.service = service;
        this.session = session;
        this.executor = executor;
        from.setValue(LocalDate.now().withDayOfMonth(1));
        to.setValue(LocalDate.now());
        stageName.setCellValueFactory(c -> text(DealController.stageName(c.getValue().getKey())));
        stageCount.setCellValueFactory(c -> text(c.getValue().getValue().asText()));
        reasonName.setCellValueFactory(c -> text(c.getValue().getKey()));
        reasonCount.setCellValueFactory(c -> text(c.getValue().getValue().asText()));
        load();
    }
    private SimpleStringProperty text(String s) {
        return new SimpleStringProperty(s);
    }
    @FXML
    private void load() {
        if (from.getValue() == null || to.getValue() == null || from.getValue().isAfter(to.getValue())) {
            status.setText("Укажите корректный период.");
            return;
        }
        String start = from.getValue().atStartOfDay(ZoneId.systemDefault()).toInstant().toString();
        String end = to.getValue().plusDays(1).atStartOfDay(ZoneId.systemDefault()).toInstant().toString();
        session.busyProperty().set(true);
        refresh.setDisable(true);
        from.setDisable(true);
        to.setDisable(true);
        status.setText("Ожидание ответа сервера…");
        Task<JsonNode> t = new Task<>() {
            protected JsonNode call() throws Exception {
                return service.analytics(start, end);
            }
        };
        t.setOnSucceeded(e -> {
            finish();
            JsonNode x = t.getValue();
            won.setText(value(x, "won"));
            lost.setText(value(x, "lost"));
            amount.setText(value(x, "wonAmount"));
            wonPercent.setText(value(x, "wonPercent"));
            leads.setText(value(x, "leads"));
            converted.setText(value(x, "convertedLeads"));
            conversion.setText(value(x, "leadConversionPercent"));
            overdue.setText(value(x, "overdueTasks"));
            cycle.setText(value(x, "averageCycleSeconds"));
            var stageRows = FXCollections.<Map.Entry<String, JsonNode>>observableArrayList();
            x.path("stages").fields().forEachRemaining(stageRows::add);
            stages.setItems(stageRows);
            var reasonRows = FXCollections.<Map.Entry<String, JsonNode>>observableArrayList();
            x.path("lossReasons").fields().forEachRemaining(reasonRows::add);
            reasons.setItems(reasonRows);
            status.setText("");
        });
        t.setOnFailed(e -> {
            finish();
            Throwable ex = t.getException();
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
    private void finish() {
        session.busyProperty().set(false);
        refresh.setDisable(false);
        from.setDisable(false);
        to.setDisable(false);
    }
    private String value(JsonNode x, String key) {
        JsonNode v = x.path(key);
        return v.isNull() || v.isMissingNode() ? "—" : v.asText();
    }
}
