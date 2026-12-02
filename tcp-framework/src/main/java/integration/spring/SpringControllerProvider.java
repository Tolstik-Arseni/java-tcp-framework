package integration.spring;

import annotations.TcpController;
import core.interfaces.ControllerProvider;
import core.model.ControllerDefinition;
import org.springframework.aop.support.AopUtils;
import org.springframework.context.ApplicationContext;
import org.springframework.core.annotation.AnnotatedElementUtils;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

public class SpringControllerProvider implements ControllerProvider {
    private final ApplicationContext context;

    public SpringControllerProvider(ApplicationContext context) { this.context = context; }

    @Override
    public Collection<ControllerDefinition> getControllers() {
        List<ControllerDefinition> controllers = new ArrayList<>();

        for (String name : context.getBeanDefinitionNames()) {
            Class<?> type = context.getType(name);

            if (type == null || !AnnotatedElementUtils.hasAnnotation(type, TcpController.class)) continue;

            Object bean = context.getBean(name);
            Class<?> target = AopUtils.getTargetClass(bean);

            controllers.add(new ControllerDefinition(target, bean, method -> AopUtils.selectInvocableMethod(method, bean.getClass())));
        }

        return controllers;
    }
}
