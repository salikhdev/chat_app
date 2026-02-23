package uz.salikhdev.chat_app.controller;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import uz.salikhdev.chat_app.dto.request.AddMemberRequest;
import uz.salikhdev.chat_app.dto.request.CreateGroupRequest;
import uz.salikhdev.chat_app.dto.request.CreatePrivateChatRequest;
import uz.salikhdev.chat_app.dto.response.ChatRoomResponse;
import uz.salikhdev.chat_app.dto.response.MessageResponse;
import uz.salikhdev.chat_app.entity.ChatRoom;
import uz.salikhdev.chat_app.service.ChatService;

import java.util.List;

@RestController
@RequestMapping("/api/chats")
@RequiredArgsConstructor
public class ChatController {

    private final ChatService chatService;

    @PostMapping("/private")
    public ResponseEntity<Long> createPrivateChat(
            @AuthenticationPrincipal String username,
            @Valid @RequestBody CreatePrivateChatRequest request
    ) {
        ChatRoom chatRoom = chatService.createPrivateChat(username, request.getRecipientUsername());
        return ResponseEntity.ok(chatRoom.getId());
    }

    @PostMapping("/group")
    public ResponseEntity<Long> createGroup(
            @AuthenticationPrincipal String username,
            @Valid @RequestBody CreateGroupRequest request
    ) {
        ChatRoom chatRoom = chatService.createGroup(
                username, request.getName(), request.getMemberUsernames()
        );
        return ResponseEntity.ok(chatRoom.getId());
    }

    @GetMapping
    public ResponseEntity<List<ChatRoomResponse>> getMyChats(
            @AuthenticationPrincipal String username
    ) {
        return ResponseEntity.ok(chatService.getUserChats(username));
    }

    @GetMapping("/{id}/messages")
    public ResponseEntity<Page<MessageResponse>> getChatMessages(
            @PathVariable Long id,
            @PageableDefault(size = 50) Pageable pageable
    ) {
        Page<MessageResponse> messages = chatService.getChatHistory(id, pageable)
                .map(MessageResponse::from);
        return ResponseEntity.ok(messages);
    }

    @GetMapping("/{chatId}/messages/unread")
    public ResponseEntity<List<MessageResponse>> getUnreadMessages(
            @PathVariable Long chatId,
            @AuthenticationPrincipal String username
    ) {
        List<MessageResponse> messages = chatService.getUnreadMessages(chatId, username).stream()
                .map(MessageResponse::from)
                .toList();
        return ResponseEntity.ok(messages);
    }

    @PostMapping("/{id}/members")
    public ResponseEntity<Void> addMember(
            @AuthenticationPrincipal String username,
            @PathVariable Long id,
            @Valid @RequestBody AddMemberRequest request
    ) {
        chatService.addMemberToGroup(username, id, request.getUsername());
        return ResponseEntity.ok().build();
    }

    @DeleteMapping("/{id}/members/{userId}")
    public ResponseEntity<Void> removeMember(
            @AuthenticationPrincipal String username,
            @PathVariable Long id,
            @PathVariable Long userId
    ) {
        chatService.removeMemberFromGroup(username, id, userId);
        return ResponseEntity.ok().build();
    }
}
