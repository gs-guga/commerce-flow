
package dev.commerceflow.inventory_service;

import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.TestPropertySource;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Inherited;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

@Documented
@Inherited
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.TYPE)
@SpringBootTest
@Import({
        PostgresTestConfiguration.class,
        InventoryMessagingTestConfiguration.class
})
@TestPropertySource(properties = {
        "jwt.secret=dGVzdC1jb21tZXJjZWZsb3ctaW52ZW50b3J5LWp3dC1zZWNyZXQta2V5LTIwMjY=",
        "catalog-service.base-url=http://localhost:8081",
        "inventory.reservations.expiration.fixed-delay-ms=3600000",
        "spring.rabbitmq.dynamic=false",
        "commerce.messaging.consumer.enabled=false",
        "commerce.messaging.outbox.initial-delay-ms=3600000",
        "commerce.messaging.outbox.poll-interval-ms=3600000"
})
public @interface InventoryIntegrationTest {
}
