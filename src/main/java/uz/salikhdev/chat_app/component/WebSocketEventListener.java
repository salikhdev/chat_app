package uz.salikhdev.chat_app.component;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.event.EventListener;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.messaging.SessionConnectedEvent;
import org.springframework.web.socket.messaging.SessionDisconnectEvent;
import uz.salikhdev.chat_app.dto.response.StatusChangeDto;
import uz.salikhdev.chat_app.service.UserService;

import java.security.Principal;
import java.time.Instant;

@Component
@RequiredArgsConstructor
@Slf4j
public class WebSocketEventListener {

    private final UserService userService;
    private final SimpMessagingTemplate messagingTemplate;
    private final WebSocketSessionRegistry sessionRegistry;

    @EventListener
    public void handleConnect(SessionConnectedEvent event) {
        StompHeaderAccessor accessor = StompHeaderAccessor.wrap(event.getMessage());
        String username = getUsername(accessor);
        String sessionId = accessor.getSessionId();

        if (username != null && sessionId != null) {
            log.info("User connected: {} (session: {})", username, sessionId);
            sessionRegistry.addSession(username, sessionId);
            userService.setUserOnline(username);
            broadcastStatusChange(username, "ONLINE");
        }
    }

    @EventListener
    public void handleDisconnect(SessionDisconnectEvent event) {
        StompHeaderAccessor accessor = StompHeaderAccessor.wrap(event.getMessage());
        String username = getUsername(accessor);
        String sessionId = accessor.getSessionId();

        if (username != null && sessionId != null) {
            log.info("User disconnected: {} (session: {})", username, sessionId);
            sessionRegistry.removeSession(username, sessionId);

            if (!sessionRegistry.isUserOnline(username)) {
                userService.setUserOffline(username);
                broadcastStatusChange(username, "OFFLINE");
            }
        }
    }

    private void broadcastStatusChange(String username, String status) {
        StatusChangeDto dto = new StatusChangeDto(username, status, Instant.now());
        messagingTemplate.convertAndSend("/topic/status", dto);
    }

    private String getUsername(StompHeaderAccessor accessor) {
        Principal principal = accessor.getUser();
        return principal != null ? principal.getName() : null;
    }
}
