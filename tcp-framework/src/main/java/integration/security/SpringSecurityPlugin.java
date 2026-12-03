package integration.security;

import config.FrameworkBuilder;
import core.interfaces.FrameworkPlugin;
import core.model.ControllerDefinition;
import org.springframework.aop.PointcutAdvisor;
import org.springframework.aop.Pointcut;
import org.springframework.aop.framework.Advised;
import org.springframework.aop.framework.AopInfrastructureBean;
import org.springframework.aop.support.AopUtils;
import org.springframework.core.annotation.AnnotatedElementUtils;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.authorization.method.AuthorizationManagerBeforeMethodInterceptor;

import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import org.springframework.security.authentication.AuthenticationManager;

public class SpringSecurityPlugin implements FrameworkPlugin {
    private static final Pointcut PRE_AUTHORIZE_POINTCUT =
            AuthorizationManagerBeforeMethodInterceptor.preAuthorize().getPointcut();

    private final AuthenticationManager authenticationManager;

    public SpringSecurityPlugin(AuthenticationManager authenticationManager) { this.authenticationManager = authenticationManager; }

    private void validateControllerMethod(ControllerDefinition controller, Method method) {
        boolean secured = AnnotatedElementUtils.findMergedAnnotation(method, PreAuthorize.class) != null
                || AnnotatedElementUtils.findMergedAnnotation(controller.targetClass(), PreAuthorize.class) != null;

        if (!secured) return;

        Object bean = controller.instance();

        if (
                (AopUtils.isCglibProxy(bean) && Modifier.isFinal(method.getModifiers())) || Modifier.isPrivate(method.getModifiers())
                || !AopUtils.isAopProxy(bean)
                || !(bean instanceof Advised advised)
        )
            throw new IllegalStateException("Защищенный метод недоступен через Spring AOP: " + method);

        boolean protectedMethod = java.util.Arrays.stream(advised.getAdvisors())
                .filter(advisor -> advisor instanceof AuthorizationManagerBeforeMethodInterceptor
                        || advisor instanceof AopInfrastructureBean)
                .filter(advisor -> advisor instanceof PointcutAdvisor)
                .map(advisor -> (PointcutAdvisor) advisor)
                .anyMatch(advisor -> advisor.getPointcut().getClassFilter().matches(controller.targetClass())
                        && advisor.getPointcut().getMethodMatcher().matches(method, controller.targetClass())
                        && PRE_AUTHORIZE_POINTCUT.equals(advisor.getPointcut()));

        if (!protectedMethod)
            throw new IllegalStateException("Для метода не активирована Spring Method Security: " + method);
    }

    @Override
    public void configure(FrameworkBuilder builder) {
        builder.controllerMethodValidator(this::validateControllerMethod);
        builder.middleware(new SpringSecurityMiddleware(authenticationManager));
        builder.argumentResolver(new SpringAuthArgumentResolver());
        builder.exceptionMapper(new SpringSecurityExceptionMapper());
    }
}
