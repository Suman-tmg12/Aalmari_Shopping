-- Aalmari high-volume notification system
-- Run once on a shared MySQL database used by both Aalmari and AalmariAdminPortal.

CREATE TABLE IF NOT EXISTS notifications (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    recipient_id BIGINT UNSIGNED NOT NULL,
    recipient_role VARCHAR(16) NOT NULL,
    actor_id BIGINT UNSIGNED NULL,
    category VARCHAR(16) NOT NULL,
    event_type VARCHAR(64) NOT NULL,
    entity_type VARCHAR(32) NULL,
    entity_id BIGINT UNSIGNED NULL,
    group_key VARCHAR(160) NULL,
    dedup_key VARCHAR(220) NULL,
    title VARCHAR(160) NOT NULL,
    message VARCHAR(1000) NOT NULL,
    action_url VARCHAR(500) NULL,
    metadata_json JSON NULL,
    is_read TINYINT(1) NOT NULL DEFAULT 0,
    read_at TIMESTAMP NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_notifications_dedup (dedup_key),
    KEY idx_notifications_feed (recipient_id, recipient_role, created_at DESC, id DESC),
    KEY idx_notifications_unread (recipient_id, recipient_role, is_read, created_at DESC),
    KEY idx_notifications_group (recipient_id, group_key, created_at DESC),
    KEY idx_notifications_category (recipient_id, recipient_role, category, created_at DESC, id DESC)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS user_notification_state (
    user_id BIGINT UNSIGNED NOT NULL,
    recipient_role VARCHAR(16) NOT NULL,
    last_seen_at TIMESTAMP NULL,
    last_cleared_at TIMESTAMP NULL,
    PRIMARY KEY (user_id, recipient_role)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

