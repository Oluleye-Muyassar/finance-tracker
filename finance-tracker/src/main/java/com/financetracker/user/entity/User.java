package com.financetracker.user.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import java.time.LocalDateTime;

/**
 * TUTORIAL: JPA Entity — the User
 * ---------------------------------
 * This class maps directly to the "users" table created by V1__create_users.sql.
 * It is a pure data-persistence class — it knows nothing about HTTP, security,
 * or business rules. That separation keeps the code clean and testable.
 *
 * KEY DESIGN DECISION — Why doesn't User implement UserDetails?
 *   Many tutorials make User implement Spring Security's UserDetails interface
 *   directly. That works, but it mixes two unrelated concerns:
 *     1. Database persistence  (JPA / Hibernate)
 *     2. Authentication        (Spring Security)
 *
 *   Problems with mixing them:
 *     - JPA can create lazy-loading proxies of User; Spring Security tries
 *       to call methods on those proxies inside the filter chain → errors.
 *     - The User entity becomes responsible for security policy
 *       (isAccountLocked, isExpired etc.) which it shouldn't know about.
 *
 *   Solution: Adapter Pattern.
 *     User           → database record (this class)
 *     UserPrincipal  → wraps User, implements UserDetails for Spring Security
 *   Spring Security only ever sees UserPrincipal. User stays clean.
 *
 * LOMBOK ANNOTATIONS:
 *   @Getter / @Setter     — generates getters and setters for all fields
 *   @NoArgsConstructor    — JPA requires a no-argument constructor to instantiate entities
 *   @AllArgsConstructor   — used internally by @Builder
 *   @Builder              — enables the fluent builder: User.builder().email("x").build()
 *
 * JPA ANNOTATIONS:
 *   @Entity               — tells Hibernate this class maps to a DB table
 *   @Table(name="users")  — specifies the exact table name
 *   @Id                   — marks the primary key field
 *   @GeneratedValue       — DB auto-increments the ID (PostgreSQL BIGSERIAL)
 *   @Column               — customises the column: nullable, unique, updatable etc.
 *
 * @CreationTimestamp (Hibernate):
 *   Automatically sets createdAt to NOW() when the entity is first persisted.
 *   updatable = false prevents accidental overwrites on subsequent UPDATE calls.
 */
@Entity
@Table(name = "users")
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class User {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** Email is both the login identifier and the JWT subject ("sub" claim). */
    @Column(nullable = false, unique = true)
    private String email;

    /**
     * Stores a BCrypt hash — NEVER the plain-text password.
     * BCrypt output always looks like: $2a$10$N9qo8uLO...
     * The PasswordEncoder in SecurityConfig handles hashing on register
     * and comparison on login — we never touch the raw password here.
     */
    @Column(nullable = false)
    private String password;

    @Column(nullable = false)
    private String name;

    @CreationTimestamp
    @Column(updatable = false)
    private LocalDateTime createdAt;
}
