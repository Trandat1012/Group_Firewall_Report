package com.gymmanagement.api.notification.entity;

import com.gymmanagement.api.auth.entity.AppUser;
import com.gymmanagement.api.shared.entity.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.Index;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.Instant;

@Entity
@Table(name = "notifications", indexes = {
        @Index(name = "idx_notifications_recipient_created", columnList = "recipient_id,created_at"),
        @Index(name = "idx_notifications_recipient_read", columnList = "recipient_id,is_read")
})
public class Notification extends BaseEntity {
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "recipient_id", nullable = false)
    private AppUser recipient;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private NotificationType type;

    @Column(nullable = false, length = 200)
    private String title;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String content;

    @Column(name = "is_read", nullable = false)
    private boolean read;

    @Column(name = "read_at")
    private Instant readAt;

    @Column(name = "reference_type", length = 30)
    private String referenceType;

    @Column(name = "reference_id")
    private java.util.UUID referenceId;

    protected Notification() {
    }

    public Notification(AppUser recipient, NotificationType type, String title, String content) {
        this.recipient = recipient;
        this.type = type;
        this.title = title;
        this.content = content;
        this.read = false;
    }

    public Notification(AppUser recipient, NotificationType type, String title, String content,
                        String referenceType, java.util.UUID referenceId) {
        this(recipient, type, title, content);
        this.referenceType = referenceType;
        this.referenceId = referenceId;
    }

    public AppUser getRecipient() { return recipient; }
    public NotificationType getType() { return type; }
    public String getTitle() { return title; }
    public String getContent() { return content; }
    public boolean isRead() { return read; }
    public Instant getReadAt() { return readAt; }
    public String getReferenceType() { return referenceType; }
    public java.util.UUID getReferenceId() { return referenceId; }

    public void markAsRead(Instant instant) {
        read = true;
        readAt = instant;
    }
}
