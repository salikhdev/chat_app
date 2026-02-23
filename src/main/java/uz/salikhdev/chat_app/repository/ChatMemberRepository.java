package uz.salikhdev.chat_app.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import uz.salikhdev.chat_app.entity.ChatMember;
import uz.salikhdev.chat_app.entity.ChatRoom;
import uz.salikhdev.chat_app.entity.User;

import java.util.Optional;

public interface ChatMemberRepository extends JpaRepository<ChatMember, Long> {

    boolean existsByUserAndChatRoom(User user, ChatRoom chatRoom);

    Optional<ChatMember> findByUserAndChatRoom(User user, ChatRoom chatRoom);

    void deleteByUserAndChatRoom(User user, ChatRoom chatRoom);
}
