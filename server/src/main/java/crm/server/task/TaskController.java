package crm.server.task;

import annotations.Endpoint;
import annotations.PathVariable;
import annotations.ProcessedBy;
import annotations.RequestBody;
import annotations.RoutePrefix;
import annotations.TcpController;
import crm.common.dto.task.CreateTaskRequest;
import crm.common.dto.task.TaskActionRequest;
import crm.common.dto.task.TaskView;
import crm.common.dto.task.TaskContextView;
import crm.common.dto.task.ReassignTaskRequest;
import crm.server.network.processor.UuidPathParam;
import enums.RequestMethod;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Component;
import java.util.List;
import java.util.UUID;

@TcpController
@Component
@RoutePrefix(pathPattern = "/tasks")
@PreAuthorize("isAuthenticated()")
public class TaskController {
    private final TaskService service;

    public TaskController(TaskService service) { this.service = service; }

    @Endpoint(method = RequestMethod.POST, pathPattern = "/")
    public TaskView create(@RequestBody @Valid CreateTaskRequest request) { return service.create(request); }

    @Endpoint(method = RequestMethod.GET, pathPattern = "/mine")
    public List<TaskView> mine() { return service.mine(); }

    @Endpoint(method = RequestMethod.GET, pathPattern = "/overdue")
    public List<TaskView> overdue() { return service.overdue(); }

    @Endpoint(method = RequestMethod.GET, pathPattern = "/{id}/context")
    public TaskContextView context(@PathVariable("id") @ProcessedBy(UuidPathParam.class) UUID id) { return service.context(id); }

    @Endpoint(method = RequestMethod.POST, pathPattern = "/{id}/start")
    public void start(@PathVariable("id") @ProcessedBy(UuidPathParam.class) UUID id,
                      @RequestBody @Valid TaskActionRequest request) { service.start(id, request.expectedVersion()); }

    @Endpoint(method = RequestMethod.POST, pathPattern = "/{id}/complete")
    public void complete(@PathVariable("id") @ProcessedBy(UuidPathParam.class) UUID id,
                         @RequestBody @Valid TaskActionRequest request) { service.complete(id, request.expectedVersion(), request.text()); }

    @Endpoint(method = RequestMethod.POST, pathPattern = "/{id}/cancel")
    public void cancel(@PathVariable("id") @ProcessedBy(UuidPathParam.class) UUID id,
                       @RequestBody @Valid TaskActionRequest request) { service.cancel(id, request.expectedVersion(), request.text()); }

    @Endpoint(method = RequestMethod.POST, pathPattern = "/{id}/reschedule")
    public void reschedule(@PathVariable("id") @ProcessedBy(UuidPathParam.class) UUID id,
                           @RequestBody @Valid TaskActionRequest request) { service.reschedule(id, request.expectedVersion(), request.dueAt(), request.text()); }

    @Endpoint(method = RequestMethod.PUT, pathPattern = "/{id}/assignee")
    public void reassign(@PathVariable("id") @ProcessedBy(UuidPathParam.class) UUID id,
                         @RequestBody @Valid ReassignTaskRequest request) { service.reassign(id, request.expectedVersion(), request.assigneeId(), request.reason()); }
}
