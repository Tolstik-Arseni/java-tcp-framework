package crm.client;

import crm.client.controller.LoginController;
import crm.client.controller.WorkspaceController;
import crm.client.model.Session;
import crm.client.network.ConnectionSettings;
import crm.client.network.ServerConnection;
import crm.client.service.CrmService;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import javafx.application.Application;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.stage.Stage;

public class ClientApplication extends Application {
    private final Session session = new Session();
    private final ExecutorService executor = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "crm-network");
        t.setDaemon(true);
        return t;
    });
    private ServerConnection connection;
    private CrmService service;
    private Stage stage;
    private WorkspaceController workspace;
    @Override
    public void start(Stage stage) throws Exception {
        this.stage = stage;
        connection = new ServerConnection(ConnectionSettings.load());
        service = new CrmService(connection, session);
        stage.setTitle("CRM — рабочее пространство");
        stage.setMinWidth(850);
        stage.setMinHeight(600);
        showLogin();
        stage.show();
    }
    private FXMLLoader loader(String name) {
        return new FXMLLoader(getClass().getResource("/crm/client/" + name + ".fxml"));
    }
    private void display(Parent root) {
        Scene scene = new Scene(root, 1100, 720);
        scene.getStylesheets().add(getClass().getResource("/crm/client/app.css").toExternalForm());
        stage.setScene(scene);
    }
    public void showLogin() throws Exception {
        session.clear();
        service.clearPendingCommand();
        workspace = null;
        FXMLLoader loader = loader("login");
        Parent root = loader.load();
        ((LoginController) loader.getController()).init(this, service, executor);
        display(root);
    }
    public void showWorkspace() throws Exception {
        FXMLLoader loader = loader("workspace");
        Parent root = loader.load();
        workspace = loader.getController();
        workspace.init(this, service, session, executor);
        display(root);
    }
    public void updatePending() {
        if (workspace != null)
            workspace.updatePending();
    }
    @Override
    public void stop() throws Exception {
        session.clear();
        if (connection != null)
            connection.close();
        executor.shutdownNow();
    }
    public static void main(String[] args) {
        launch(args);
    }
}
