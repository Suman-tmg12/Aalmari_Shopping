package com.example.aalmari.model;

import jakarta.persistence.*;
import java.io.Serializable;
import java.time.LocalDateTime;

@Entity
@Table(name = "user_notification_state")
@IdClass(UserNotificationState.Key.class)
public class UserNotificationState {
    @Id @Column(name="user_id") private Long userId;
    @Id @Column(name="recipient_role", length=16) private String recipientRole;
    @Column(name="last_seen_at") private LocalDateTime lastSeenAt;
    @Column(name="last_cleared_at") private LocalDateTime lastClearedAt;

    public static class Key implements Serializable {
        private Long userId; private String recipientRole;
        public Key() {} public Key(Long userId, String recipientRole){this.userId=userId;this.recipientRole=recipientRole;}
        public Long getUserId(){return userId;} public void setUserId(Long v){userId=v;} public String getRecipientRole(){return recipientRole;} public void setRecipientRole(String v){recipientRole=v;}
        @Override public boolean equals(Object o){if(!(o instanceof Key k))return false;return java.util.Objects.equals(userId,k.userId)&&java.util.Objects.equals(recipientRole,k.recipientRole);} @Override public int hashCode(){return java.util.Objects.hash(userId,recipientRole);}
    }
    public Long getUserId(){return userId;} public void setUserId(Long v){userId=v;}
    public String getRecipientRole(){return recipientRole;} public void setRecipientRole(String v){recipientRole=v;}
    public LocalDateTime getLastSeenAt(){return lastSeenAt;} public void setLastSeenAt(LocalDateTime v){lastSeenAt=v;}
    public LocalDateTime getLastClearedAt(){return lastClearedAt;} public void setLastClearedAt(LocalDateTime v){lastClearedAt=v;}
}

