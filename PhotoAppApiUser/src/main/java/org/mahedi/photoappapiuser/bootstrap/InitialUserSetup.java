package org.mahedi.photoappapiuser.bootstrap;

import lombok.RequiredArgsConstructor;
import org.mahedi.photoappapiuser.dto.Roles;
import org.mahedi.photoappapiuser.entity.Authority;
import org.mahedi.photoappapiuser.entity.Role;
import org.mahedi.photoappapiuser.entity.User;
import org.mahedi.photoappapiuser.repository.AuthorityRepository;
import org.mahedi.photoappapiuser.repository.RoleRepository;
import org.mahedi.photoappapiuser.repository.UserRepository;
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
    protected User createAdminUser(Role adminRole) {
        User admin = new User();
        admin.setFirstName("Mahedi");
        admin.setLastName("Hasan");
        admin.setEmail("example@example.com");
        admin.setPassword(bCryptPasswordEncoder.encode("test"));
        admin.setRoles(List.of(adminRole));

        User storedUser = userRepository.findUserByEmail("example@example.com");
        if (storedUser == null) {
            return userRepository.save(admin);
        }

        return admin;
    }
}
