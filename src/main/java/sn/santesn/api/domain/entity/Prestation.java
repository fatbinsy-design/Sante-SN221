package sn.santesn.api.domain.entity;

import jakarta.persistence.*;
import java.time.Instant;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;
import sn.santesn.api.domain.enums.StatutPrestation;

/** Table "Prestation" (reprise du schéma Prisma). */
@Entity
@Table(name = "Prestation")
public class Prestation {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Integer id;

    @Column(name = "consultationId")
    private Integer consultationId;

    @Column(name = "patientId")
    private Integer patientId;

    @Column(name = "type")
    private String type;

    @Enumerated(EnumType.STRING)
    @Column(name = "statut")
    private StatutPrestation statut = StatutPrestation.en_attente;

    @Column(name = "resultat")
    private String resultat;

    @Column(name = "date_realisation")
    private Instant dateRealisation;

    @Column(name = "isArchived")
    private Boolean isArchived = false;

    @Column(name = "archivedAt")
    private Instant archivedAt;

    @CreationTimestamp
    @Column(name = "createdAt", updatable = false)
    private Instant createdAt;

    @UpdateTimestamp
    @Column(name = "updatedAt")
    private Instant updatedAt;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "patientId", insertable = false, updatable = false)
    private Patient patient;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "consultationId", insertable = false, updatable = false)
    private Consultation consultation;

    public Integer getId() { return id; }
    public void setId(Integer id) { this.id = id; }

    public Integer getConsultationId() { return consultationId; }
    public void setConsultationId(Integer consultationId) { this.consultationId = consultationId; }

    public Integer getPatientId() { return patientId; }
    public void setPatientId(Integer patientId) { this.patientId = patientId; }

    public String getType() { return type; }
    public void setType(String type) { this.type = type; }

    public StatutPrestation getStatut() { return statut; }
    public void setStatut(StatutPrestation statut) { this.statut = statut; }

    public String getResultat() { return resultat; }
    public void setResultat(String resultat) { this.resultat = resultat; }

    public Instant getDateRealisation() { return dateRealisation; }
    public void setDateRealisation(Instant dateRealisation) { this.dateRealisation = dateRealisation; }

    public Boolean getIsArchived() { return isArchived; }
    public void setIsArchived(Boolean isArchived) { this.isArchived = isArchived; }

    public Instant getArchivedAt() { return archivedAt; }
    public void setArchivedAt(Instant archivedAt) { this.archivedAt = archivedAt; }

    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }

    public Instant getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }

    public Patient getPatient() { return patient; }

    public Consultation getConsultation() { return consultation; }
}
