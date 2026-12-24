package com.riderfoods.auth;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface UserAccountRepository extends JpaRepository<UserAccount, String> {
    boolean existsByPhoneAndRole(String phone, AccountRole role);

    Optional<UserAccount> findByPhoneAndRole(String phone, AccountRole role);

    List<UserAccount> findAllByRoleOrderByCreatedAtDesc(AccountRole role);
}
