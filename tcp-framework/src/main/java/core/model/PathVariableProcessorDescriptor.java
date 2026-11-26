package core.model;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import core.processors.PathVariableProcessor;

@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
public class PathVariableProcessorDescriptor {
    private Class<?> targetType;
    private Class<? extends PathVariableProcessor> processing;
}
