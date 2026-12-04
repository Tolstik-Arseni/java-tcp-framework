package crm.server.task;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import java.time.Instant;

@Component
public class TaskReminderScheduler {
    private final TaskReminderService reminders;

    public TaskReminderScheduler(TaskReminderService reminders) { this.reminders = reminders; }

    @Scheduled(fixedDelayString = "${task.reminder.scanIntervalMillis:60000}")
    public void scan() { reminders.process(Instant.now()); }
}
