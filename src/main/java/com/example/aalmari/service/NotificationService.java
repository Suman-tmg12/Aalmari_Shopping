package com.example.aalmari.service;

import com.example.aalmari.model.Notification;
import com.example.aalmari.model.UserNotificationState;
import com.example.aalmari.repository.NotificationRepository;
import com.example.aalmari.repository.UserNotificationStateRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.PageRequest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.*;

@Service
public class NotificationService {
    public record Item(Long id, String category, String eventType, String entityType, Long entityId,
                       String groupKey, String title, String message, String actionUrl, String metadataJson,
                       boolean read, String createdAt) {}
    public record Feed(long unreadCount, List<Item> items, String nextCursor, boolean hasMore) {}

    private final NotificationRepository notifications;
    private final UserNotificationStateRepository states;
    private final JdbcTemplate jdbc;
    private final int retentionDays;

    public NotificationService(NotificationRepository notifications,
                               UserNotificationStateRepository states,
                               JdbcTemplate jdbc,
                               @Value("${aalmari.notifications.retention-days:90}") int retentionDays) {
        this.notifications = notifications; this.states = states; this.jdbc = jdbc;
        this.retentionDays = Math.max(1, retentionDays);
    }

    @Transactional
    public Notification emit(Long recipientId, String role, Long actorId, String category,
                             String eventType, String entityType, Long entityId, String groupKey,
                             String dedupKey, String title, String message, String actionUrl,
                             String metadataJson, int collapseMinutes) {
        if (dedupKey != null) {
            Optional<Notification> existing = notifications.findByDedupKey(dedupKey);
            if (existing.isPresent()) return existing.get();
        }
        if (groupKey != null && collapseMinutes > 0) {
            Optional<Notification> grouped = notifications.findFirstByRecipientIdAndRecipientRoleAndGroupKeyAndCreatedAtAfterOrderByCreatedAtDesc(
                    recipientId, role, groupKey, LocalDateTime.now().minusMinutes(collapseMinutes));
            if (grouped.isPresent()) {
                Notification n = grouped.get();
                n.setTitle(title); n.setMessage(message); n.setActionUrl(actionUrl);
                n.setMetadataJson(metadataJson); n.setCreatedAt(LocalDateTime.now()); n.setRead(false); n.setReadAt(null);
                return notifications.save(n);
            }
        }
        Notification n = new Notification();
        n.setRecipientId(recipientId); n.setRecipientRole(role); n.setActorId(actorId);
        n.setCategory(category); n.setEventType(eventType); n.setEntityType(entityType); n.setEntityId(entityId);
        n.setGroupKey(groupKey); n.setDedupKey(dedupKey); n.setTitle(title); n.setMessage(message);
        n.setActionUrl(actionUrl); n.setMetadataJson(metadataJson);
        try { return notifications.save(n); } catch (RuntimeException duplicate) {
            if (dedupKey != null) return notifications.findByDedupKey(dedupKey).orElseThrow(() -> duplicate);
            throw duplicate;
        }
    }

    @Transactional(readOnly=true)
    public Feed feed(Long recipientId, String role, boolean unreadOnly, String category, int limit, String cursor) {
        limit = Math.max(1, Math.min(limit, 50));
        Object[] parsed = decodeCursor(cursor);
        LocalDateTime cleared = state(recipientId, role).map(UserNotificationState::getLastClearedAt).orElse(null);
        LocalDateTime lastSeen = state(recipientId, role).map(UserNotificationState::getLastSeenAt).orElse(null);
        if (lastSeen == null) lastSeen = LocalDateTime.of(1970,1,1,0,0);

        List<Notification> rows = notifications.findCursorFeed(recipientId, role,
                blank(category), unreadOnly, lastSeen,
                (LocalDateTime) parsed[0], (Long) parsed[1], cleared,
                PageRequest.of(0, limit + 1));
        boolean hasMore = rows.size() > limit;
        if (hasMore) rows = rows.subList(0, limit);
        String nextCursor = rows.isEmpty() ? null : encodeCursor(rows.get(rows.size()-1));

        long unread = unreadCount(recipientId, role);
        List<Item> items = rows.stream().map(n -> new Item(n.getId(), n.getCategory(), n.getEventType(),
                n.getEntityType(), n.getEntityId(), n.getGroupKey(), n.getTitle(), n.getMessage(),
                n.getActionUrl(), n.getMetadataJson(), n.isRead(), n.getCreatedAt().toString())).toList();
        return new Feed(unread, items, hasMore ? nextCursor : null, hasMore);
    }

    @Transactional(readOnly=true)
    public long unreadCount(Long recipientId, String role) {
        UserNotificationState state = state(recipientId, role).orElse(null);
        LocalDateTime lastSeen = state == null ? null : state.getLastSeenAt();
        LocalDateTime cleared = state == null ? null : state.getLastClearedAt();
        long total = notifications.countUnreadFeed(recipientId, role, lastSeen, cleared);
        return total;
    }

    @Transactional
    public void markSeen(Long recipientId, String role) {
        UserNotificationState state = states.findById(new UserNotificationState.Key(recipientId, role)).orElseGet(() -> {
            UserNotificationState s = new UserNotificationState(); s.setUserId(recipientId); s.setRecipientRole(role); return s;
        });
        LocalDateTime now = LocalDateTime.now();
        state.setLastSeenAt(now); state.setLastClearedAt(now); states.save(state);
    }

    @Transactional
    public boolean markRead(Long recipientId, String role, Long notificationId) {
        Optional<Notification> n = notifications.findByIdAndRecipientIdAndRecipientRole(notificationId, recipientId, role);
        if (n.isEmpty()) return false;
        Notification x = n.get();
        if (!x.isRead()) { x.setRead(true); x.setReadAt(LocalDateTime.now()); notifications.save(x); }
        return true;
    }

    @Scheduled(cron = "${aalmari.notifications.cleanup-cron:0 30 3 * * *}")
    @Transactional
    public void cleanupRetainedNotifications() {
        LocalDateTime cutoff = LocalDateTime.now().minusDays(retentionDays);
        int deleted = jdbc.update("DELETE FROM notifications WHERE created_at < ? LIMIT 500", cutoff);
        if (deleted > 0) jdbc.update("DELETE FROM user_notification_state WHERE last_seen_at < ? AND last_cleared_at < ?", cutoff, cutoff);
    }

    private Optional<UserNotificationState> state(Long id, String role) {
        return states.findById(new UserNotificationState.Key(id, role));
    }
    private static String blank(String v){ return v==null||v.isBlank()?null:v.toUpperCase(Locale.ROOT); }

    private static String encodeCursor(Notification n) {
        String raw = n.getCreatedAt().toString()+"|"+n.getId();
        return Base64.getUrlEncoder().withoutPadding().encodeToString(raw.getBytes(StandardCharsets.UTF_8));
    }
    private static Object[] decodeCursor(String cursor) {
        if (cursor==null||cursor.isBlank()) return new Object[]{null,0L};
        try { String raw = new String(Base64.getUrlDecoder().decode(cursor), StandardCharsets.UTF_8);
              int p=raw.lastIndexOf('|'); return new Object[]{LocalDateTime.parse(raw.substring(0,p)), Long.parseLong(raw.substring(p+1))};
        } catch (Exception e) { return new Object[]{null,0L}; }
    }
}

