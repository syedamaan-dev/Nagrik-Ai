package in.tekmaan.nagrik;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

@SpringBootApplication
@ConfigurationPropertiesScan
public class NagrikApplication {

    public static void main(String[] args) {
        SpringApplication.run(NagrikApplication.class, args);
    }
}
