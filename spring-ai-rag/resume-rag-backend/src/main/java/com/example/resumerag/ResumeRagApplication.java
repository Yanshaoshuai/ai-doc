package com.example.resumerag;

import com.example.resumerag.config.AppRagProperties;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;

@SpringBootApplication
@EnableConfigurationProperties(AppRagProperties.class)
public class ResumeRagApplication {

    public static void main(String[] args) {
        SpringApplication.run(ResumeRagApplication.class, args);
    }
}
