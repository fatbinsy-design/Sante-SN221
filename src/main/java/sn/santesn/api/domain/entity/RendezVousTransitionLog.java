package sn.santesn.api.domain.entity;

import jakarta.persistence.*;
import java.time.Instant;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
import sn.santesn.api.domain.enums.Role;
import sn.santesn.api.domain.enums.StatutRendezVous;

/** Table "RendezVousTransitionLog" (reprise du schéma Prisma). */
@Entity
@Table(name = "RendezVousTransitionLog")
public class RendezVousTransitionLog {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Integer id;

    @Column(name = "rendezVousId")
    private Integer rendezVousId;

    @Enumerated(EnumType.STRING)
    @Column(name = "fromStatut")
    private StatutRendezVous fromStatut;

    @Enumerated(EnumType.STRING)
    @Column(name = "toStatut")
    private StatutRendezVous toStatut;

    @Enumerated(EnumType.STRING)
    @Column(name = "actorRole")
    private Role actorRole;

    @Column(name = "actorUserId")
    private Integer actorUserId;

    @Column(name = "reason")
    private String reason;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "metadata", columnDefinition = "jsonb")
    private java.util.Map<String, Object> metadata;

    @CreationTimestamp
    @Column(name = "createdAt", updatable = false)
    private Instant createdAt;

    public Integer getId() { return id; }
    public void setId(Integer id) { this.id = id; }

    public Integer getRendezVousId() { return rendezVousId; }
    public void setRendezVousId(Integer rendezVousId) { this.rendezVousId = rendezVousId; }

    public StatutRendezVous getFromStatut() { return fromStatut; }
    public void setFromStatut(StatutRendezVous fromStatut) { this.fromStatut = fromStatut; }

    public StatutRendezVous getToStatut() { return toStatut; }
    public void setToStatut(StatutRendezVous toStatut) { this.toStatut = toStatut; }

    public Role getActorRole() { return actorRole; }
    public void setActorRole(Role actorRole) { this.actorRole = actorRole; }

    public Integer getActorUserId() { return actorUserId; }
    public void setActorUserId(Integer actorUserId) { this.actorUserId = actorUserId; }

    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }

    public java.util.Map<String, Object> getMetadata() { return metadata; }
    public void setMetadata(java.util.Map<String, Object> metadata) { this.metadata = metadata; }

    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
}
