package org.mahedi.user.bootstrap;

import lombok.RequiredArgsConstructor;
import org.mahedi.user.dto.Roles;
import org.mahedi.user.entity.Authority;
import org.mahedi.user.entity.Role;
import org.mahedi.user.entity.User;
import org.mahedi.user.repository.AuthorityRepository;
import org.mahedi.user.repository.RoleRepository;
import org.mahedi.user.repository.UserRepository;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Component
@RequiredArgsConstructor
public class InitialUserSetup {

    private final BCryptPasswordEncoder bCryptPasswordEncoder;
    private final AuthorityRepository authorityRepository;
    private final RoleRepository roleRepository;
    private final UserRepository userRepository;

    @EventListener
    @Transactional
    public void onApplicationEvent(ApplicationReadyEvent event) {
        Authority readAuthority = createAuthority("READ");
        Authority writeAuthority = createAuthority("WRITE");
        Authority deleteAuthority = createAuthority("DELETE");

        createRole(Roles.ROLE_USER.name(), List.of(readAuthority, writeAuthority));
        Role adminRole = createRole(Roles.ROLE_ADMIN.name(), List.of(readAuthority, writeAuthority, deleteAuthority));
        if (adminRole == null) {
            return;
        }

        createAdminUser(adminRole);

    }

    @Transactional
    protected Authority createAuthority(String authorityName) {
        Authority authority = authorityRepository.findByName(authorityName);
        if (authority == null) {
            authority = new Authority();
            authority.setName(authorityName);
            authorityRepository.save(authority);
        }
        return authority;
    }

    @Transactional
    protected Role createRole(String roleName, List<Authority> authorities) {
        Role role = roleRepository.findByName(roleName);
        if (role == null) {
            role = new Role();
            role.setName(roleName);
            role.setAuthorities(authorities);
            roleRepository.save(role);
        }
        return role;
    }

    @Transactional
    protected void createAdminUser(Role adminRole) {
        User admin = new User();
        admin.setFirstName("Craig");
        admin.setLastName("David");
        admin.setEmail("banglaud@gmail.com");
        admin.setPassword(bCryptPasswordEncoder.encode("test"));
        admin.setRoles(List.of(adminRole));

        User storedUser = userRepository.findUserByEmail("banglaud@gmail.com");
        if (storedUser == null) {
            userRepository.save(admin);
        }

    }
}
