package com.request2w1n.core.models;

import com.request2w1n.core.constants.AuthConstants;
import com.request2w1n.core.models.enums.RoleType;
import jakarta.persistence.*;
import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import java.time.Instant;

/**
 * Refresh-токен хранится в БД в виде SHA-256 хеша (сам токен — только у клиента в HttpOnly cookie)
 */
@Entity
@Table(name = "refresh_token")
@NoArgsConstructor
@Getter
@Setter
public class RefreshToken {

    @Id
    @Column(name = "id")
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "token_seq")
    @SequenceGenerator(name = "token_seq", sequenceName = "token_id_seq", allocationSize = 1)
    private Long id;

    @Column(name = "is_active", nullable = false)
    private boolean isActive = true;

    @Column(name = "token_hash", nullable = false, unique = true)
    private String tokenHash;

    // User links
    // Много токенов ссылаются на одного пользователя
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Setter
    @NotNull
    @Getter
    @Enumerated(EnumType.STRING)
    @Column(name = "role", nullable = false)
    private RoleType role;

    @Column(name = "ip_address")
    private String ipAddress;

    // Time validation data
    @Column(name = "created_at", nullable = false)
    private Instant createdAt;
    @Column(name = "expires_at", nullable = false)
    private Instant expiresAt;

    @Version
    private Long version;

    public RefreshToken(
        String tokenHash,
        User user,
        RoleType role,
        String userIp
    ) {
        Instant now = Instant.now();
        this.user = user;
        this.role = role;
        this.tokenHash = tokenHash;
        this.ipAddress = userIp;
        this.createdAt = now;
        this.expiresAt = now.plus(AuthConstants.REFRESH_TOKEN_EXPIRATION);
    }

    public boolean isExpired() {
        return Instant.now().isAfter(this.expiresAt);
    }
}
