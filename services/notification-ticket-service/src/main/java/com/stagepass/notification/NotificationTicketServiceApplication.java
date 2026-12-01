package com.stagepass.notification;

import com.stagepass.common.web.CorrelationIdFilter;
import com.stagepass.common.web.GlobalExceptionHandler;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Import;

@SpringBootApplication
@Import({GlobalExceptionHandler.class, CorrelationIdFilter.class})
public class NotificationTicketServiceApplication {
    public static void main(String[] args) {
        SpringApplication.run(NotificationTicketServiceApplication.class, args);
    }
}
