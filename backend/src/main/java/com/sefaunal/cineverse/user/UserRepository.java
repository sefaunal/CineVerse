package com.sefaunal.cineverse.user;

import org.springframework.data.mongodb.repository.MongoRepository;

import java.util.Optional;

public interface UserRepository extends MongoRepository<User, String> {

    Optional<User> findByUsernameKey(String usernameKey);

    boolean existsByUsernameKey(String usernameKey);

    boolean existsByEmailKey(String emailKey);

    boolean existsByRole(Role role);

    boolean existsByRoleAndStatusAndIdNot(Role role, UserStatus status, String id);
}
