package uz.salikhdev.chat_app.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import uz.salikhdev.chat_app.entity.ChatRoom;

import java.util.List;
import java.util.Optional;

public interface ChatRoomRepository extends JpaRepository<ChatRoom, Long> {

    @Query("""
        SELECT cr FROM ChatRoom cr
        WHERE cr.type = 'PRIVATE'
        AND cr.id IN (
            SELECT cm1.chatRoom.id FROM ChatMember cm1
            WHERE cm1.user.id = :userId1
        )
        AND cr.id IN (
            SELECT cm2.chatRoom.id FROM ChatMember cm2
            WHERE cm2.user.id = :userId2
        )
    """)
    Optional<ChatRoom> findPrivateChatBetween(
            @Param("userId1") Long userId1,
            @Param("userId2") Long userId2
    );

    @Query("""
        SELECT cr FROM ChatRoom cr
        JOIN ChatMember cm ON cm.chatRoom = cr
        WHERE cm.user.id = :userId
        ORDER BY (
            SELECT MAX(m.timestamp) FROM Message m WHERE m.chatRoom = cr
        ) DESC
    """)
    List<ChatRoom> findAllByUserIdOrderByLastMessage(@Param("userId") Long userId);
}
