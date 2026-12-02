package app.anybook;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

@SpringBootApplication
@ConfigurationPropertiesScan
public class AnyBookApplication {
    public static void main(String[] args) {
        SpringApplication.run(AnyBookApplication.class, args);
    }
}
