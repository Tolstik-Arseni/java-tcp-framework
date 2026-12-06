package crm.client;

import javafx.application.Platform;
import javafx.fxml.FXMLLoader;
import org.junit.jupiter.api.Test;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import static org.junit.jupiter.api.Assertions.*;

class ViewLoadingTest {
    @Test void screensLoadFromFxml() throws Exception {
        CountDownLatch done = new CountDownLatch(1);
        AtomicReference<Throwable> error = new AtomicReference<>();
        Platform.startup(() -> {
            try {
                FXMLLoader.load(getClass().getResource("/crm/client/login.fxml"));
                FXMLLoader.load(getClass().getResource("/crm/client/workspace.fxml"));
                FXMLLoader.load(getClass().getResource("/crm/client/tasks.fxml"));
                FXMLLoader.load(getClass().getResource("/crm/client/catalog.fxml"));
                FXMLLoader.load(getClass().getResource("/crm/client/analytics.fxml"));
                FXMLLoader.load(getClass().getResource("/crm/client/audit.fxml"));
                FXMLLoader.load(getClass().getResource("/crm/client/offering-form.fxml"));
                FXMLLoader.load(getClass().getResource("/crm/client/users.fxml"));
                FXMLLoader.load(getClass().getResource("/crm/client/user-form.fxml"));
                FXMLLoader.load(getClass().getResource("/crm/client/task-form.fxml"));
                FXMLLoader.load(getClass().getResource("/crm/client/task-reschedule.fxml"));
                FXMLLoader.load(getClass().getResource("/crm/client/task-context.fxml"));
                FXMLLoader.load(getClass().getResource("/crm/client/deals.fxml"));
                FXMLLoader.load(getClass().getResource("/crm/client/deal-detail.fxml"));
                FXMLLoader.load(getClass().getResource("/crm/client/deal-form.fxml"));
                FXMLLoader.load(getClass().getResource("/crm/client/deal-item-add.fxml"));
                FXMLLoader.load(getClass().getResource("/crm/client/deal-item-edit.fxml"));
                FXMLLoader.load(getClass().getResource("/crm/client/deal-stage.fxml"));
                FXMLLoader.load(getClass().getResource("/crm/client/customers.fxml"));
                FXMLLoader.load(getClass().getResource("/crm/client/customer-form.fxml"));
                FXMLLoader.load(getClass().getResource("/crm/client/customer-detail.fxml"));
                FXMLLoader.load(getClass().getResource("/crm/client/contacts.fxml"));
                FXMLLoader.load(getClass().getResource("/crm/client/contact-form.fxml"));
                FXMLLoader.load(getClass().getResource("/crm/client/interactions.fxml"));
                FXMLLoader.load(getClass().getResource("/crm/client/interaction-form.fxml"));
                FXMLLoader.load(getClass().getResource("/crm/client/confirm.fxml"));
                FXMLLoader.load(getClass().getResource("/crm/client/leads.fxml"));
                FXMLLoader.load(getClass().getResource("/crm/client/lead-form.fxml"));
                FXMLLoader.load(getClass().getResource("/crm/client/lead-detail.fxml"));
                FXMLLoader.load(getClass().getResource("/crm/client/lead-matches.fxml"));
                FXMLLoader.load(getClass().getResource("/crm/client/lead-contact.fxml"));
                FXMLLoader.load(getClass().getResource("/crm/client/lead-status.fxml"));
                FXMLLoader.load(getClass().getResource("/crm/client/lead-assign.fxml"));
                FXMLLoader.load(getClass().getResource("/crm/client/lead-convert.fxml"));
                FXMLLoader.load(getClass().getResource("/crm/client/notifications.fxml"));
                FXMLLoader.load(getClass().getResource("/crm/client/task-result.fxml"));
            } catch (Throwable ex) { error.set(ex); }
            finally { done.countDown(); }
        });
        assertTrue(done.await(10, TimeUnit.SECONDS));
        Platform.exit();
        assertNull(error.get(), () -> String.valueOf(error.get()));
    }
}
