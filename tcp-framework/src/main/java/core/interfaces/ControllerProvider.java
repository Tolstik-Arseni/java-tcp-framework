package core.interfaces;

import core.model.ControllerDefinition;
import java.util.Collection;

public interface ControllerProvider {
    Collection<ControllerDefinition> getControllers();
}
