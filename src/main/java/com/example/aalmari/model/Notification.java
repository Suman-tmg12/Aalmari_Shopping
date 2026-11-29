package com.example.aalmari.model;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "notifications", indexes = {
        @Index(name = "idx_notifications_feed", columnList = "recipient_id,recipient_role,created_at,id"),
        @Index(name = "idx_notifications_unread", columnList = "recipient_id,recipient_role,is_read,created_at"),
        @Index(name = "idx_notifications_group", columnList = "recipient_id,group_key,created_at")
})
public class Notification {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(name="recipient_id", nullable=false) private Long recipientId;
    @Column(name="recipient_role", nullable=false, length=16) private String recipientRole;
    @Column(name="actor_id") private Long actorId;
    @Column(nullable=false, length=16) private String category;
    @Column(name="event_type", nullable=false, length=64) private String eventType;
    @Column(name="entity_type", length=32) private String entityType;
    @Column(name="entity_id") private Long entityId;
    @Column(name="group_key", length=160) private String groupKey;
    @Column(name="dedup_key", length=220, unique=true) private String dedupKey;
    @Column(nullable=false, length=160) private String title;
    @Column(nullable=false, length=1000) private String message;
    @Column(name="action_url", length=500) private String actionUrl;
    @Column(name="metadata_json", columnDefinition="json") private String metadataJson;
    @Column(name="is_read", nullable=false) private boolean read;
    @Column(name="read_at") private LocalDateTime readAt;
    @Column(name="created_at", nullable=false, updatable=false) private LocalDateTime createdAt = LocalDateTime.now();

    public Long getId(){return id;} public void setId(Long id){this.id=id;}
    public Long getRecipientId(){return recipientId;} public void setRecipientId(Long v){recipientId=v;}
    public String getRecipientRole(){return recipientRole;} public void setRecipientRole(String v){recipientRole=v;}
    public Long getActorId(){return actorId;} public void setActorId(Long v){actorId=v;}
    public String getCategory(){return category;} public void setCategory(String v){category=v;}
    public String getEventType(){return eventType;} public void setEventType(String v){eventType=v;}
    public String getEntityType(){return entityType;} public void setEntityType(String v){entityType=v;}
    public Long getEntityId(){return entityId;} public void setEntityId(Long v){entityId=v;}
    public String getGroupKey(){return groupKey;} public void setGroupKey(String v){groupKey=v;}
    public String getDedupKey(){return dedupKey;} public void setDedupKey(String v){dedupKey=v;}
    public String getTitle(){return title;} public void setTitle(String v){title=v;}
    public String getMessage(){return message;} public void setMessage(String v){message=v;}
    public String getActionUrl(){return actionUrl;} public void setActionUrl(String v){actionUrl=v;}
    public String getMetadataJson(){return metadataJson;} public void setMetadataJson(String v){metadataJson=v;}
    public boolean isRead(){return read;} public void setRead(boolean v){read=v;}
    public LocalDateTime getReadAt(){return readAt;} public void setReadAt(LocalDateTime v){readAt=v;}
    public LocalDateTime getCreatedAt(){return createdAt;} public void setCreatedAt(LocalDateTime v){createdAt=v;}
}

