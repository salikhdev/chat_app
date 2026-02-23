package uz.salikhdev.chat_app.dto.request;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class MarkReadRequest {

    private Long chatId;
    private Long lastMessageId;
}
