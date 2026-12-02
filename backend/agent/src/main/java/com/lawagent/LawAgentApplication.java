package com.lawagent;

import com.lawagent.config.LawAgentProperties;
import com.lawagent.config.LegalFeatureProperties;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableConfigurationProperties({LawAgentProperties.class, LegalFeatureProperties.class})
@EnableScheduling
public class LawAgentApplication {

    public static void main(String[] args) {
        SpringApplication application = new SpringApplication(LawAgentApplication.class);
        application.setAdditionalProfiles("lawagent");
        application.run(args);
    }
}
