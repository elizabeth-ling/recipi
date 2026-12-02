package com.recipi.user;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.PostLoad;
import jakarta.persistence.PostPersist;
import jakarta.persistence.Table;
import jakarta.persistence.Transient;
import java.time.Instant;
import java.util.UUID;
import org.springframework.data.domain.Persistable;

/** A Recipi account ({@code users}). Never leaves the service layer. */
@Entity
@Table(name = "users")
public class User implements Persistable<UUID> {

    @Id private UUID id;

    @Column(columnDefinition = "citext", nullable = false)
    private String email;

    @Column(nullable = false)
    private String username;

    @Column(name = "display_name", nullable = false)
    private String displayName;

    @Column(nullable = false)
    private String bio;

    @Column(name = "avatar_media_id")
    private UUID avatarMediaId;

    @Column(name = "password_hash", nullable = false)
    private String passwordHash;

    @Column(name = "ranking_version", nullable = false)
    private int rankingVersion;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Transient private boolean isNew = true;

    protected User() {}

    @PostLoad
    @PostPersist
    void markNotNew() {
        this.isNew = false;
    }

    @Override
    public boolean isNew() {
        return isNew;
    }

    public User(
            String email, String username, String displayName, String passwordHash, Instant now) {
        this.id = UUID.randomUUID();
        this.email = email;
        this.username = username;
        this.displayName = displayName;
        this.bio = "";
        this.passwordHash = passwordHash;
        this.createdAt = now;
        this.updatedAt = now;
    }

    @Override
    public UUID getId() {
        return id;
    }

    public String getEmail() {
        return email;
    }

    public String getUsername() {
        return username;
    }

    public String getDisplayName() {
        return displayName;
    }

    public String getBio() {
        return bio;
    }

    public UUID getAvatarMediaId() {
        return avatarMediaId;
    }

    public String getPasswordHash() {
        return passwordHash;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    public void updateProfile(String displayName, String bio, Instant now) {
        if (displayName != null) {
            this.displayName = displayName;
        }
        if (bio != null) {
            this.bio = bio;
        }
        this.updatedAt = now;
    }
}
