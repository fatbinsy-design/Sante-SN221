package sn.santesn.api.domain.entity;

import jakarta.persistence.*;
import java.time.Instant;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/** Table "PatientTriageEvaluation" (reprise du schéma Prisma). */
@Entity
@Table(name = "PatientTriageEvaluation")
public class PatientTriageEvaluation {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Integer id;

    @Column(name = "patientId")
    private Integer patientId;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "responses", columnDefinition = "jsonb")
    private java.util.Map<String, Object> responses;

    @Column(name = "niveau")
    private String niveau;

    @Column(name = "urgent")
    private Boolean urgent = false;

    @Column(name = "specialiteConseillee")
    private String specialiteConseillee;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "recommandations", columnDefinition = "jsonb")
    private java.util.List<String> recommandations;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "redFlags", columnDefinition = "jsonb")
    private java.util.List<String> redFlags;

    @Column(name = "needsHumanReview")
    private Boolean needsHumanReview = false;

    @Column(name = "orientation")
    private String orientation;

    @Column(name = "aiModel")
    private String aiModel;

    @CreationTimestamp
    @Column(name = "createdAt", updatable = false)
    private Instant createdAt;

    public Integer getId() { return id; }
    public void setId(Integer id) { this.id = id; }

    public Integer getPatientId() { return patientId; }
    public void setPatientId(Integer patientId) { this.patientId = patientId; }

    public java.util.Map<String, Object> getResponses() { return responses; }
    public void setResponses(java.util.Map<String, Object> responses) { this.responses = responses; }

    public String getNiveau() { return niveau; }
    public void setNiveau(String niveau) { this.niveau = niveau; }

    public Boolean getUrgent() { return urgent; }
    public void setUrgent(Boolean urgent) { this.urgent = urgent; }

    public String getSpecialiteConseillee() { return specialiteConseillee; }
    public void setSpecialiteConseillee(String specialiteConseillee) { this.specialiteConseillee = specialiteConseillee; }

    public java.util.List<String> getRecommandations() { return recommandations; }
    public void setRecommandations(java.util.List<String> recommandations) { this.recommandations = recommandations; }

    public java.util.List<String> getRedFlags() { return redFlags; }
    public void setRedFlags(java.util.List<String> redFlags) { this.redFlags = redFlags; }

    public Boolean getNeedsHumanReview() { return needsHumanReview; }
    public void setNeedsHumanReview(Boolean needsHumanReview) { this.needsHumanReview = needsHumanReview; }

    public String getOrientation() { return orientation; }
    public void setOrientation(String orientation) { this.orientation = orientation; }

    public String getAiModel() { return aiModel; }
    public void setAiModel(String aiModel) { this.aiModel = aiModel; }

    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
}
