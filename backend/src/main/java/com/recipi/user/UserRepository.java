package com.recipi.user;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface UserRepository extends JpaRepository<User, UUID> {

    Optional<User> findByUsername(String username);

    boolean existsByUsername(String username);

    /** Case-insensitive via {@code citext}; the explicit cast keeps the comparison in citext. */
    @Query(value = "SELECT * FROM users WHERE email = CAST(:email AS citext)", nativeQuery = true)
    Optional<User> findByEmailIgnoreCase(@Param("email") String email);

    @Query(
            value = "SELECT EXISTS (SELECT 1 FROM users WHERE email = CAST(:email AS citext))",
            nativeQuery = true)
    boolean existsByEmailIgnoreCase(@Param("email") String email);

    /**
     * Username prefix search using {@code users_username_prefix_idx}. {@code prefixPattern} must
     * already be LIKE-escaped and end in {@code %}.
     */
    @Query(
            value =
                    "SELECT * FROM users WHERE username LIKE :prefixPattern ESCAPE '\\'"
                            + " ORDER BY username COLLATE \"C\" LIMIT :limit",
            nativeQuery = true)
    List<User> searchByUsernamePrefix(
            @Param("prefixPattern") String prefixPattern, @Param("limit") int limit);
}
