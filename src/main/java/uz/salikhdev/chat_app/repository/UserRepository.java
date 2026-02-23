package uz.salikhdev.chat_app.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import uz.salikhdev.chat_app.entity.User;

import java.util.List;
import java.util.Optional;

public interface UserRepository extends JpaRepository<User, Long> {

    Optional<User> findByUsername(String username);

    boolean existsByUsername(String username);

    List<User> findByUsernameContainingIgnoreCaseOrDisplayNameContainingIgnoreCase(
            String username, String displayName
    );
}
