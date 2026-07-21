package dev.glassbox;

import dev.glassbox.config.GlassboxProperties;
import dev.glassbox.config.DotenvLoader;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
@EnableConfigurationProperties(GlassboxProperties.class)
public class GlassboxApplication {

    public static void main(String[] args) {
        DotenvLoader.load();
        SpringApplication.run(GlassboxApplication.class, args);
    }
}
