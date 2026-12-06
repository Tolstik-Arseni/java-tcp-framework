package crm.client.controller;

import crm.client.ClientApplication;
import crm.client.model.Session;
import crm.client.network.ServerException;
import crm.client.service.CrmService;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.function.Supplier;
import javafx.concurrent.Task;
import javafx.event.ActionEvent;
import javafx.scene.control.*;
import javafx.stage.Stage;
import javafx.stage.Window;

/** Отправка формы без потери введённых данных при ошибке сервера. */
final class FormSubmitter {
    static void show(Dialog<ButtonType> dialog, ButtonType accept, ClientApplication app, CrmService service,
        Session session, ExecutorService executor, Supplier<Callable<Void>> request, Runnable success) {
        DialogPane pane = dialog.getDialogPane();
        Label error = (Label) pane.lookup("#formError");
        Button submit = (Button) pane.lookupButton(accept);
        dialog.setOnCloseRequest(event -> {
            if (session.busyProperty().get())
                event.consume();
        });
        submit.addEventFilter(ActionEvent.ACTION, event -> {
            event.consume();
            if (session.busyProperty().get())
                return;
            if (service.hasPendingCommand()) {
                error.setText("Ответ на предыдущую команду не получен. Закройте форму и повторите команду в "
                              + "основном окне.");
                return;
            }
            Callable<Void> operation = request.get();
            session.busyProperty().set(true);
            error.setText("Ожидание ответа сервера…");
            Task<Void> work = new Task<>() {
                @Override
                protected Void call() throws Exception {
                    return operation.call();
                }
            };
            work.setOnSucceeded(done -> {
                session.busyProperty().set(false);
                dialog.close();
                success.run();
            });
            work.setOnFailed(done -> {
                session.busyProperty().set(false);
                app.updatePending();
                Throwable cause = work.getException();
                if (cause instanceof ServerException se && se.status() == 401) {
                    Window current = pane.getScene().getWindow();
                    while (current instanceof Stage stage && stage.getOwner() != null) {
                        current.hide();
                        current = stage.getOwner();
                    }
                    try {
                        app.showLogin();
                    } catch (Exception ignored) {
                        error.setText("Не удалось открыть окно входа.");
                    }
                } else if (service.hasPendingCommand())
                    error.setText("Ответ не получен. Закройте форму и повторите команду в основном окне.");
                else
                    error.setText(cause instanceof ServerException se
                            ? se.getMessage()
                            : "Нет связи с сервером. Проверьте соединение и повторите попытку.");
            });
            executor.submit(work);
        });
        dialog.showAndWait();
    }
}
