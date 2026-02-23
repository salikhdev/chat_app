package uz.salikhdev.chat_app.security;

import lombok.RequiredArgsConstructor;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.MessageDeliveryException;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.ChannelInterceptor;
import org.springframework.stereotype.Component;
import uz.salikhdev.chat_app.entity.ChatRoom;
import uz.salikhdev.chat_app.entity.User;
import uz.salikhdev.chat_app.repository.ChatMemberRepository;
import uz.salikhdev.chat_app.repository.UserRepository;

import java.security.Principal;

@Component
@RequiredArgsConstructor
public class SubscriptionInterceptor implements ChannelInterceptor {

    private final ChatMemberRepository chatMemberRepository;
    private final UserRepository userRepository;

    @Override
    public Message<?> preSend(Message<?> message, MessageChannel channel) {
        StompHeaderAccessor accessor = StompHeaderAccessor.wrap(message);

        if (StompCommand.SUBSCRIBE.equals(accessor.getCommand())) {
            String destination = accessor.getDestination();
            Principal principal = accessor.getUser();

            if (destination != null && destination.startsWith("/topic/group.")) {
                Long groupId = extractGroupId(destination);
                String username = principal.getName();

                User user = userRepository.findByUsername(username).orElseThrow();
                ChatRoom chatRoom = new ChatRoom();
                chatRoom.setId(groupId);

                boolean isMember = chatMemberRepository.existsByUserAndChatRoom(user, chatRoom);

                if (!isMember) {
                    throw new MessageDeliveryException(
                            "You are not a member of group " + groupId
                    );
                }
            }
        }
        return message;
    }

    private Long extractGroupId(String destination) {
        String[] parts = destination.split("\\.");
        return Long.parseLong(parts[parts.length - 1]);
    }
}
