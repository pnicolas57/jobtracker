package fr.jobtracker;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

/**
 * Job Tracker — module CV.
 * <ul>
 *   <li>API REST sous {@code /api} (documentation : {@code /swagger-ui.html})</li>
 *   <li>Interface Angular servie depuis {@code classpath:/static} en production</li>
 *   <li>Rendu des CV : templates Thymeleaf {@code templates/cv/<nom>/}, PDF via Gotenberg</li>
 * </ul>
 */
@SpringBootApplication
@ConfigurationPropertiesScan
public class JobTrackerApplication {

    public static void main(String[] args) {
        SpringApplication.run(JobTrackerApplication.class, args);
    }
}
