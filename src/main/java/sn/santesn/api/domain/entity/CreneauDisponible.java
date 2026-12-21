package sn.santesn.api.domain.entity;

import jakarta.persistence.*;

/** Table "CreneauDisponible" (reprise du schéma Prisma). */
@Entity
@Table(name = "CreneauDisponible")
public class CreneauDisponible {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Integer id;

    @Column(name = "medecinId")
    private Integer medecinId;

    @Column(name = "jour")
    private Integer jour;

    @Column(name = "heure")
    private String heure;

    @Column(name = "actif")
    private Boolean actif = true;

    public Integer getId() { return id; }
    public void setId(Integer id) { this.id = id; }

    public Integer getMedecinId() { return medecinId; }
    public void setMedecinId(Integer medecinId) { this.medecinId = medecinId; }

    public Integer getJour() { return jour; }
    public void setJour(Integer jour) { this.jour = jour; }

    public String getHeure() { return heure; }
    public void setHeure(String heure) { this.heure = heure; }

    public Boolean getActif() { return actif; }
    public void setActif(Boolean actif) { this.actif = actif; }
}
