package uz.salikhdev.chat_app.service;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import uz.salikhdev.chat_app.entity.User;
import uz.salikhdev.chat_app.enums.UserStatus;
import uz.salikhdev.chat_app.repository.UserRepository;

import java.time.Instant;
import java.util.List;

@Service
@RequiredArgsConstructor
public class UserService {

    private final UserRepository userRepository;

    public User findByUsername(String username) {
        return userRepository.findByUsername(username)
                .orElseThrow(() -> new RuntimeException("User not found: " + username));
    }

    public User findById(Long id) {
        return userRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("User not found: " + id));
    }

    public List<User> searchUsers(String query) {
        return userRepository.findByUsernameContainingIgnoreCaseOrDisplayNameContainingIgnoreCase(
                query, query
        );
    }

    @Transactional
    public void setUserOnline(String username) {
        userRepository.findByUsername(username).ifPresent(user -> {
            user.setStatus(UserStatus.ONLINE);
            user.setLastSeen(Instant.now());
            userRepository.save(user);
        });
    }

    @Transactional
    public void setUserOffline(String username) {
        userRepository.findByUsername(username).ifPresent(user -> {
            user.setStatus(UserStatus.OFFLINE);
            user.setLastSeen(Instant.now());
            userRepository.save(user);
        });
    }

    @Transactional
    public User updateProfile(String username, String displayName, String avatarUrl) {
        User user = findByUsername(username);
        if (displayName != null) {
            user.setDisplayName(displayName);
        }
        if (avatarUrl != null) {
            user.setAvatarUrl(avatarUrl);
        }
        return userRepository.save(user);
    }
}
