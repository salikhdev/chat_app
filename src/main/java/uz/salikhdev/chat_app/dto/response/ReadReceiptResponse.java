package uz.salikhdev.chat_app.dto.response;

import lombok.AllArgsConstructor;
import lombok.Getter;

import java.time.Instant;

@Getter
@AllArgsConstructor
public class ReadReceiptResponse {

    private String username;
    private Long chatId;
    private Long lastReadMessageId;
    private Instant readAt;
}
