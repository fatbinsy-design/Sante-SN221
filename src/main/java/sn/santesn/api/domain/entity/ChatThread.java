package sn.santesn.api.domain.entity;

import jakarta.persistence.*;
import java.time.Instant;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

/** Table "ChatThread" (reprise du schéma Prisma). */
@Entity
@Table(name = "ChatThread")
public class ChatThread {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Integer id;

    @Column(name = "participantAUserId")
    private Integer participantAUserId;

    @Column(name = "participantBUserId")
    private Integer participantBUserId;

    @Column(name = "lastMessageAt")
    private Instant lastMessageAt = Instant.now();

    @CreationTimestamp
    @Column(name = "createdAt", updatable = false)
    private Instant createdAt;

    @UpdateTimestamp
    @Column(name = "updatedAt")
    private Instant updatedAt;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "participantAUserId", insertable = false, updatable = false)
    private User participantA;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "participantBUserId", insertable = false, updatable = false)
    private User participantB;

    public Integer getId() { return id; }
    public void setId(Integer id) { this.id = id; }

    public Integer getParticipantAUserId() { return participantAUserId; }
    public void setParticipantAUserId(Integer participantAUserId) { this.participantAUserId = participantAUserId; }

    public Integer getParticipantBUserId() { return participantBUserId; }
    public void setParticipantBUserId(Integer participantBUserId) { this.participantBUserId = participantBUserId; }

    public Instant getLastMessageAt() { return lastMessageAt; }
    public void setLastMessageAt(Instant lastMessageAt) { this.lastMessageAt = lastMessageAt; }

    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }

    public Instant getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }

    public User getParticipantA() { return participantA; }

    public User getParticipantB() { return participantB; }
}
