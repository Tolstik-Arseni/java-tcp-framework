package crm.server;

import core.Framework;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;

public class ServerApplication {
    public static void main(String[] args) throws Exception {
        try (AnnotationConfigApplicationContext context = new AnnotationConfigApplicationContext("crm.server")) {
            context.registerShutdownHook();
            context.getBean(Framework.class).start();
        }
    }
}
