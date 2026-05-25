package com.financetracker.user.repository;

import com.financetracker.user.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;

/**
 * TUTORIAL: Spring Data JPA Repository
 * --------------------------------------
 * By extending JpaRepository<User, Long> Spring Data automatically generates
 * a complete CRUD implementation at runtime — no SQL or boilerplate needed:
 *   save(user)        → INSERT or UPDATE
 *   findById(id)      → SELECT WHERE id = ?
 *   findAll()         → SELECT *
 *   delete(user)      → DELETE WHERE id = ?
 *   count()           → SELECT COUNT(*)
 *
 * The two generic parameters are:
 *   User  → the entity type this repository manages
 *   Long  → the type of its primary key
 *
 * DERIVED QUERY METHODS:
 *   Spring Data reads the method name and generates the SQL automatically.
 *   This follows a strict naming convention: find...By<FieldName>(value).
 *
 *   findByEmail(email)
 *     → SELECT * FROM users WHERE email = ?
 *     Returns Optional<User> — forces the caller to handle "not found" explicitly.
 *     Using Optional prevents NullPointerException and makes intent clear.
 *
 *   existsByEmail(email)
 *     → SELECT COUNT(*) > 0 FROM users WHERE email = ?
 *     More efficient than findByEmail for existence checks — no need to load
 *     the full entity when we only want a boolean answer.
 *
 * Used by:
 *   SecurityConfig.userDetailsService() — loads user by email on every authenticated request
 *   AuthService.register()             — checks for duplicate email before saving
 *   AuthService.login()                — loads user after credential verification
 */
public interface UserRepository extends JpaRepository<User, Long> {
    Optional<User> findByEmail(String email);
    boolean existsByEmail(String email);
}
