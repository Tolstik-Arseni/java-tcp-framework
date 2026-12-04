package crm.server.task;

import crm.server.auth.User;
import crm.server.auth.UserRepository;
import crm.server.auth.UserRole;
import crm.server.notification.NotificationRepository;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Service
public class TaskReminderService {
    private final TaskRepository tasks;
    private final NotificationRepository notifications;
    private final UserRepository users;
    private final Duration reminderBefore;

    public TaskReminderService(TaskRepository tasks, NotificationRepository notifications,
                               UserRepository users, Environment env) {
        this.tasks = tasks;
        this.notifications = notifications;
        this.users = users;
        long seconds = env.getProperty("task.reminder.beforeSeconds", Long.class, 3600L);
        if (seconds < 0) throw new IllegalArgumentException("Интервал напоминания не может быть отрицательным");
        this.reminderBefore = Duration.ofSeconds(seconds);
    }

    @Transactional
    public void process(Instant now) {
        List<Task> due = tasks.findDueForReminder(List.of(TaskStatus.NEW, TaskStatus.IN_PROGRESS), now.plus(reminderBefore));
        for (Task task : due) {
            if (task.getDueAt().isAfter(now)) {
                notify(task, task.getAssignee(), "TASK_DUE_SOON", "Приближается срок задачи", now);
            } else {
                notify(task, task.getAssignee(), "TASK_OVERDUE", "Задача просрочена", now);
                if (now.isAfter(task.getDueAt().plus(Duration.ofHours(24)))) {
                    for (User leader : users.findAllByRoleAndActiveTrue(UserRole.TEAM_LEAD))
                        notify(task, leader, "TASK_OVERDUE_LEADER", "Задача просрочена более суток", now);
                }
            }
        }
    }

    private void notify(Task task, User recipient, String type, String message, Instant now) {
        String identity = task.getId() + "|" + task.getDueRevision() + "|" + type;
        UUID eventId = UUID.nameUUIDFromBytes(identity.getBytes(StandardCharsets.UTF_8));
        notifications.insertIfAbsent(UUID.randomUUID(), recipient.getId(), eventId, type, message, now);
    }
}
