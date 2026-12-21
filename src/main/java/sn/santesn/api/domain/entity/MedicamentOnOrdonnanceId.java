package sn.santesn.api.domain.entity;

import java.io.Serializable;
import java.util.Objects;

/** Clé primaire composée (ordonnanceId, medicamentId). */
public class MedicamentOnOrdonnanceId implements Serializable {
    private Integer ordonnanceId;
    private Integer medicamentId;

    public MedicamentOnOrdonnanceId() {}

    public MedicamentOnOrdonnanceId(Integer ordonnanceId, Integer medicamentId) {
        this.ordonnanceId = ordonnanceId;
        this.medicamentId = medicamentId;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof MedicamentOnOrdonnanceId that)) return false;
        return Objects.equals(ordonnanceId, that.ordonnanceId) && Objects.equals(medicamentId, that.medicamentId);
    }

    @Override
    public int hashCode() {
        return Objects.hash(ordonnanceId, medicamentId);
    }
}
