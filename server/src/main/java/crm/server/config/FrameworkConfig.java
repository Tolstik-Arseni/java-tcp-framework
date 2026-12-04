package crm.server.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import core.Framework;
import crm.server.network.BusinessExceptionMapper;
import crm.server.idempotency.IdempotencyMiddleware;
import integration.security.SpringSecurityPlugin;
import integration.spring.SpringPlugin;
import integration.validation.JakartaValidationPlugin;
import jakarta.validation.Validator;
import org.openapitools.jackson.nullable.JsonNullableModule;
import org.springframework.context.ApplicationContext;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.Environment;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.validation.beanvalidation.LocalValidatorFactoryBean;

@Configuration
public class FrameworkConfig {
    @Bean
    public ObjectMapper objectMapper() {
        return new ObjectMapper()
                .registerModule(new JavaTimeModule())
                .registerModule(new JsonNullableModule())
                .disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);
    }

    @Bean
    public LocalValidatorFactoryBean validator() {
        return new LocalValidatorFactoryBean();
    }

    @Bean(destroyMethod = "close")
    public Framework framework(ApplicationContext context, AuthenticationManager authenticationManager,
                               Validator validator, ObjectMapper objectMapper, Environment env,
                               BusinessExceptionMapper businessExceptionMapper, IdempotencyMiddleware idempotencyMiddleware) {
        return Framework.builder()
                .port(env.getProperty("server.port", Integer.class, 9090))
                .objectMapper(objectMapper)
                .exceptionMapper(businessExceptionMapper)
                .plugin(new SpringPlugin(context))
                .plugin(new SpringSecurityPlugin(authenticationManager))
                .plugin(new JakartaValidationPlugin(validator))
                .plugin(builder -> builder.middleware(idempotencyMiddleware))
                .build();
    }
}
