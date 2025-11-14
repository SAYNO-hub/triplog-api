package com.triplog.domain.user;

import com.triplog.domain.auth.AuthProvider;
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