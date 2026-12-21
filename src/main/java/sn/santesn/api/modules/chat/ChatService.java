package sn.santesn.api.modules.chat;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import sn.santesn.api.common.AppException;
import sn.santesn.api.common.J;
import sn.santesn.api.domain.entity.ChatMessage;
import sn.santesn.api.domain.entity.ChatThread;
import sn.santesn.api.domain.entity.User;
import sn.santesn.api.domain.repository.*;

/** Messagerie entre utilisateurs (fils de discussion à deux participants). */
@Service
public class ChatService {

    private final ChatThreadRepository threads;
    private final ChatMessageRepository messages;
    private final UserRepository users;
    private final PatientRepository patients;
    private final MedecinRepository medecins;
    private final SecretaireRepository secretaires;

    public ChatService(ChatThreadRepository threads, ChatMessageRepository messages, UserRepository users,
                       PatientRepository patients, MedecinRepository medecins, SecretaireRepository secretaires) {
        this.threads = threads;
        this.messages = messages;
        this.users = users;
        this.patients = patients;
        this.medecins = medecins;
        this.secretaires = secretaires;
    }

    /** Nom affiché : prénom + nom du profil (Dr. pour un médecin), sinon nom du compte, sinon email. */
    String displayName(User u) {
        String role = u.getRole() == null ? "" : u.getRole().name();
        String name = switch (role) {
            case "patient" -> patients.findByUserId(u.getId()).map(p -> join(p.getPrenom(), p.getNom())).orElse("");
            case "medecin" -> medecins.findByUserId(u.getId()).map(m -> join(m.getPrenom(), m.getNom())).map(n -> n.isEmpty() ? "" : "Dr. " + n).orElse("");
            case "secretaire" -> secretaires.findByUserId(u.getId()).map(s -> join(s.getPrenom(), s.getNom())).orElse("");
            default -> "";
        };
        if (!name.isEmpty()) return name;
        return u.getName() != null && !u.getName().trim().isEmpty() ? u.getName().trim() : u.getEmail();
    }

    private static String join(String a, String b) {
        return ((a == null ? "" : a) + " " + (b == null ? "" : b)).trim();
    }

    private Map<String, Object> mapThread(ChatThread t, Integer currentUserId, long unread) {
        Integer otherId = t.getParticipantAUserId().equals(currentUserId) ? t.getParticipantBUserId() : t.getParticipantAUserId();
        User other = users.findById(otherId).orElseThrow();
        Map<String, Object> last = messages.findFirstByThreadIdOrderByCreatedAtDesc(t.getId())
                .map(m -> J.of("id", m.getId(), "content", m.getContent(), "createdAt", m.getCreatedAt(), "senderUserId", m.getSenderUserId()))
                .orElse(null);
        return J.of("threadId", t.getId(),
                "otherUser", J.of("id", other.getId(), "name", displayName(other), "email", other.getEmail(), "role", other.getRole()),
                "unreadCount", unread, "lastMessage", last, "updatedAt", t.getLastMessageAt());
    }

    private Map<String, Object> mapMessage(ChatMessage m) {
        User sender = users.findById(m.getSenderUserId()).orElse(null);
        return J.of("id", m.getId(), "threadId", m.getThreadId(), "senderUserId", m.getSenderUserId(),
                "content", m.getContent(), "readAt", m.getReadAt(), "createdAt", m.getCreatedAt(),
                "sender", sender == null ? null : J.of("id", sender.getId(), "name", sender.getName(), "role", sender.getRole()));
    }

    private ChatThread assertAccess(Integer threadId, Integer userId) {
        return threads.findAccessible(threadId, userId).orElseThrow(() -> AppException.forbidden("Accès refusé à cette conversation"));
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> listContacts(Integer userId) {
        return users.findContacts(userId).stream()
                .map(u -> J.of("userId", u.getId(), "name", displayName(u), "email", u.getEmail(), "role", u.getRole()))
                .toList();
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> listThreads(Integer userId) {
        return threads.findForUser(userId).stream()
                .map(t -> mapThread(t, userId, messages.countUnread(t.getId(), userId))).toList();
    }

    @Transactional
    public Map<String, Object> openDirectThread(Integer userId, Integer otherUserId) {
        users.findByIdAndIsArchivedFalse(otherUserId).orElseThrow(() -> AppException.notFound("Utilisateur cible introuvable"));
        if (userId.equals(otherUserId)) throw AppException.badRequest("Conversation invalide");
        int a = Math.min(userId, otherUserId);
        int b = Math.max(userId, otherUserId);
        ChatThread t = threads.findByParticipantAUserIdAndParticipantBUserId(a, b).orElseGet(() -> {
            ChatThread nt = new ChatThread();
            nt.setParticipantAUserId(a);
            nt.setParticipantBUserId(b);
            nt.setLastMessageAt(Instant.now());
            return threads.save(nt);
        });
        return mapThread(t, userId, 0);
    }

    @Transactional(readOnly = true)
    public Map<String, Object> getMessages(Integer threadId, Integer userId, int limit, Integer beforeMessageId) {
        assertAccess(threadId, userId);
        PageRequest page = PageRequest.of(0, limit + 1);
        List<ChatMessage> list = beforeMessageId != null
                ? messages.findByThreadIdAndIdLessThanOrderByIdDesc(threadId, beforeMessageId, page)
                : messages.findByThreadIdOrderByIdDesc(threadId, page);
        boolean hasMore = list.size() > limit;
        List<ChatMessage> current = new ArrayList<>(hasMore ? list.subList(0, limit) : list);
        Integer nextBefore = hasMore && !current.isEmpty() ? current.get(current.size() - 1).getId() : null;
        Collections.reverse(current);
        return J.of("messages", current.stream().map(this::mapMessage).toList(),
                "pageInfo", J.of("hasMore", hasMore, "nextBeforeMessageId", nextBefore));
    }

    @Transactional
    public Map<String, Object> sendMessage(Integer threadId, Integer userId, String rawContent) {
        ChatThread t = assertAccess(threadId, userId);
        String content = rawContent == null ? "" : rawContent.trim();
        if (content.isEmpty()) throw AppException.badRequest("Le message est vide");
        ChatMessage m = new ChatMessage();
        m.setThreadId(threadId);
        m.setSenderUserId(userId);
        m.setContent(content);
        m = messages.save(m);
        t.setLastMessageAt(Instant.now());
        threads.save(t);
        return mapMessage(m);
    }

    @Transactional
    public int markThreadAsRead(Integer threadId, Integer userId) {
        assertAccess(threadId, userId);
        return messages.markRead(threadId, userId, Instant.now());
    }
}
