package com.catalogstudio.notification.repository;

import com.catalogstudio.notification.entity.UserNotificationPreference;
import org.springframework.data.jpa.repository.JpaRepository;

public interface UserNotificationPreferenceRepository extends JpaRepository<UserNotificationPreference, Long> {
}
