package com.dongclaw.backend;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.annotation.EnableScheduling;

@EnableAsync
@EnableScheduling
@SpringBootApplication
public class DongclawBackendApplication {

    public static void main(String[] args) {
        final ConfigurableApplicationContext context =
                SpringApplication.run(DongclawBackendApplication.class, args);
        if (context.getEnvironment().containsProperty("dongclaw.command")) {
            context.close();
        }
    }
}
