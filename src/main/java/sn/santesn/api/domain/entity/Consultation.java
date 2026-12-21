package sn.santesn.api.domain.entity;

import jakarta.persistence.*;
import java.time.Instant;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.annotations.UpdateTimestamp;
import org.hibernate.type.SqlTypes;
import sn.santesn.api.domain.enums.StatutConsultation;

/** Table "Consultation" (reprise du schéma Prisma). */
@Entity
@Table(name = "Consultation")
public class Consultation {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Integer id;

    @Column(name = "rendezVousId")
    private Integer rendezVousId;

    @Column(name = "patientId")
    private Integer patientId;

    @Column(name = "medecinId")
    private Integer medecinId;

    @Column(name = "date")
    private Instant date;

    @Column(name = "heure")
    private String heure;

    @Column(name = "type")
    private String type;

    @Enumerated(EnumType.STRING)
    @Column(name = "statut")
    private StatutConsultation statut = StatutConsultation.en_attente;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "constantes", columnDefinition = "jsonb")
    private java.util.Map<String, Object> constantes;

    @Column(name = "diagnostic")
    private String diagnostic;

    @Column(name = "observations")
    private String observations;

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
    @JoinColumn(name = "medecinId", insertable = false, updatable = false)
    private Medecin medecin;

    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "rendezVousId", insertable = false, updatable = false)
    private RendezVous rendezVous;

    public Integer getId() { return id; }
    public void setId(Integer id) { this.id = id; }

    public Integer getRendezVousId() { return rendezVousId; }
    public void setRendezVousId(Integer rendezVousId) { this.rendezVousId = rendezVousId; }

    public Integer getPatientId() { return patientId; }
    public void setPatientId(Integer patientId) { this.patientId = patientId; }

    public Integer getMedecinId() { return medecinId; }
    public void setMedecinId(Integer medecinId) { this.medecinId = medecinId; }

    public Instant getDate() { return date; }
    public void setDate(Instant date) { this.date = date; }

    public String getHeure() { return heure; }
    public void setHeure(String heure) { this.heure = heure; }

    public String getType() { return type; }
    public void setType(String type) { this.type = type; }

    public StatutConsultation getStatut() { return statut; }
    public void setStatut(StatutConsultation statut) { this.statut = statut; }

    public java.util.Map<String, Object> getConstantes() { return constantes; }
    public void setConstantes(java.util.Map<String, Object> constantes) { this.constantes = constantes; }

    public String getDiagnostic() { return diagnostic; }
    public void setDiagnostic(String diagnostic) { this.diagnostic = diagnostic; }

    public String getObservations() { return observations; }
    public void setObservations(String observations) { this.observations = observations; }

    public Boolean getIsArchived() { return isArchived; }
    public void setIsArchived(Boolean isArchived) { this.isArchived = isArchived; }

    public Instant getArchivedAt() { return archivedAt; }
    public void setArchivedAt(Instant archivedAt) { this.archivedAt = archivedAt; }

    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }

    public Instant getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }

    public Patient getPatient() { return patient; }

    public Medecin getMedecin() { return medecin; }

    public RendezVous getRendezVous() { return rendezVous; }
}
