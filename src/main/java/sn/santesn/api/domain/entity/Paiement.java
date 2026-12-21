package sn.santesn.api.domain.entity;

import jakarta.persistence.*;
import java.time.Instant;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;
import sn.santesn.api.domain.enums.StatutPaiement;

/** Table "Paiement" (reprise du schéma Prisma). */
@Entity
@Table(name = "Paiement")
public class Paiement {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Integer id;

    @Column(name = "patientId")
    private Integer patientId;

    @Column(name = "rendezVousId")
    private Integer rendezVousId;

    @Column(name = "montant")
    private Double montant;

    @Column(name = "methode")
    private String methode;

    @Enumerated(EnumType.STRING)
    @Column(name = "statut")
    private StatutPaiement statut = StatutPaiement.en_attente;

    @Column(name = "transactionId")
    private String transactionId;

    @Column(name = "date_paiement")
    private Instant datePaiement;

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

    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "rendezVousId", insertable = false, updatable = false)
    private RendezVous rendezVous;

    public Integer getId() { return id; }
    public void setId(Integer id) { this.id = id; }

    public Integer getPatientId() { return patientId; }
    public void setPatientId(Integer patientId) { this.patientId = patientId; }

    public Integer getRendezVousId() { return rendezVousId; }
    public void setRendezVousId(Integer rendezVousId) { this.rendezVousId = rendezVousId; }

    public Double getMontant() { return montant; }
    public void setMontant(Double montant) { this.montant = montant; }

    public String getMethode() { return methode; }
    public void setMethode(String methode) { this.methode = methode; }

    public StatutPaiement getStatut() { return statut; }
    public void setStatut(StatutPaiement statut) { this.statut = statut; }

    public String getTransactionId() { return transactionId; }
    public void setTransactionId(String transactionId) { this.transactionId = transactionId; }

    public Instant getDatePaiement() { return datePaiement; }
    public void setDatePaiement(Instant datePaiement) { this.datePaiement = datePaiement; }

    public Boolean getIsArchived() { return isArchived; }
    public void setIsArchived(Boolean isArchived) { this.isArchived = isArchived; }

    public Instant getArchivedAt() { return archivedAt; }
    public void setArchivedAt(Instant archivedAt) { this.archivedAt = archivedAt; }

    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }

    public Instant getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }

    public Patient getPatient() { return patient; }

    public RendezVous getRendezVous() { return rendezVous; }
}
