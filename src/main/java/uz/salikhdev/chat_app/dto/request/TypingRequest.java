package uz.salikhdev.chat_app.dto.request;

import lombok.Getter;
import lombok.Setter;
import uz.salikhdev.chat_app.enums.ChatRoomType;

@Getter
@Setter
public class TypingRequest {

    private Long chatId;
    private ChatRoomType chatType;
    private String recipientUsername;
}
