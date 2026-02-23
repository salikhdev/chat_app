package uz.salikhdev.chat_app.dto.response;

import lombok.AllArgsConstructor;
import lombok.Getter;
import uz.salikhdev.chat_app.entity.Message;
import uz.salikhdev.chat_app.enums.ChatRoomType;
import uz.salikhdev.chat_app.enums.MessageStatus;

import java.time.Instant;

@Getter
@AllArgsConstructor
public class MessageResponse {

    private Long id;
    private String content;
    private String senderUsername;
    private String senderDisplayName;
    private Long chatRoomId;
    private ChatRoomType chatRoomType;
    private MessageStatus status;
    private Instant timestamp;

    public static MessageResponse from(Message message) {
        return new MessageResponse(
                message.getId(),
                message.getContent(),
                message.getSender().getUsername(),
                message.getSender().getDisplayName(),
                message.getChatRoom().getId(),
                message.getChatRoom().getType(),
                message.getStatus(),
                message.getTimestamp()
        );
    }
}
