package sn.santesn.api.domain.entity;

import jakarta.persistence.*;
import java.time.Instant;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;
import sn.santesn.api.domain.enums.StatutRendezVous;
import sn.santesn.api.domain.enums.TypeRendezVous;

/** Table "RendezVous" (reprise du schéma Prisma). */
@Entity
@Table(name = "RendezVous")
public class RendezVous {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Integer id;

    @Column(name = "numero")
    private String numero;

    @Column(name = "date")
    private Instant date;

    @Column(name = "heure")
    private String heure;

    @Column(name = "patientId")
    private Integer patientId;

    @Column(name = "medecinId")
    private Integer medecinId;

    @Enumerated(EnumType.STRING)
    @Column(name = "type")
    private TypeRendezVous type;

    @Enumerated(EnumType.STRING)
    @Column(name = "statut")
    private StatutRendezVous statut = StatutRendezVous.en_attente;

    @Column(name = "urgent_ia")
    private Boolean urgentIa = false;

    @Column(name = "motif")
    private String motif;

    @Column(name = "raison_refus")
    private String raisonRefus;

    @Column(name = "prestation_type")
    private String prestationType;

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

    public Integer getId() { return id; }
    public void setId(Integer id) { this.id = id; }

    public String getNumero() { return numero; }
    public void setNumero(String numero) { this.numero = numero; }

    public Instant getDate() { return date; }
    public void setDate(Instant date) { this.date = date; }

    public String getHeure() { return heure; }
    public void setHeure(String heure) { this.heure = heure; }

    public Integer getPatientId() { return patientId; }
    public void setPatientId(Integer patientId) { this.patientId = patientId; }

    public Integer getMedecinId() { return medecinId; }
    public void setMedecinId(Integer medecinId) { this.medecinId = medecinId; }

    public TypeRendezVous getType() { return type; }
    public void setType(TypeRendezVous type) { this.type = type; }

    public StatutRendezVous getStatut() { return statut; }
    public void setStatut(StatutRendezVous statut) { this.statut = statut; }

    public Boolean getUrgentIa() { return urgentIa; }
    public void setUrgentIa(Boolean urgentIa) { this.urgentIa = urgentIa; }

    public String getMotif() { return motif; }
    public void setMotif(String motif) { this.motif = motif; }

    public String getRaisonRefus() { return raisonRefus; }
    public void setRaisonRefus(String raisonRefus) { this.raisonRefus = raisonRefus; }

    public String getPrestationType() { return prestationType; }
    public void setPrestationType(String prestationType) { this.prestationType = prestationType; }

    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }

    public Instant getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }

    public Patient getPatient() { return patient; }

    public Medecin getMedecin() { return medecin; }
}
