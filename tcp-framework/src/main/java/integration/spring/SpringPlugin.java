package integration.spring;

import config.FrameworkBuilder;
import core.interfaces.FrameworkPlugin;
import org.springframework.context.ApplicationContext;

public class SpringPlugin implements FrameworkPlugin {
    private final ApplicationContext context;

    public SpringPlugin(ApplicationContext context) { this.context = context; }

    @Override
    public void configure(FrameworkBuilder builder) {
        builder.controllerProvider(new SpringControllerProvider(context));
    }
}
