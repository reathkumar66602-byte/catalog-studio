package com.catalogstudio.notification.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import java.time.Instant;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Table(name = "user_notification_preferences")
public class UserNotificationPreference {

    @Id
    @Column(name = "user_id")
    private Long userId;

    @Column(name = "push_enabled", nullable = false)
    @Builder.Default
    private boolean pushEnabled = true;

    @Column(name = "order_received_enabled", nullable = false)
    @Builder.Default
    private boolean orderReceivedEnabled = true;

    @Column(name = "order_updates_enabled", nullable = false)
    @Builder.Default
    private boolean orderUpdatesEnabled = true;

    @Column(name = "inventory_updates_enabled", nullable = false)
    @Builder.Default
    private boolean inventoryUpdatesEnabled = true;

    @Column(name = "promotions_enabled", nullable = false)
    @Builder.Default
    private boolean promotionsEnabled = true;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @PrePersist
    @PreUpdate
    void touch() {
        updatedAt = Instant.now();
    }

    public static UserNotificationPreference defaults(Long userId) {
        return UserNotificationPreference.builder().userId(userId).build();
    }
}
