package com.lawagent.auth;

import com.lawagent.config.LawAgentProperties;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

@Component
public class BootstrapAdminInitializer implements ApplicationRunner {

    private final UserAccountRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final LawAgentProperties properties;

    public BootstrapAdminInitializer(UserAccountRepository userRepository,
                                     PasswordEncoder passwordEncoder,
                                     LawAgentProperties properties) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.properties = properties;
    }

    @Override
    public void run(ApplicationArguments args) {
        LawAgentProperties.BootstrapAdmin admin = properties.bootstrapAdmin();
        if (admin == null || admin.username() == null || admin.username().isBlank()) {
            return;
        }
        if (admin.password() == null || admin.password().equals("change-me-now")) {
            throw new IllegalStateException(
                    "LAW_AGENT_ADMIN_PASSWORD must be configured with a strong non-default value");
        }
        userRepository.findByUsername(admin.username()).orElseGet(() ->
                userRepository.create(admin.username(), passwordEncoder.encode(admin.password()),
                        "系统管理员", UserAccount.Role.ADMIN));
    }
}
