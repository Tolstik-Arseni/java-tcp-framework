package crm.server.notification;

import crm.common.dto.notification.NotificationView;
import crm.server.auth.CurrentUserProvider;
import crm.server.auth.User;
import crm.server.notification.mapper.NotificationMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
public class NotificationService {
    private final NotificationRepository notifications;
    private final CurrentUserProvider currentUserProvider;
    private final NotificationMapper mapper;

    public NotificationService(NotificationRepository notifications, CurrentUserProvider currentUserProvider,
                               NotificationMapper mapper) {
        this.notifications = notifications;
        this.currentUserProvider = currentUserProvider;
        this.mapper = mapper;
    }

    @Transactional(readOnly = true)
    public List<NotificationView> getMyNotifications() {
        User user = currentUserProvider.currentUser();
        return mapper.toViews(notifications.findAllByRecipientIdOrderByCreatedAtDesc(user.getId()));
    }

    @Transactional
    public void markRead(UUID notificationId) {
        User user = currentUserProvider.currentUser();
        Notification notification = notifications.findByIdAndRecipientId(notificationId, user.getId())
                .orElseThrow(() -> new IllegalArgumentException("Уведомление не найдено"));

        notification.markRead();
    }
}
