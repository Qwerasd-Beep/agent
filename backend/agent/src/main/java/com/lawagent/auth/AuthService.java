package com.lawagent.auth;

import com.lawagent.common.ApiException;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

@Service
public class AuthService {

    private static final Pattern USERNAME = Pattern.compile("[a-zA-Z0-9_.-]{3,40}");

    private final UserAccountRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    public AuthService(UserAccountRepository userRepository, PasswordEncoder passwordEncoder) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Transactional
    public UserView invite(String username, String password, String displayName, UserAccount.Role role) {
        String normalizedUsername = username.trim().toLowerCase(Locale.ROOT);
        if (!USERNAME.matcher(normalizedUsername).matches()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_USERNAME",
                    "用户名只能包含字母、数字、点、下划线和短横线，长度 3-40");
        }
        if (password == null || password.length() < 12) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "WEAK_PASSWORD", "密码至少需要 12 个字符");
        }
        if (userRepository.findByUsername(normalizedUsername).isPresent()) {
            throw new ApiException(HttpStatus.CONFLICT, "USERNAME_EXISTS", "用户名已存在");
        }
        String name = displayName == null || displayName.isBlank()
                ? normalizedUsername
                : displayName.trim();
        UserAccount account = userRepository.create(normalizedUsername,
                passwordEncoder.encode(password), name, role);
        return UserView.from(account);
    }

    public UserView view(LawPrincipal principal) {
        return new UserView(principal.userId(), principal.username(), principal.displayName(), principal.role());
    }

    public record InviteRequest(
            @jakarta.validation.constraints.NotBlank String username,
            @jakarta.validation.constraints.NotBlank String password,
            String displayName,
            UserAccount.Role role
    ) {
        public UserAccount.Role safeRole() {
            return role == null ? UserAccount.Role.USER : role;
        }
    }

    public record UserView(
            java.util.UUID id,
            String username,
            String displayName,
            UserAccount.Role role
    ) {
        public static UserView from(UserAccount account) {
            return new UserView(account.id(), account.username(), account.displayName(), account.role());
        }
    }
}
