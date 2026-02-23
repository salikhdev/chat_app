package uz.salikhdev.chat_app.component;

import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.MessageDeliveryException;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.ChannelInterceptor;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.Queue;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedQueue;

@Component
public class RateLimitInterceptor implements ChannelInterceptor {

    private final ConcurrentHashMap<String, Queue<Instant>> userMessageTimes =
            new ConcurrentHashMap<>();

    private static final int MAX_MESSAGES_PER_SECOND = 5;

    @Override
    public Message<?> preSend(Message<?> message, MessageChannel channel) {
        StompHeaderAccessor accessor = StompHeaderAccessor.wrap(message);

        if (StompCommand.SEND.equals(accessor.getCommand()) && accessor.getUser() != null) {
            String username = accessor.getUser().getName();

            Queue<Instant> times = userMessageTimes
                    .computeIfAbsent(username, k -> new ConcurrentLinkedQueue<>());

            Instant now = Instant.now();
            times.removeIf(t -> t.isBefore(now.minusSeconds(1)));

            if (times.size() >= MAX_MESSAGES_PER_SECOND) {
                throw new MessageDeliveryException(
                        "Rate limit exceeded. Max " + MAX_MESSAGES_PER_SECOND + " messages per second."
                );
            }

            times.add(now);
        }
        return message;
    }
}
