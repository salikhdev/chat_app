package uz.salikhdev.chat_app.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class GroupMessageRequest {

    @NotNull
    private Long groupId;

    @NotBlank
    @Size(max = 4000)
    private String content;

    private String idempotencyKey;
}
