package com.triplog.domain.user.repository;

import com.triplog.domain.auth.model.AuthProvider;
import com.triplog.domain.user.model.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface UserRepository extends JpaRepository<User, Long> {

    Optional<User> findByProviderAndEmail(User.Provider provider, String email);
    Optional<User> findByEmail(String email);

    boolean existsByEmailAndProvider(String email, AuthProvider provider);

    Optional<User> findByEmailAndProvider(String email, AuthProvider provider);
}