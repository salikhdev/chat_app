package uz.salikhdev.chat_app.controller;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.messaging.handler.annotation.MessageMapping;
import org.springframework.messaging.handler.annotation.Payload;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Controller;
import uz.salikhdev.chat_app.component.WebSocketSessionRegistry;
import uz.salikhdev.chat_app.dto.request.GroupMessageRequest;
import uz.salikhdev.chat_app.dto.request.MarkReadRequest;
import uz.salikhdev.chat_app.dto.request.PrivateMessageRequest;
import uz.salikhdev.chat_app.dto.request.TypingRequest;
import uz.salikhdev.chat_app.dto.response.MessageResponse;
import uz.salikhdev.chat_app.dto.response.ReadReceiptResponse;
import uz.salikhdev.chat_app.dto.response.TypingResponse;
import uz.salikhdev.chat_app.entity.Message;
import uz.salikhdev.chat_app.enums.ChatRoomType;
import uz.salikhdev.chat_app.service.ChatService;

import java.security.Principal;
import java.time.Instant;

@Controller
@RequiredArgsConstructor
@Slf4j
public class ChatWebSocketController {

    private final ChatService chatService;
    private final SimpMessagingTemplate messagingTemplate;
    private final WebSocketSessionRegistry sessionRegistry;

    // ==========================================
    // PRIVATE CHAT — User to User
    // ==========================================
    @MessageMapping("/chat.sendPrivate")
    public void sendPrivateMessage(
            @Payload PrivateMessageRequest request,
            Principal principal
    ) {
        String senderUsername = principal.getName();

        Message savedMessage = chatService.sendPrivateMessage(
                senderUsername,
                request.getRecipientUsername(),
                request.getContent(),
                request.getIdempotencyKey()
        );

        MessageResponse response = MessageResponse.from(savedMessage);

        // Qabul qiluvchiga yuborish
        messagingTemplate.convertAndSendToUser(
                request.getRecipientUsername(),
                "/queue/messages",
                response
        );

        // Yuboruvchiga ham confirmation (boshqa qurilmalari uchun)
        messagingTemplate.convertAndSendToUser(
                senderUsername,
                "/queue/messages",
                response
        );
    }

    // ==========================================
    // GROUP CHAT — Group to Users
    // ==========================================
    @MessageMapping("/chat.sendGroup")
    public void sendGroupMessage(
            @Payload GroupMessageRequest request,
            Principal principal
    ) {
        String senderUsername = principal.getName();

        Message savedMessage = chatService.sendGroupMessage(
                senderUsername,
                request.getGroupId(),
                request.getContent(),
                request.getIdempotencyKey()
        );

        MessageResponse response = MessageResponse.from(savedMessage);

        // Guruhning barcha a'zolariga yuborish
        messagingTemplate.convertAndSend(
                "/topic/group." + request.getGroupId(),
                response
        );
    }

    // ==========================================
    // TYPING INDICATOR
    // ==========================================
    @MessageMapping("/chat.typing")
    public void handleTyping(
            @Payload TypingRequest request,
            Principal principal
    ) {
        String username = principal.getName();

        TypingResponse response = new TypingResponse(
                username, request.getChatId(), true
        );

        if (request.getChatType() == ChatRoomType.PRIVATE) {
            messagingTemplate.convertAndSendToUser(
                    request.getRecipientUsername(),
                    "/queue/typing",
                    response
            );
        } else {
            messagingTemplate.convertAndSend(
                    "/topic/chat." + request.getChatId() + ".typing",
                    response
            );
        }
    }

    // ==========================================
    // MARK AS READ
    // ==========================================
    @MessageMapping("/chat.markRead")
    public void markAsRead(
            @Payload MarkReadRequest request,
            Principal principal
    ) {
        String username = principal.getName();
        chatService.markMessagesAsRead(username, request.getChatId(), request.getLastMessageId());

        ReadReceiptResponse receipt = new ReadReceiptResponse(
                username, request.getChatId(), request.getLastMessageId(), Instant.now()
        );

        messagingTemplate.convertAndSend(
                "/topic/chat." + request.getChatId() + ".read",
                receipt
        );
    }
}
