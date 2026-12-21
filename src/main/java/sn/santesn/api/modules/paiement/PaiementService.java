package sn.santesn.api.modules.paiement;

import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.util.UriComponentsBuilder;
import sn.santesn.api.common.AppEnv;
import sn.santesn.api.common.AppException;
import sn.santesn.api.common.J;
import sn.santesn.api.common.SimplePdf;
import sn.santesn.api.common.Views;
import sn.santesn.api.domain.entity.Medecin;
import sn.santesn.api.domain.entity.Paiement;
import sn.santesn.api.domain.entity.Patient;
import sn.santesn.api.domain.entity.RendezVous;
import sn.santesn.api.domain.entity.User;
import sn.santesn.api.domain.enums.StatutPaiement;
import sn.santesn.api.domain.enums.StatutRendezVous;
import sn.santesn.api.domain.repository.MedecinRepository;
import sn.santesn.api.domain.repository.PaiementRepository;
import sn.santesn.api.domain.repository.PatientRepository;
import sn.santesn.api.domain.repository.RendezVousRepository;
import sn.santesn.api.domain.repository.SecretaireRepository;
import sn.santesn.api.domain.repository.UserRepository;
import sn.santesn.api.modules.rendezvous.RendezVousService;
import sn.santesn.api.security.AuthUser;

/**
 * Paiements des consultations : flux patient (initiation, confirmation), passerelle PayDunya,
 * mode simulation, gestion par la secrétaire/l'admin et facture PDF.
 */
@Service
public class PaiementService {

    static final List<String> ALLOWED_METHODS = List.of("especes", "carte_bancaire", "mobile_money", "virement", "wave", "orange_money");
    static final List<String> ONLINE_METHODS = List.of("carte_bancaire", "mobile_money", "wave", "orange_money");
    static final double TARIF_PAR_DEFAUT = 15000;

    private final PaiementRepository paiements;
    private final PatientRepository patients;
    private final MedecinRepository medecins;
    private final RendezVousRepository rdvs;
    private final SecretaireRepository secretaires;
    private final UserRepository users;
    private final RendezVousService rdvService;
    private final PaydunyaClient paydunya;
    private final AppEnv env;

    public PaiementService(PaiementRepository paiements, PatientRepository patients, MedecinRepository medecins,
                           RendezVousRepository rdvs, SecretaireRepository secretaires, UserRepository users,
                           RendezVousService rdvService, PaydunyaClient paydunya, AppEnv env) {
        this.paiements = paiements;
        this.patients = patients;
        this.medecins = medecins;
        this.rdvs = rdvs;
        this.secretaires = secretaires;
        this.users = users;
        this.rdvService = rdvService;
        this.paydunya = paydunya;
        this.env = env;
    }

    // ==================== VUES ====================

    private Map<String, Object> withPatientAndRdv(Paiement p) {
        Map<String, Object> m = Views.paiement(p);
        m.put("patient", patients.findById(p.getPatientId()).map(Views::patient).orElse(null));
        m.put("rendezVous", rdvs.findById(p.getRendezVousId()).map(Views::rendezVous).orElse(null));
        return m;
    }

    private Map<String, Object> withPatientAndRdvMedecin(Paiement p) {
        Map<String, Object> m = Views.paiement(p);
        m.put("patient", patients.findById(p.getPatientId()).map(Views::patient).orElse(null));
        m.put("rendezVous", rdvs.findById(p.getRendezVousId()).map(r -> {
            Map<String, Object> rm = Views.rendezVous(r);
            rm.put("medecin", medecins.findById(r.getMedecinId()).map(Views::medecin).orElse(null));
            return rm;
        }).orElse(null));
        return m;
    }

    private Map<String, Object> userIdEmailName(Integer userId) {
        return users.findById(userId).map(u -> J.of("id", u.getId(), "email", u.getEmail(), "name", u.getName())).orElse(null);
    }

    // ==================== CONTRÔLE D'ACCÈS ====================

    /** Médecin dont l'acteur peut voir les paiements (médecin lui-même ou secrétaire assignée). */
    private Integer actorMedecinScope(AuthUser actor, boolean strict) {
        if (actor == null) return null;
        if (actor.isMedecin()) {
            if (actor.medecinId() != null) return actor.medecinId();
            if (strict) throw AppException.forbidden("Profil médecin requis");
            return null;
        }
        if (!actor.isSecretaire()) return null;
        if (actor.secretaireId() == null) {
            if (strict) throw AppException.forbidden("Profil secrétaire requis");
            return null;
        }
        Integer medecinId = secretaires.findByIdAndIsArchivedFalse(actor.secretaireId()).map(s -> s.getMedecinId()).orElse(null);
        if (medecinId == null && strict) throw AppException.forbidden("Aucun médecin assigné à cette secrétaire");
        return medecinId;
    }

    private void assertAccess(Paiement p, AuthUser actor) {
        if (actor == null || actor.isAdmin()) return;
        if (actor.isPatient()) {
            if (actor.patientId() == null || !actor.patientId().equals(p.getPatientId())) throw AppException.forbidden("Accès interdit");
            return;
        }
        if (actor.isMedecin() || actor.isSecretaire()) {
            Integer scope = actorMedecinScope(actor, true);
            RendezVous r = rdvs.findById(p.getRendezVousId()).orElse(null);
            if (r == null || !r.getMedecinId().equals(scope)) throw AppException.forbidden("Accès interdit");
            return;
        }
        throw AppException.forbidden("Accès interdit");
    }

    private void assertValidMethod(String methode) {
        if (methode == null || !ALLOWED_METHODS.contains(methode)) throw AppException.badRequest("Méthode de paiement invalide");
    }

    private Patient patientOfUser(Integer userId) {
        return patients.findFirstByUserIdAndIsArchivedFalse(userId)
                .orElseThrow(() -> AppException.forbidden("Profil patient requis"));
    }

    private Paiement findActive(Integer id) {
        return paiements.findByIdAndIsArchivedFalse(id).orElseThrow(() -> AppException.notFound("Paiement non trouvé"));
    }

    private static double montantOf(Medecin m) {
        return m != null && m.getTarifConsultation() != null && m.getTarifConsultation() > 0 ? m.getTarifConsultation() : TARIF_PAR_DEFAUT;
    }

    private static boolean isConfirmeOuPaye(RendezVous r) {
        return r.getStatut() == StatutRendezVous.confirme || r.getStatut() == StatutRendezVous.paye;
    }

    // ==================== LECTURE ====================

    @Transactional(readOnly = true)
    public List<Map<String, Object>> findAll(AuthUser actor) {
        Integer scope = actorMedecinScope(actor, false);
        if ((actor.isMedecin() || actor.isSecretaire()) && scope == null) return List.of();
        List<Paiement> list = scope != null ? paiements.findActiveByMedecin(scope) : paiements.findByIsArchivedFalseOrderByCreatedAtDesc();
        List<Map<String, Object>> out = new ArrayList<>();
        for (Paiement p : list) {
            Map<String, Object> m = Views.paiement(p);
            m.put("patient", patients.findById(p.getPatientId()).filter(pt -> !Boolean.TRUE.equals(pt.getIsArchived()))
                    .map(pt -> J.of("id", pt.getId(), "prenom", pt.getPrenom(), "nom", pt.getNom(), "user", userIdEmailName(pt.getUserId())))
                    .orElse(null));
            m.put("rendezVous", rdvs.findById(p.getRendezVousId()).map(r -> {
                Medecin md = medecins.findById(r.getMedecinId()).orElse(null);
                Map<String, Object> medecin = md == null ? null : J.of("id", md.getId(), "prenom", md.getPrenom(), "nom", md.getNom(),
                        "specialite", md.getSpecialite(), "user", J.of("name", users.findById(md.getUserId()).map(User::getName).orElse(null)));
                return J.of("id", r.getId(), "numero", r.getNumero(), "date", r.getDate(), "heure", r.getHeure(),
                        "statut", r.getStatut(), "medecinId", r.getMedecinId(), "medecin", medecin);
            }).orElse(null));
            out.add(m);
        }
        return out;
    }

    @Transactional(readOnly = true)
    public Map<String, Object> findById(Integer id, AuthUser actor) {
        Paiement p = findActive(id);
        assertAccess(p, actor);
        Map<String, Object> m = Views.paiement(p);
        m.put("patient", patients.findById(p.getPatientId()).map(pt -> {
            Map<String, Object> pm = Views.patient(pt);
            pm.put("user", userIdEmailName(pt.getUserId()));
            return pm;
        }).orElse(null));
        m.put("rendezVous", rdvs.findById(p.getRendezVousId()).map(r -> {
            Map<String, Object> rm = Views.rendezVous(r);
            rm.put("medecin", medecins.findById(r.getMedecinId()).map(Views::medecin).orElse(null));
            return rm;
        }).orElse(null));
        return m;
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> findByPatientId(Integer patientId, AuthUser actor) {
        if (actor.isPatient() && (actor.patientId() == null || !actor.patientId().equals(patientId))) {
            throw AppException.forbidden("Accès interdit");
        }
        Integer scope = actorMedecinScope(actor, false);
        if ((actor.isMedecin() || actor.isSecretaire()) && scope == null) return List.of();
        List<Paiement> list = scope != null ? paiements.findActiveByPatientAndMedecin(patientId, scope)
                : paiements.findByPatientIdAndIsArchivedFalseOrderByCreatedAtDesc(patientId);
        return list.stream().map(this::withPatientAndRdvMedecin).toList();
    }

    @Transactional(readOnly = true)
    public Map<String, Object> findByRendezVousId(Integer rendezVousId, AuthUser actor) {
        var p = paiements.findFirstByRendezVousIdAndIsArchivedFalse(rendezVousId);
        if (p.isEmpty()) {
            if (rdvs.findById(rendezVousId).isEmpty()) throw AppException.notFound("Rendez-vous non trouvé");
            throw AppException.notFound("Paiement non trouvé");
        }
        assertAccess(p.get(), actor);
        return withPatientAndRdvMedecin(p.get());
    }

    // ==================== FLUX PATIENT ====================

    private RendezVous rdvForPatient(Integer rendezVousId, Integer patientId) {
        RendezVous r = rdvs.findById(rendezVousId).orElseThrow(() -> AppException.notFound("Rendez-vous non trouvé"));
        if (!r.getPatientId().equals(patientId)) throw AppException.forbidden("Accès interdit pour ce rendez-vous");
        if (!isConfirmeOuPaye(r)) throw AppException.badRequest("Le paiement est autorisé uniquement pour un rendez-vous confirmé");
        return r;
    }

    private String publicApiBaseUrl() {
        String explicit = env.get("API_BASE_URL");
        if (explicit != null && !explicit.isEmpty()) return explicit.replaceAll("/+$", "");
        String frontend = env.get("FRONTEND_URL");
        if (frontend != null && frontend.startsWith("http")) return frontend.replaceAll("/+$", "").replaceAll(":\\d+$", ":5000");
        return null;
    }

    private Map<String, String> paydunyaUrls(Integer paiementId, Integer rdvId) {
        String api = publicApiBaseUrl();
        String front = env.get("FRONTEND_URL");
        front = front == null || front.isEmpty() ? null : front.replaceAll("/+$", "");
        Map<String, String> urls = new LinkedHashMap<>();
        urls.put("callbackUrl", env.get("PAYDUNYA_CALLBACK_URL", api != null ? api + "/api/v1/paiements/webhooks/paydunya" : null));
        urls.put("returnUrl", env.get("PAYDUNYA_RETURN_URL", front != null
                ? front + "/patient/paiements/rendez-vous/" + rdvId + "?payment=success&paiementId=" + paiementId : null));
        urls.put("cancelUrl", env.get("PAYDUNYA_CANCEL_URL", front != null
                ? front + "/patient/paiements/rendez-vous/" + rdvId + "?payment=cancelled&paiementId=" + paiementId : null));
        return urls;
    }

    private static List<String> channels(String methode) {
        return switch (methode) {
            case "wave" -> List.of("wave-senegal");
            case "orange_money" -> List.of("orange-money-senegal");
            case "carte_bancaire" -> List.of("card");
            default -> null;
        };
    }

    private static String simulationCheckoutUrl(String url) {
        if (url == null || url.isBlank()) return null;
        try {
            return UriComponentsBuilder.fromUriString(url.trim()).replaceQueryParam("simulated", "1").build().toUriString();
        } catch (Exception e) {
            return url + (url.contains("?") ? "&" : "?") + "simulated=1";
        }
    }

    @Transactional
    public Map<String, Object> initiateForPatient(Integer userId, Integer rendezVousId, String methode) {
        Patient patient = patientOfUser(userId);
        assertValidMethod(methode);
        RendezVous rdv = rdvForPatient(rendezVousId, patient.getId());
        double montant = montantOf(medecins.findById(rdv.getMedecinId()).orElse(null));

        var existing = paiements.findFirstByRendezVousIdAndIsArchivedFalse(rdv.getId());
        if (existing.isPresent() && existing.get().getStatut() == StatutPaiement.paye) {
            throw AppException.badRequest("Ce rendez-vous est déjà payé");
        }
        Paiement p;
        if (existing.isPresent()) {
            p = existing.get();
            p.setMethode(methode);
            p.setMontant(montant);
            if (p.getStatut() == StatutPaiement.echoue) p.setStatut(StatutPaiement.en_attente);
            if (p.getTransactionId() == null) p.setTransactionId("INIT-" + UUID.randomUUID());
        } else {
            p = new Paiement();
            p.setPatientId(patient.getId());
            p.setRendezVousId(rdv.getId());
            p.setMontant(montant);
            p.setMethode(methode);
            p.setStatut(StatutPaiement.en_attente);
            p.setTransactionId("INIT-" + UUID.randomUUID());
        }
        p = paiements.save(p);

        if (ONLINE_METHODS.contains(methode)) {
            Map<String, String> urls = paydunyaUrls(p.getId(), rdv.getId());
            if (env.isTrue("PAYMENT_SIMULATION_ONLINE")) {
                String simToken = "SIM-" + UUID.randomUUID();
                p.setTransactionId(simToken);
                p.setStatut(StatutPaiement.en_attente);
                p = paiements.save(p);
                Map<String, Object> m = Views.paiement(p);
                m.put("paymentSession", J.of("provider", "online-simulator", "token", simToken,
                        "checkoutUrl", simulationCheckoutUrl(urls.get("returnUrl")), "status", "ready", "expiresInSeconds", 900));
                return m;
            }
            if (!paydunya.isConfigured()) {
                throw new AppException("Paiement en ligne indisponible. Configuration PayDunya manquante sur le serveur.", HttpStatus.SERVICE_UNAVAILABLE);
            }
            Map<String, Object> res = paydunya.createCheckoutInvoice(new PaydunyaClient.InvoiceInput(
                    montant, "Consultation médicale #" + rdv.getNumero(), "PAIEMENT-" + p.getId(),
                    J.of("paiement_id", p.getId(), "rendez_vous_id", rdv.getId(), "patient_id", patient.getId(), "methode", methode),
                    channels(methode), urls.get("callbackUrl"), urls.get("returnUrl"), urls.get("cancelUrl")));
            String token = res.get("token") instanceof String s ? s : null;
            String checkoutUrl = res.get("response_text") instanceof String s ? s : null;
            if (!"00".equals(String.valueOf(res.get("response_code"))) || token == null || checkoutUrl == null) {
                String msg = paydunya.normalizeProviderMessage(PaydunyaClient.firstString(res, "description", "response_text"));
                throw AppException.badRequest(msg != null ? msg : "Impossible d’initier la transaction PayDunya");
            }
            p.setTransactionId("PDY-" + token);
            p.setStatut(StatutPaiement.en_attente);
            p = paiements.save(p);
            Map<String, Object> m = Views.paiement(p);
            m.put("paymentSession", J.of("provider", "paydunya", "token", token, "checkoutUrl", checkoutUrl, "expiresInSeconds", 900));
            return m;
        }
        Map<String, Object> m = Views.paiement(p);
        m.put("paymentSession", J.of("provider", "internal-gateway", "token", "PAY-" + UUID.randomUUID(), "expiresInSeconds", 900));
        return m;
    }

    /** Marque le paiement comme payé et passe le rendez-vous au statut "paye" (même transaction). */
    private Map<String, Object> markPaid(Paiement p, String transactionId, AuthUser actor) {
        RendezVous r = rdvs.findById(p.getRendezVousId()).orElseThrow(() -> AppException.notFound("Rendez-vous non trouvé"));
        rdvService.appliquerStatut(r, StatutRendezVous.paye, actor, "Paiement " + p.getId());
        p.setStatut(StatutPaiement.paye);
        p.setTransactionId(transactionId);
        p.setDatePaiement(Instant.now());
        return withPatientAndRdv(paiements.save(p));
    }

    private Map<String, Object> markPaidFromProviderOrSimulation(Integer paiementId, String providerToken, boolean simulation, AuthUser actor) {
        Paiement p = findActive(paiementId);
        if (p.getStatut() == StatutPaiement.paye) return findById(p.getId(), null);
        RendezVous r = rdvs.findById(p.getRendezVousId()).orElseThrow(() -> AppException.notFound("Rendez-vous non trouvé"));
        if (r.getStatut() == StatutRendezVous.annule) throw AppException.badRequest("Impossible de confirmer le paiement d'un rendez-vous annulé");
        if (!isConfirmeOuPaye(r)) throw AppException.badRequest("Le rendez-vous doit être confirmé avant validation du paiement");
        String tx;
        if (simulation) {
            tx = p.getTransactionId() != null ? p.getTransactionId() : "SIM-" + UUID.randomUUID();
        } else {
            tx = providerToken != null ? "PDY-" + providerToken : p.getTransactionId() != null ? p.getTransactionId() : "TXN-" + UUID.randomUUID();
        }
        return markPaid(p, tx, actor);
    }

    private Map<String, Object> markFailedFromProvider(Integer paiementId) {
        Paiement p = findActive(paiementId);
        if (p.getStatut() == StatutPaiement.paye || p.getStatut() == StatutPaiement.echoue) return withPatientAndRdv(p);
        p.setStatut(StatutPaiement.echoue);
        return withPatientAndRdv(paiements.save(p));
    }

    @Transactional
    public Map<String, Object> payForPatient(AuthUser actor, Integer paiementId, String confirmationCode) {
        Patient patient = patientOfUser(actor.id());
        Paiement p = findActive(paiementId);
        if (!p.getPatientId().equals(patient.getId())) throw AppException.forbidden("Accès interdit à ce paiement");
        if (p.getStatut() == StatutPaiement.paye) return findById(p.getId(), null);
        RendezVous r = rdvs.findById(p.getRendezVousId()).orElseThrow(() -> AppException.notFound("Rendez-vous non trouvé"));
        if (r.getStatut() == StatutRendezVous.annule) throw AppException.badRequest("Impossible de payer un rendez-vous annulé");
        if (r.getStatut() != StatutRendezVous.confirme) throw AppException.badRequest("Le rendez-vous doit être confirmé avant le paiement");

        if (ONLINE_METHODS.contains(p.getMethode())) {
            String tx = p.getTransactionId();
            if (tx != null && tx.startsWith("SIM-")) return markPaidFromProviderOrSimulation(p.getId(), null, true, actor);
            String token = tx == null || tx.isBlank() ? null : tx.trim().startsWith("PDY-") ? tx.trim().substring(4) : tx.trim();
            if (token == null) throw AppException.badRequest("Token de transaction en ligne introuvable. Réinitiez le paiement.");
            Map<String, Object> status = paydunya.confirmCheckoutInvoice(token);
            if (!"00".equals(String.valueOf(status.get("response_code")))) {
                String msg = paydunya.normalizeProviderMessage(PaydunyaClient.firstString(status, "response_text"));
                throw AppException.badRequest(msg != null ? msg : "Impossible de vérifier le statut PayDunya");
            }
            String providerStatus = String.valueOf(firstNonNull(status.get("response_message"), status.get("status"), "")).toLowerCase(Locale.ROOT);
            if ("completed".equals(providerStatus)) return markPaidFromProviderOrSimulation(p.getId(), token, false, actor);
            if ("cancelled".equals(providerStatus) || "failed".equals(providerStatus)) return markFailedFromProvider(p.getId());
            Map<String, Object> m = Views.paiement(p);
            m.put("rendezVous", Views.rendezVous(r));
            m.put("paymentSession", J.of("provider", "paydunya", "token", token, "status", providerStatus.isEmpty() ? "pending" : providerStatus));
            return m;
        }
        if (confirmationCode == null || !confirmationCode.matches("^\\d{6}$")) {
            throw AppException.badRequest("Code de confirmation invalide (6 chiffres requis)");
        }
        return markPaid(p, p.getTransactionId() != null ? p.getTransactionId() : "TXN-" + UUID.randomUUID(), actor);
    }

    /** Callback serveur à serveur de PayDunya (signature vérifiée). */
    @Transactional
    @SuppressWarnings("unchecked")
    public Map<String, Object> handlePaydunyaWebhook(Map<String, Object> payload) {
        Map<String, Object> data = payload == null ? Map.of() : payload;
        Object inner = data.get("data");
        if (inner instanceof Map<?, ?> mm) {
            data = (Map<String, Object>) mm;
        } else if (inner instanceof String s) {
            try {
                data = new com.fasterxml.jackson.databind.ObjectMapper().readValue(s, Map.class);
            } catch (Exception ignored) {
                // garde la charge utile d'origine
            }
        }
        String token = data.get("token") instanceof String s ? s.trim() : "";
        String status = data.get("status") instanceof String s ? s.trim().toLowerCase(Locale.ROOT) : "";
        String hash = data.get("hash") instanceof String s ? s.trim()
                : payload != null && payload.get("hash") instanceof String s2 ? s2.trim() : "";
        paydunya.assertWebhookSignature(hash);
        if (token.isEmpty()) throw AppException.badRequest("Webhook PayDunya invalide: token absent");

        List<Paiement> found = paiements.findActiveByTransaction("PDY-" + token, token);
        if (found.isEmpty()) {
            return J.of("processed", false, "reason", "paiement_not_found", "token", token, "status", status.isEmpty() ? "pending" : status);
        }
        Paiement p = found.get(0);
        if ("completed".equals(status)) {
            Map<String, Object> updated = markPaidFromProviderOrSimulation(p.getId(), token, false, RendezVousService.SYSTEM_ACTOR);
            return J.of("processed", true, "status", "paye", "paiementId", updated.get("id"));
        }
        if ("cancelled".equals(status) || "failed".equals(status)) {
            Map<String, Object> updated = markFailedFromProvider(p.getId());
            return J.of("processed", true, "status", updated.get("statut"), "paiementId", updated.get("id"));
        }
        return J.of("processed", true, "status", status.isEmpty() ? "pending" : status, "paiementId", p.getId());
    }

    @Transactional
    public Map<String, Object> simulate(AuthUser actor, Integer rendezVousId) {
        if (rendezVousId == null) throw AppException.badRequest("rendezVousId requis");
        Patient patient = patientOfUser(actor.id());
        RendezVous r = rdvs.findById(rendezVousId).orElseThrow(() -> AppException.notFound("Rendez-vous non trouvé"));
        if (!r.getPatientId().equals(patient.getId())) throw AppException.forbidden("Accès interdit pour ce rendez-vous");
        if (!isConfirmeOuPaye(r)) throw AppException.badRequest("Le rendez-vous doit être confirmé avant le paiement");
        var existing = paiements.findFirstByRendezVousIdAndIsArchivedFalse(rendezVousId);
        if (existing.isPresent() && existing.get().getStatut() == StatutPaiement.paye) return findById(existing.get().getId(), null);

        Paiement p = existing.orElseGet(Paiement::new);
        p.setPatientId(patient.getId());
        p.setRendezVousId(rendezVousId);
        p.setMontant(montantOf(medecins.findById(r.getMedecinId()).orElse(null)));
        p.setMethode("especes");
        return markPaid(p, "SIM-" + UUID.randomUUID(), actor);
    }

    // ==================== GESTION (ADMIN / SECRÉTAIRE) ====================

    @Transactional
    public Map<String, Object> create(Integer patientId, Integer rendezVousId, Double montant, String methode, AuthUser actor) {
        assertValidMethod(methode);
        if (actor.isPatient()) throw AppException.forbidden("Utilisez le flux sécurisé /paiements/initier");
        patients.findByIdAndIsArchivedFalse(patientId).orElseThrow(() -> AppException.notFound("Patient non trouvé"));
        RendezVous r = rdvs.findById(rendezVousId).orElseThrow(() -> AppException.notFound("Rendez-vous non trouvé"));
        if (r.getStatut() != StatutRendezVous.confirme) throw AppException.badRequest("Un paiement ne peut être créé que pour un rendez-vous confirmé");
        if (paiements.findFirstByRendezVousIdAndIsArchivedFalse(rendezVousId).isPresent()) {
            throw AppException.badRequest("Un paiement existe déjà pour ce rendez-vous");
        }
        Paiement p = new Paiement();
        p.setPatientId(patientId);
        p.setRendezVousId(rendezVousId);
        p.setMontant(montant);
        p.setMethode(methode);
        p.setStatut(StatutPaiement.en_attente);
        return withPatientAndRdv(paiements.save(p));
    }

    @Transactional
    public Map<String, Object> update(Integer id, Double montant, String methode, String transactionId, AuthUser actor) {
        Paiement p = findActive(id);
        assertAccess(p, actor);
        if (montant != null) p.setMontant(montant);
        if (methode != null) {
            assertValidMethod(methode);
            p.setMethode(methode);
        }
        if (transactionId != null) p.setTransactionId(transactionId);
        return withPatientAndRdv(paiements.save(p));
    }

    @Transactional
    public Map<String, Object> confirm(Integer id, AuthUser actor) {
        Paiement p = findActive(id);
        assertAccess(p, actor);
        if (p.getStatut() == StatutPaiement.paye) throw AppException.badRequest("Ce paiement est déjà confirmé");
        if (p.getStatut() != StatutPaiement.en_attente && p.getStatut() != StatutPaiement.echoue) {
            throw AppException.badRequest("Seuls les paiements en attente/échoués peuvent être confirmés");
        }
        RendezVous r = rdvs.findById(p.getRendezVousId()).orElseThrow(() -> AppException.notFound("Rendez-vous non trouvé"));
        if (r.getStatut() == StatutRendezVous.annule) throw AppException.badRequest("Impossible de confirmer le paiement d'un rendez-vous annulé");
        if (!isConfirmeOuPaye(r)) throw AppException.badRequest("Le rendez-vous doit être confirmé avant validation du paiement");
        return markPaid(p, p.getTransactionId() != null ? p.getTransactionId() : "TXN-" + UUID.randomUUID(), actor);
    }

    @Transactional
    public Map<String, Object> fail(Integer id, AuthUser actor) {
        Paiement p = findActive(id);
        assertAccess(p, actor);
        if (p.getStatut() == StatutPaiement.paye) throw AppException.badRequest("Un paiement confirmé ne peut pas être marqué échoué");
        p.setStatut(StatutPaiement.echoue);
        return withPatientAndRdv(paiements.save(p));
    }

    /** Archivage (suppression logique). */
    @Transactional
    public void delete(Integer id) {
        Paiement p = findActive(id);
        p.setIsArchived(true);
        p.setArchivedAt(Instant.now());
        paiements.save(p);
    }

    // ==================== FACTURE PDF ====================

    public record Facture(byte[] buffer, String filename) {}

    private static final DateTimeFormatter FR_DATE = DateTimeFormatter.ofPattern("d MMMM yyyy", Locale.FRENCH).withZone(ZoneOffset.UTC);

    private static String formatDate(Instant i) {
        return i == null ? "N/A" : FR_DATE.format(i);
    }

    @Transactional(readOnly = true)
    public Facture generateFacturePdf(Integer id, AuthUser actor) {
        Paiement p = findActive(id);
        assertAccess(p, actor);
        if (p.getStatut() != StatutPaiement.paye) throw AppException.badRequest("La facture est disponible uniquement pour un paiement confirmé");
        Patient patient = patients.findById(p.getPatientId()).orElseThrow(() -> AppException.notFound("Patient non trouvé"));
        User patientUser = users.findById(patient.getUserId()).orElse(null);
        RendezVous r = rdvs.findById(p.getRendezVousId()).orElseThrow(() -> AppException.notFound("Rendez-vous non trouvé"));
        Medecin md = medecins.findById(r.getMedecinId()).orElse(null);
        User medecinUser = md == null ? null : users.findById(md.getUserId()).orElse(null);

        String numero = "FAC-" + String.format("%05d", p.getId());
        String medecinName = md != null && md.getPrenom() != null && md.getNom() != null ? "Dr. " + md.getPrenom() + " " + md.getNom()
                : medecinUser != null ? medecinUser.getName() : "Medecin";
        String patientName = patientUser != null && patientUser.getName() != null ? patientUser.getName()
                : ((patient.getPrenom() == null ? "" : patient.getPrenom()) + " " + (patient.getNom() == null ? "" : patient.getNom())).trim();
        if (patientName.isEmpty()) patientName = "Patient";
        Map<String, String> methodes = Map.of("especes", "Especes", "carte_bancaire", "Carte bancaire", "carte", "Carte bancaire",
                "mobile_money", "Mobile Money", "wave", "Wave", "orange_money", "Orange Money", "virement", "Virement bancaire");
        Map<String, String> statuts = Map.of("paye", "Paye", "en_attente", "En attente", "echoue", "Echec", "rembourse", "Rembourse");

        List<String> lines = List.of(
                "Numero facture: " + numero,
                "Date emission: " + formatDate(p.getDatePaiement() != null ? p.getDatePaiement() : p.getCreatedAt()),
                "Statut: " + statuts.getOrDefault(p.getStatut().name(), p.getStatut().name()),
                "",
                "Informations patient",
                "Nom complet: " + patientName,
                "Telephone: " + (patient.getTelephone() != null ? patient.getTelephone() : "N/A"),
                "Email: " + (patientUser != null ? patientUser.getEmail() : "N/A"),
                "Date de naissance: " + formatDate(patient.getDateNaissance()),
                "",
                "Details de la consultation",
                "Medecin: " + medecinName,
                "Specialite: " + (md != null && md.getSpecialite() != null ? md.getSpecialite() : "Consultation medicale"),
                "Rendez-vous: " + formatDate(r.getDate()) + " a " + r.getHeure(),
                "Motif: " + (r.getMotif() != null ? r.getMotif() : "Consultation"),
                "",
                "Paiement",
                "Montant: " + String.format(Locale.ROOT, "%.0f", p.getMontant()) + " FCFA",
                "Methode: " + methodes.getOrDefault(p.getMethode(), p.getMethode()),
                "Reference transaction: " + (p.getTransactionId() != null ? p.getTransactionId() : numero),
                "",
                "Document genere automatiquement par Sante SN.");
        return new Facture(SimplePdf.build("Facture de consultation - Sante SN", lines), numero + ".pdf");
    }

    private static Object firstNonNull(Object... values) {
        for (Object v : values) if (v != null) return v;
        return null;
    }
}
