package sn.santesn.api.modules.chat;

import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import sn.santesn.api.common.ApiResponse;
import sn.santesn.api.common.AppException;
import sn.santesn.api.common.J;
import sn.santesn.api.security.CurrentUser;
import sn.santesn.api.security.RequireAuth;

@Tag(name = "Chat", description = "Messagerie patient / médecin / secrétariat")
@RestController
@RequestMapping("/api/v1/chat")
@RequireAuth
public class ChatController {

    public record SendMessageRequest(@NotBlank(message = "Le message est requis") @Size(max = 2000, message = "Message trop long") String content) {}

    private final ChatService service;

    public ChatController(ChatService service) {
        this.service = service;
    }

    @GetMapping("/contacts")
    public Map<String, Object> contacts() {
        return ApiResponse.success(service.listContacts(CurrentUser.get().id()), "Contacts chat récupérés");
    }

    @GetMapping("/threads")
    public Map<String, Object> threads() {
        return ApiResponse.success(service.listThreads(CurrentUser.get().id()), "Conversations récupérées");
    }

    @PostMapping("/threads/direct/{otherUserId}")
    @Transactional
    public Map<String, Object> openDirect(@PathVariable Integer otherUserId) {
        Integer userId = CurrentUser.get().id();
        Map<String, Object> thread = service.openDirectThread(userId, otherUserId);
        Integer threadId = (Integer) thread.get("threadId");
        Map<String, Object> page = service.getMessages(threadId, userId, 20, null);
        service.markThreadAsRead(threadId, userId);
        return ApiResponse.success(J.of("thread", thread, "messages", page.get("messages"), "pageInfo", page.get("pageInfo")), "Conversation ouverte");
    }

    @GetMapping("/threads/{threadId}/messages")
    @Transactional
    public Map<String, Object> messages(@PathVariable Integer threadId,
                                        @RequestParam(required = false) Integer limit,
                                        @RequestParam(required = false) Integer beforeMessageId) {
        int l = limit == null ? 50 : limit;
        if (l < 1 || l > 100) throw AppException.badRequest("limit doit être compris entre 1 et 100");
        Integer userId = CurrentUser.get().id();
        Map<String, Object> page = service.getMessages(threadId, userId, l, beforeMessageId);
        int readCount = service.markThreadAsRead(threadId, userId);
        Map<String, Object> data = new LinkedHashMap<>(page);
        data.put("readCount", readCount);
        return ApiResponse.success(data, "Messages récupérés");
    }

    @PostMapping("/threads/{threadId}/messages")
    public ResponseEntity<Map<String, Object>> send(@PathVariable Integer threadId, @Valid @RequestBody SendMessageRequest b) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.created(service.sendMessage(threadId, CurrentUser.get().id(), b.content()), "Message envoyé"));
    }

    @PutMapping("/threads/{threadId}/read")
    public Map<String, Object> read(@PathVariable Integer threadId) {
        return ApiResponse.success(Map.of("count", service.markThreadAsRead(threadId, CurrentUser.get().id())), "Messages marqués comme lus");
    }
}
