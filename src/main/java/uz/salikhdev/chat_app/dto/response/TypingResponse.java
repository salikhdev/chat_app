package uz.salikhdev.chat_app.dto.response;

import lombok.AllArgsConstructor;
import lombok.Getter;

@Getter
@AllArgsConstructor
public class TypingResponse {

    private String username;
    private Long chatId;
    private boolean typing;
}
