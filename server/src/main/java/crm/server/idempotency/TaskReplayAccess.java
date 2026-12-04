package crm.server.idempotency;

import crm.common.protocol.Response;
import crm.server.auth.User;
import crm.server.auth.UserRole;
import crm.server.task.Task;
import crm.server.task.TaskController;
import crm.server.task.TaskRepository;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Component;
import protocol.RequestContext;

@Component
public class TaskReplayAccess implements ReplayAccessVerifier {
    private final TaskRepository tasks;
    public TaskReplayAccess(TaskRepository tasks) { this.tasks = tasks; }
    public boolean supports(Class<?> controller) { return controller == TaskController.class; }
    public void verify(RequestContext context, Response response, User actor) {
        Task task = tasks.findById(ReplayResources.pathOrResponseId(context, response, "id"))
                .orElseThrow(() -> new AccessDeniedException("Задача недоступна"));
        String method = context.getMatchResult().handlerMethod().sourceMethod().getName();
        boolean execution = method.equals("start") || method.equals("complete") || method.equals("cancel");
        boolean allowed = execution
                ? actor.getRole() != UserRole.ADMIN && actor.getId().equals(task.getAssignee().getId())
                    || method.equals("cancel") && (actor.getRole() == UserRole.TEAM_LEAD
                    || actor.getRole() == UserRole.MANAGER && actor.getId().equals(task.getAuthor().getId()))
                : actor.getRole() == UserRole.TEAM_LEAD || actor.getRole() == UserRole.MANAGER
                    && actor.getId().equals(task.getAuthor().getId());
        if (!allowed) throw new AccessDeniedException("Задача недоступна");
    }
}
