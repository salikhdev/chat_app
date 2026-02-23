package uz.salikhdev.chat_app.dto.response;

import lombok.AllArgsConstructor;
import lombok.Getter;
import uz.salikhdev.chat_app.entity.User;
import uz.salikhdev.chat_app.enums.UserStatus;

import java.time.Instant;

@Getter
@AllArgsConstructor
public class UserResponse {

    private Long id;
    private String username;
    private String displayName;
    private String avatarUrl;
    private UserStatus status;
    private Instant lastSeen;

    public static UserResponse from(User user) {
        return new UserResponse(
                user.getId(),
                user.getUsername(),
                user.getDisplayName(),
                user.getAvatarUrl(),
                user.getStatus(),
                user.getLastSeen()
        );
    }
}
