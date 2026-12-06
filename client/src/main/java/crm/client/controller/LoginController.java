package crm.client.controller;

import crm.client.ClientApplication;
import crm.client.network.ServerException;
import crm.client.service.CrmService;
import java.util.concurrent.ExecutorService;
import javafx.concurrent.Task;
import javafx.fxml.FXML;
import javafx.scene.control.*;

public class LoginController {
    @FXML private TextField login;
    @FXML private PasswordField password;
    @FXML private Button submit;
    @FXML private Label message;
    private ClientApplication app;
    private CrmService service;
    private ExecutorService executor;
    public void init(ClientApplication app, CrmService service, ExecutorService executor) {
        this.app = app;
        this.service = service;
        this.executor = executor;
    }
    @FXML
    private void signIn() {
        String name = login.getText().trim(), secret = password.getText();
        if (name.isBlank() || secret.isBlank()) {
            message.setText("Укажите логин и пароль.");
            return;
        }
        submit.setDisable(true);
        message.setText("Подключение к серверу…");
        Task<Void> task = new Task<>() {
            @Override
            protected Void call() throws Exception {
                service.login(name, secret);
                return null;
            }
        };
        task.setOnSucceeded(e -> {
            password.clear();
            try {
                app.showWorkspace();
            } catch (Exception ex) {
                message.setText("Не удалось открыть рабочее пространство.");
                submit.setDisable(false);
            }
        });
        task.setOnFailed(e -> {
            submit.setDisable(false);
            password.clear();
            Throwable ex = task.getException();
            message.setText(ex instanceof ServerException se
                    ? (se.status() == 401 ? "Не удалось войти. Проверьте логин и пароль."
                                          : "Сервер отклонил запрос. Попробуйте позже.")
                    : "Не удалось связаться с сервером. Проверьте подключение.");
        });
        executor.submit(task);
    }
}
