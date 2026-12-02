package com.lawagent.auth;

import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

@Service
public class LawUserDetailsService implements UserDetailsService {

    private final UserAccountRepository userRepository;

    public LawUserDetailsService(UserAccountRepository userRepository) {
        this.userRepository = userRepository;
    }

    @Override
    public UserDetails loadUserByUsername(String username) throws UsernameNotFoundException {
        UserAccount account = userRepository.findByUsername(username)
                .orElseThrow(() -> new UsernameNotFoundException("账号或密码错误"));
        return new LawPrincipal(account.id(), account.username(), account.passwordHash(),
                account.displayName(), account.role(), account.enabled());
    }
}
