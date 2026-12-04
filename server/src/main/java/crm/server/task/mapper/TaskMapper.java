package crm.server.task.mapper;

import crm.common.dto.task.TaskView;
import crm.server.config.MappingConfig;
import crm.server.task.Task;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import java.util.List;

@Mapper(config = MappingConfig.class)
public interface TaskMapper {
    @Mapping(target = "authorId", source = "author.id")
    @Mapping(target = "assigneeId", source = "assignee.id")
    @Mapping(target = "leadId", source = "lead.id")
    @Mapping(target = "customerId", source = "customer.id")
    @Mapping(target = "dealId", source = "deal.id")
    TaskView toView(Task task);

    List<TaskView> toViews(List<Task> tasks);
}
