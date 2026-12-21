package sn.santesn.api.modules.rendezvous;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import sn.santesn.api.domain.enums.StatutRendezVous;

/**
 * Machine d'état du rendez-vous : transitions autorisées entre statuts.
 * en_attente → confirme | annule ; confirme → paye | annule | termine ; paye → termine.
 */
public final class RendezVousTransitions {

    private RendezVousTransitions() {}

    public static final Map<StatutRendezVous, List<StatutRendezVous>> ALLOWED = new EnumMap<>(StatutRendezVous.class);

    static {
        ALLOWED.put(StatutRendezVous.en_attente, List.of(StatutRendezVous.confirme, StatutRendezVous.annule));
        ALLOWED.put(StatutRendezVous.confirme, List.of(StatutRendezVous.paye, StatutRendezVous.annule, StatutRendezVous.termine));
        ALLOWED.put(StatutRendezVous.paye, List.of(StatutRendezVous.termine));
        ALLOWED.put(StatutRendezVous.annule, List.of());
        ALLOWED.put(StatutRendezVous.termine, List.of());
    }

    public static boolean canTransition(StatutRendezVous current, StatutRendezVous next) {
        if (current == null || next == null || current == next) return false;
        return ALLOWED.getOrDefault(current, List.of()).contains(next);
    }
}
