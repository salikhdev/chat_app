package uz.salikhdev.chat_app.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import uz.salikhdev.chat_app.enums.MemberRole;

import java.time.Instant;

@Entity
@Getter
@Setter
@NoArgsConstructor
public class ChatMember {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(nullable = false)
    private User user;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(nullable = false)
    private ChatRoom chatRoom;

    @Enumerated(EnumType.STRING)
    private MemberRole role = MemberRole.MEMBER;

    private Instant joinedAt = Instant.now();
}
