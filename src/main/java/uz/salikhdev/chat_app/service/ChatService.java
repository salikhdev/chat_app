package uz.salikhdev.chat_app.service;

import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import uz.salikhdev.chat_app.dto.response.ChatRoomResponse;
import uz.salikhdev.chat_app.entity.ChatMember;
import uz.salikhdev.chat_app.entity.ChatRoom;
import uz.salikhdev.chat_app.entity.Message;
import uz.salikhdev.chat_app.entity.User;
import uz.salikhdev.chat_app.enums.ChatRoomType;
import uz.salikhdev.chat_app.enums.MemberRole;
import uz.salikhdev.chat_app.enums.MessageStatus;
import uz.salikhdev.chat_app.repository.ChatMemberRepository;
import uz.salikhdev.chat_app.repository.ChatRoomRepository;
import uz.salikhdev.chat_app.repository.MessageRepository;
import uz.salikhdev.chat_app.repository.UserRepository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

@Service
@RequiredArgsConstructor
@Transactional
public class ChatService {

    private final ChatRoomRepository chatRoomRepository;
    private final ChatMemberRepository chatMemberRepository;
    private final MessageRepository messageRepository;
    private final UserRepository userRepository;

    // ===== PRIVATE CHAT =====

    public ChatRoom createPrivateChat(String currentUsername, String recipientUsername) {
        User currentUser = findUser(currentUsername);
        User recipient = findUser(recipientUsername);
        return findOrCreatePrivateChat(currentUser, recipient);
    }

    public Message sendPrivateMessage(String senderUsername, String recipientUsername,
                                       String content, String idempotencyKey) {
        if (idempotencyKey != null) {
            Optional<Message> existing = messageRepository.findByIdempotencyKey(idempotencyKey);
            if (existing.isPresent()) {
                return existing.get();
            }
        }

        User sender = findUser(senderUsername);
        User recipient = findUser(recipientUsername);

        ChatRoom chatRoom = findOrCreatePrivateChat(sender, recipient);

        Message message = new Message();
        message.setContent(content);
        message.setSender(sender);
        message.setChatRoom(chatRoom);
        message.setTimestamp(Instant.now());
        message.setStatus(MessageStatus.SENT);
        message.setIdempotencyKey(idempotencyKey);

        return messageRepository.save(message);
    }

    private ChatRoom findOrCreatePrivateChat(User user1, User user2) {
        return chatRoomRepository
                .findPrivateChatBetween(user1.getId(), user2.getId())
                .orElseGet(() -> createPrivateChat(user1, user2));
    }

    private ChatRoom createPrivateChat(User user1, User user2) {
        ChatRoom chatRoom = new ChatRoom();
        chatRoom.setType(ChatRoomType.PRIVATE);
        chatRoom.setCreatedBy(user1);
        chatRoom.setCreatedAt(Instant.now());
        chatRoom = chatRoomRepository.save(chatRoom);

        addMember(chatRoom, user1, MemberRole.MEMBER);
        addMember(chatRoom, user2, MemberRole.MEMBER);

        return chatRoom;
    }

    // ===== GROUP CHAT =====

    public ChatRoom createGroup(String creatorUsername, String groupName, List<String> memberUsernames) {
        User creator = findUser(creatorUsername);

        ChatRoom chatRoom = new ChatRoom();
        chatRoom.setName(groupName);
        chatRoom.setType(ChatRoomType.GROUP);
        chatRoom.setCreatedBy(creator);
        chatRoom = chatRoomRepository.save(chatRoom);

        addMember(chatRoom, creator, MemberRole.ADMIN);

        for (String username : memberUsernames) {
            User member = findUser(username);
            addMember(chatRoom, member, MemberRole.MEMBER);
        }

        return chatRoom;
    }

    public Message sendGroupMessage(String senderUsername, Long groupId,
                                     String content, String idempotencyKey) {
        if (idempotencyKey != null) {
            Optional<Message> existing = messageRepository.findByIdempotencyKey(idempotencyKey);
            if (existing.isPresent()) {
                return existing.get();
            }
        }

        User sender = findUser(senderUsername);
        ChatRoom chatRoom = chatRoomRepository.findById(groupId)
                .orElseThrow(() -> new RuntimeException("Group not found"));

        boolean isMember = chatMemberRepository.existsByUserAndChatRoom(sender, chatRoom);
        if (!isMember) {
            throw new RuntimeException("You are not a member of this group");
        }

        Message message = new Message();
        message.setContent(content);
        message.setSender(sender);
        message.setChatRoom(chatRoom);
        message.setTimestamp(Instant.now());
        message.setStatus(MessageStatus.SENT);
        message.setIdempotencyKey(idempotencyKey);

        return messageRepository.save(message);
    }

    public void addMemberToGroup(String adminUsername, Long groupId, String newMemberUsername) {
        User admin = findUser(adminUsername);
        ChatRoom chatRoom = chatRoomRepository.findById(groupId)
                .orElseThrow(() -> new RuntimeException("Group not found"));

        ChatMember adminMember = chatMemberRepository.findByUserAndChatRoom(admin, chatRoom)
                .orElseThrow(() -> new RuntimeException("You are not a member of this group"));

        if (adminMember.getRole() != MemberRole.ADMIN) {
            throw new RuntimeException("Only admins can add members");
        }

        User newMember = findUser(newMemberUsername);

        if (chatMemberRepository.existsByUserAndChatRoom(newMember, chatRoom)) {
            throw new RuntimeException("User is already a member of this group");
        }

        addMember(chatRoom, newMember, MemberRole.MEMBER);
    }

    public void removeMemberFromGroup(String adminUsername, Long groupId, Long userId) {
        User admin = findUser(adminUsername);
        ChatRoom chatRoom = chatRoomRepository.findById(groupId)
                .orElseThrow(() -> new RuntimeException("Group not found"));

        ChatMember adminMember = chatMemberRepository.findByUserAndChatRoom(admin, chatRoom)
                .orElseThrow(() -> new RuntimeException("You are not a member of this group"));

        if (adminMember.getRole() != MemberRole.ADMIN) {
            throw new RuntimeException("Only admins can remove members");
        }

        User userToRemove = userRepository.findById(userId)
                .orElseThrow(() -> new RuntimeException("User not found"));

        chatMemberRepository.deleteByUserAndChatRoom(userToRemove, chatRoom);
    }

    // ===== COMMON =====

    public List<ChatRoomResponse> getUserChats(String username) {
        User user = findUser(username);
        List<ChatRoom> chatRooms = chatRoomRepository.findAllByUserIdOrderByLastMessage(user.getId());

        return chatRooms.stream()
                .map(cr -> {
                    long unread = messageRepository.countUnreadMessages(cr.getId(), username);
                    return ChatRoomResponse.from(cr, unread);
                })
                .toList();
    }

    public Page<Message> getChatHistory(Long chatRoomId, Pageable pageable) {
        return messageRepository.findByChatRoomIdOrderByTimestampDesc(chatRoomId, pageable);
    }

    public List<Message> getUnreadMessages(Long chatId, String username) {
        return messageRepository.findUnreadMessages(chatId, username);
    }

    public void markMessagesAsRead(String username, Long chatId, Long lastMessageId) {
        messageRepository.markAsRead(chatId, lastMessageId, username);
    }

    private void addMember(ChatRoom chatRoom, User user, MemberRole role) {
        ChatMember member = new ChatMember();
        member.setChatRoom(chatRoom);
        member.setUser(user);
        member.setRole(role);
        chatMemberRepository.save(member);
    }

    private User findUser(String username) {
        return userRepository.findByUsername(username)
                .orElseThrow(() -> new RuntimeException("User not found: " + username));
    }
}
