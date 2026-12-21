package sn.santesn.api.domain.entity;

import jakarta.persistence.*;

/** Table "MedicamentOnOrdonnance" (reprise du schéma Prisma). */
@Entity
@Table(name = "MedicamentOnOrdonnance")
@IdClass(MedicamentOnOrdonnanceId.class)
public class MedicamentOnOrdonnance {

    @Id
    @Column(name = "ordonnanceId")
    private Integer ordonnanceId;

    @Id
    @Column(name = "medicamentId")
    private Integer medicamentId;

    @Column(name = "posologie")
    private String posologie;

    @Column(name = "duree")
    private String duree;

    @Column(name = "quantite")
    private Integer quantite = 1;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "medicamentId", insertable = false, updatable = false)
    private Medicament medicament;

    public Integer getOrdonnanceId() { return ordonnanceId; }
    public void setOrdonnanceId(Integer ordonnanceId) { this.ordonnanceId = ordonnanceId; }

    public Integer getMedicamentId() { return medicamentId; }
    public void setMedicamentId(Integer medicamentId) { this.medicamentId = medicamentId; }

    public String getPosologie() { return posologie; }
    public void setPosologie(String posologie) { this.posologie = posologie; }

    public String getDuree() { return duree; }
    public void setDuree(String duree) { this.duree = duree; }

    public Integer getQuantite() { return quantite; }
    public void setQuantite(Integer quantite) { this.quantite = quantite; }

    public Medicament getMedicament() { return medicament; }
}
