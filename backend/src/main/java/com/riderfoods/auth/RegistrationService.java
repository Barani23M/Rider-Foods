package com.riderfoods.auth;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.hibernate.exception.ConstraintViolationException;

@Service
public class RegistrationService {
    private final UserAccountRepository repository;
    private final PasswordEncoder passwordEncoder;

    public RegistrationService(UserAccountRepository repository, PasswordEncoder passwordEncoder) {
        this.repository = repository;
        this.passwordEncoder = passwordEncoder;
    }

    @Transactional
    public UserAccount register(RegistrationRequest request) {
        String phone = normalizePhone(request.phone());
        if (repository.existsByPhoneAndRole(phone, request.role())) {
            throw new DuplicateAccountException();
        }
        UserAccount account = new UserAccount(request.name().trim(), phone,
            passwordEncoder.encode(request.password()), request.role());
        try {
            return repository.saveAndFlush(account);
        } catch (DataIntegrityViolationException exception) {
            Throwable cause = exception.getMostSpecificCause();
            if (cause instanceof ConstraintViolationException violation &&
                "uk_user_accounts_phone_role".equalsIgnoreCase(violation.getConstraintName())) {
                throw new DuplicateAccountException();
            }
            throw exception;
        }
    }

    private static String normalizePhone(String rawPhone) {
        String phone = rawPhone.replaceAll("\\D", "");
        if (phone.length() == 12 && phone.startsWith("91")) {
            phone = phone.substring(2);
        }
        return phone;
    }
}
