package sn.santesn.api.modules.notification;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import sn.santesn.api.common.AppException;
import sn.santesn.api.common.Views;
import sn.santesn.api.domain.entity.Notification;
import sn.santesn.api.domain.repository.NotificationRepository;
import sn.santesn.api.domain.repository.UserRepository;

/** Notifications in-app (lecture, marquage comme lu, archivage) ; utilisé aussi par les autres modules. */
@Service
public class NotificationService {

    private final NotificationRepository repo;
    private final UserRepository users;

    public NotificationService(NotificationRepository repo, UserRepository users) {
        this.repo = repo;
        this.users = users;
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> findByUserId(Integer userId) {
        return repo.findByUserIdAndIsArchivedFalseOrderByCreatedAtDesc(userId).stream().map(Views::notification).toList();
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> findUnread(Integer userId) {
        return repo.findByUserIdAndLuFalseAndIsArchivedFalseOrderByCreatedAtDesc(userId).stream().map(Views::notification).toList();
    }

    @Transactional(readOnly = true)
    public long unreadCount(Integer userId) {
        return repo.countByUserIdAndLuFalseAndIsArchivedFalse(userId);
    }

    @Transactional
    public Map<String, Object> create(Integer userId, String titre, String message) {
        users.findByIdAndIsArchivedFalse(userId).orElseThrow(() -> AppException.notFound("Utilisateur non trouvé"));
        return Views.notification(notify(userId, titre, message));
    }

    /** Crée une notification sans contrôle (usage interne par les autres modules). */
    @Transactional
    public Notification notify(Integer userId, String titre, String message) {
        Notification n = new Notification();
        n.setUserId(userId);
        n.setTitre(titre);
        n.setMessage(message);
        n.setLu(false);
        return repo.save(n);
    }

    @Transactional
    public Map<String, Object> markAsRead(Integer id, Integer userId) {
        Notification n = repo.findByIdAndUserIdAndIsArchivedFalse(id, userId)
                .orElseThrow(() -> AppException.notFound("Notification non trouvée"));
        n.setLu(true);
        return Views.notification(repo.save(n));
    }

    @Transactional
    public void markAllAsRead(Integer userId) {
        repo.markAllRead(userId);
    }

    @Transactional
    public void delete(Integer id, Integer userId) {
        Notification n = repo.findByIdAndUserIdAndIsArchivedFalse(id, userId)
                .orElseThrow(() -> AppException.notFound("Notification non trouvée"));
        n.setIsArchived(true);
        n.setArchivedAt(Instant.now());
        n.setLu(true);
        repo.save(n);
    }
}
