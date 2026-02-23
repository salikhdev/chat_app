package uz.salikhdev.chat_app.dto.response;

import lombok.AllArgsConstructor;
import lombok.Getter;

import java.time.Instant;

@Getter
@AllArgsConstructor
public class StatusChangeDto {

    private String username;
    private String status;
    private Instant timestamp;
}
