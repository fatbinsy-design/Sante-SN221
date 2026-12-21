package sn.santesn.api.modules.notification;

import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import sn.santesn.api.common.ApiResponse;
import sn.santesn.api.security.CurrentUser;
import sn.santesn.api.security.RequireAuth;

@Tag(name = "Notifications")
@RestController
@RequestMapping("/api/v1/notifications")
@RequireAuth
public class NotificationController {

    public record CreateNotificationRequest(@NotNull @Positive Integer userId, @NotBlank String titre, @NotBlank String message) {}

    private final NotificationService service;

    public NotificationController(NotificationService service) {
        this.service = service;
    }

    @GetMapping
    public Map<String, Object> mine() {
        return ApiResponse.success(service.findByUserId(CurrentUser.get().id()), "Notifications récupérées avec succès");
    }

    @GetMapping("/unread")
    public Map<String, Object> unread() {
        return ApiResponse.success(service.findUnread(CurrentUser.get().id()), "Notifications non lues récupérées avec succès");
    }

    @GetMapping("/unread/count")
    public Map<String, Object> unreadCount() {
        return ApiResponse.success(Map.of("count", service.unreadCount(CurrentUser.get().id())), "Nombre de notifications non lues récupéré");
    }

    @RequireAuth(roles = {"admin", "medecin", "secretaire"})
    @PostMapping
    public ResponseEntity<Map<String, Object>> create(@Valid @RequestBody CreateNotificationRequest b) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.created(service.create(b.userId(), b.titre(), b.message()), "Notification créée avec succès"));
    }

    @PutMapping("/read-all")
    public Map<String, Object> readAll() {
        service.markAllAsRead(CurrentUser.get().id());
        return ApiResponse.success(null, "Toutes les notifications marquées comme lues");
    }

    @PutMapping("/{id}/read")
    public Map<String, Object> read(@PathVariable Integer id) {
        return ApiResponse.success(service.markAsRead(id, CurrentUser.get().id()), "Notification marquée comme lue");
    }

    @DeleteMapping("/{id}")
    public Map<String, Object> delete(@PathVariable Integer id) {
        service.delete(id, CurrentUser.get().id());
        return ApiResponse.success(null, "Notification archivée avec succès");
    }
}
