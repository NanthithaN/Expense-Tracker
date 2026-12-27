
package com.expensetracker.config;

import org.junit.jupiter.api.Test;

import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Configuration;

import static org.junit.jupiter.api.Assertions.*;

class SchedulingConfigTest {

    private final ApplicationContextRunner contextRunner =
            new ApplicationContextRunner()
                    .withUserConfiguration(SchedulingConfig.class);

    @Test
    void testSchedulingEnabledWhenPropertyIsMissing() {

        contextRunner.run(context -> {

            assertTrue(context.containsBean("schedulingConfig"));
            assertNotNull(context.getBean(SchedulingConfig.class));

        });
    }

    @Test
    void testSchedulingEnabledWhenPropertyIsTrue() {

        contextRunner
                .withPropertyValues("app.worker.enabled=true")
                .run(context -> {

                    assertTrue(context.containsBean("schedulingConfig"));
                    assertNotNull(context.getBean(SchedulingConfig.class));

                });
    }

    
@Test
void testSchedulingDisabledWhenPropertyIsFalse() {

    contextRunner
            .withPropertyValues("app.worker.enabled=false")
            .run(context -> {

                assertFalse(context.containsBean("schedulingConfig"));

            });
}


    @Test
    void testConfigurationAnnotation() {

        assertTrue(
                SchedulingConfig.class.isAnnotationPresent(Configuration.class)
        );
    }

    @Test
    void testEnableSchedulingAnnotation() {

        assertTrue(
                SchedulingConfig.class.isAnnotationPresent(EnableScheduling.class)
        );
    }

    @Test
    void testConditionalOnPropertyAnnotation() {

        ConditionalOnProperty annotation =
                SchedulingConfig.class.getAnnotation(
                        ConditionalOnProperty.class
                );

        assertNotNull(annotation);
        assertEquals("app.worker", annotation.prefix());
        assertArrayEquals(new String[]{"enabled"}, annotation.name());
        assertEquals("true", annotation.havingValue());
        assertTrue(annotation.matchIfMissing());
    }
}
