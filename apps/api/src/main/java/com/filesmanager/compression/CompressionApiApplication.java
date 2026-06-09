package com.filesmanager.compression;

import com.filesmanager.compression.config.CompressionProperties;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.scheduling.annotation.EnableScheduling;

@EnableScheduling
@SpringBootApplication
@EnableConfigurationProperties(CompressionProperties.class)
public class CompressionApiApplication {

    public static void main(String[] args) {
        SpringApplication.run(CompressionApiApplication.class, args);
    }
}
