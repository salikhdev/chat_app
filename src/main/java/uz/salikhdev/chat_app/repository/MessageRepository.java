package uz.salikhdev.chat_app.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import uz.salikhdev.chat_app.entity.Message;

import java.util.List;
import java.util.Optional;

public interface MessageRepository extends JpaRepository<Message, Long> {

    Page<Message> findByChatRoomIdOrderByTimestampDesc(Long chatRoomId, Pageable pageable);

    Optional<Message> findByIdempotencyKey(String idempotencyKey);

    @Query("""
        SELECT m FROM Message m
        WHERE m.chatRoom.id = :chatId
        AND m.status <> 'READ'
        AND m.sender.username <> :username
        ORDER BY m.timestamp ASC
    """)
    List<Message> findUnreadMessages(
            @Param("chatId") Long chatId,
            @Param("username") String username
    );

    @Modifying
    @Query("""
        UPDATE Message m SET m.status = 'READ'
        WHERE m.chatRoom.id = :chatId
        AND m.id <= :lastMessageId
        AND m.sender.username <> :username
        AND m.status <> 'READ'
    """)
    void markAsRead(
            @Param("chatId") Long chatId,
            @Param("lastMessageId") Long lastMessageId,
            @Param("username") String username
    );

    @Query("""
        SELECT COUNT(m) FROM Message m
        WHERE m.chatRoom.id = :chatId
        AND m.status <> 'READ'
        AND m.sender.username <> :username
    """)
    long countUnreadMessages(
            @Param("chatId") Long chatId,
            @Param("username") String username
    );
}
