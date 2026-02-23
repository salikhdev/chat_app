package uz.salikhdev.chat_app.dto.response;

import lombok.AllArgsConstructor;
import lombok.Getter;
import uz.salikhdev.chat_app.entity.ChatRoom;
import uz.salikhdev.chat_app.enums.ChatRoomType;

import java.time.Instant;
import java.util.List;

@Getter
@AllArgsConstructor
public class ChatRoomResponse {

    private Long id;
    private String name;
    private ChatRoomType type;
    private Instant createdAt;
    private List<String> memberUsernames;
    private long unreadCount;

    public static ChatRoomResponse from(ChatRoom chatRoom, long unreadCount) {
        List<String> members = chatRoom.getMembers().stream()
                .map(m -> m.getUser().getUsername())
                .toList();

        return new ChatRoomResponse(
                chatRoom.getId(),
                chatRoom.getName(),
                chatRoom.getType(),
                chatRoom.getCreatedAt(),
                members,
                unreadCount
        );
    }
}
