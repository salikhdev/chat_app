# WebSocket + STOMP — Spring Boot bilan Telegram-like Chat

## Mundarija

1. [WebSocket nima?](#1-websocket-nima)
2. [STOMP nima va nima uchun kerak?](#2-stomp-nima-va-nima-uchun-kerak)
3. [Arxitektura — Qanday ishlaydi?](#3-arxitektura--qanday-ishlaydi)
4. [Telegram-like Chat — Texnik Topshiriq (TZ)](#4-telegram-like-chat--texnik-topshiriq-tz)
5. [Ketma-ketlik — Nimadan boshlaymiz?](#5-ketma-ketlik--nimadan-boshlaymiz)
6. [Kod yozamiz — Step by Step](#6-kod-yozamiz--step-by-step)
7. [Muammolar va Yechimlar](#7-muammolar-va-yechimlar)
8. [Best Practices](#8-best-practices)
9. [Production uchun qo'shimcha maslahatlar](#9-production-uchun-qoshimcha-maslahatlar)

---

## 1. WebSocket nima?

**Oddiy HTTP:**
```
Client: "Yangi xabar bormi?" → Server: "Yo'q"
Client: "Yangi xabar bormi?" → Server: "Yo'q"
Client: "Yangi xabar bormi?" → Server: "Ha, mana!"
```
Har safar yangi connection ochiladi va yopiladi. Bu **polling** deyiladi — resurs isrof.

**WebSocket:**
```
Client ←——— doimiy tunnel ———→ Server
         ↕ real-time xabarlar ↕
```
Bir marta connection ochiladi va **ikki tomonlama** (full-duplex) aloqa davom etadi. Server ham o'zi xabar yuborishi mumkin — clientdan so'ramasdan.

### Qachon WebSocket kerak?
| Holat | HTTP | WebSocket |
|-------|------|-----------|
| Forma yuborish | ✅ | ❌ |
| Ro'yxat olish (GET) | ✅ | ❌ |
| Chat xabarlari | ❌ | ✅ |
| Real-time notification | ❌ | ✅ |
| Online/Offline status | ❌ | ✅ |
| Live dashboard | ❌ | ✅ |

---

## 2. STOMP nima va nima uchun kerak?

WebSocket — bu **transport** (quvur). STOMP — bu **protokol** (quvur ichidan nima oqishini belgilaydi).

WebSocket o'zi **text yoki binary frame** yuboradi, lekin:
- Kimga yuborish kerak?
- Qaysi chat/room uchun?
- Bu xabar turi nima?

Bu savollarni **STOMP** hal qiladi.

### STOMP — Simple Text Oriented Messaging Protocol

```
SEND
destination:/app/chat.sendMessage
content-type:application/json

{"chatId": "123", "content": "Salom!"}
^@
```

**Asosiy STOMP buyruqlari:**

| Buyruq | Vazifasi |
|--------|----------|
| `CONNECT` | Serverga ulanish |
| `SUBSCRIBE` | Channelga obuna bo'lish |
| `SEND` | Xabar yuborish |
| `UNSUBSCRIBE` | Obunani bekor qilish |
| `DISCONNECT` | Uzilish |

### Destination turlari (Spring Boot da):

```
/app/*          → @MessageMapping methodlariga boradi (client → server)
/topic/*        → Hammaga broadcast (1-to-many, group chat uchun)
/queue/*        → Faqat bitta userga (1-to-1, private chat uchun)
/user/queue/*   → Specific user ga yuborish (Spring convertAndSendToUser)
```

**Hayotiy misol:**
```
/topic/group.123       → "123" guruh chatidagi barcha a'zolarga
/user/queue/messages   → Faqat o'sha userga private xabar
/user/queue/errors     → Faqat o'sha userga error
```

---

## 3. Arxitektura — Qanday ishlaydi?

### User-to-User (Private Chat)

```
┌──────────┐     SEND /app/chat.private      ┌──────────┐
│  User A  │ ──────────────────────────────→  │  Server  │
│ (Client) │                                  │          │
└──────────┘                                  │  1. Validate
                                              │  2. Save to DB
┌──────────┐  /user/queue/messages            │  3. Send to User B
│  User B  │ ←──────────────────────────────  │          │
│ (Client) │                                  └──────────┘
└──────────┘
```

### Group Chat

```
┌──────────┐     SEND /app/chat.group         ┌──────────┐
│  User A  │ ──────────────────────────────→  │  Server  │
│ (Client) │                                  │          │
└──────────┘                                  │  1. Validate
                                              │  2. Save to DB
┌──────────┐  /topic/group.{groupId}          │  3. Broadcast
│  User B  │ ←──────────────────────────────  │          │
│ (Client) │                                  │          │
└──────────┘                                  │          │
┌──────────┐  /topic/group.{groupId}          │          │
│  User C  │ ←──────────────────────────────  │          │
│ (Client) │                                  └──────────┘
└──────────┘
```

### Connection Lifecycle

```
1. Client → HTTP Upgrade request → Server
2. Server → 101 Switching Protocols → Client
3. STOMP CONNECT frame
4. Server → CONNECTED frame
5. Client subscribes to channels
6. ... real-time messaging ...
7. DISCONNECT (yoki connection uziladi)
```

---

## 4. Telegram-like Chat — Texnik Topshiriq (TZ)

### Funksionallik

#### MVP (Minimum Viable Product):

**1. Authentication & Authorization**
- User registration/login (JWT)
- WebSocket connectionda JWT orqali autentifikatsiya

**2. Private Chat (User-to-User)**
- Boshqa userga xabar yuborish
- Xabarlar tarixini ko'rish (pagination bilan)
- "Typing..." indikator
- Online/Offline status

**3. Group Chat**
- Guruh yaratish
- Guruhga a'zo qo'shish/chiqarish
- Guruhga xabar yuborish (barcha a'zolarga yetadi)
- Guruh xabarlari tarixini ko'rish

**4. Notification**
- Yangi xabar kelganda notification
- Unread message count

### Entity Diagram

```
┌─────────────┐       ┌──────────────────┐       ┌─────────────┐
│    User      │       │   ChatRoom       │       │   Message    │
├─────────────┤       ├──────────────────┤       ├─────────────┤
│ id           │──┐   │ id               │   ┌──│ id           │
│ username     │  │   │ name             │   │  │ content      │
│ password     │  │   │ type (PRIVATE/   │   │  │ type (TEXT)  │
│ displayName  │  │   │       GROUP)     │   │  │ timestamp    │
│ avatarUrl    │  └──→│ createdAt        │←──┘  │ chatRoomId   │
│ status       │      │ createdBy        │      │ senderId     │
│ lastSeen     │      └──────────────────┘      │ status       │
└─────────────┘              │                  │ (SENT/       │
       │              ┌──────┴───────┐          │  DELIVERED/  │
       │              │  ChatMember  │          │  READ)       │
       └─────────────→├──────────────┤          └─────────────┘
                      │ userId       │
                      │ chatRoomId   │
                      │ role (ADMIN/ │
                      │      MEMBER) │
                      │ joinedAt     │
                      └──────────────┘
```

### API Endpointlar

#### REST API (oddiy CRUD uchun):

```
POST   /api/auth/register        — Registratsiya
POST   /api/auth/login            — Login (JWT qaytaradi)

GET    /api/users/search?q=ali    — User qidirish
GET    /api/users/{id}            — User profili
PUT    /api/users/profile         — Profilni tahrirlash

POST   /api/chats/private         — Private chat boshlash
POST   /api/chats/group           — Guruh yaratish
GET    /api/chats                  — Mening chatlarim ro'yxati
GET    /api/chats/{id}/messages   — Xabar tarixi (pageable)
POST   /api/chats/{id}/members    — Guruhga a'zo qo'shish
DELETE /api/chats/{id}/members/{userId} — A'zoni chiqarish
```

#### WebSocket Endpoints (real-time uchun):

```
Connection:
  ws://localhost:8080/ws?token={JWT}

Subscribe (client tinglab turadi):
  /user/queue/messages          — Private xabarlar
  /user/queue/notifications     — Notificationlar
  /topic/group.{groupId}        — Guruh xabarlari
  /topic/chat.{chatId}.typing   — Typing indikator

Send (client yuboradi):
  /app/chat.sendPrivate         — Private xabar
  /app/chat.sendGroup           — Guruh xabar
  /app/chat.typing              — "yozmoqda..." signal
  /app/chat.markRead            — Xabarni o'qidim
```

---

## 5. Ketma-ketlik — Nimadan boshlaymiz?

### Phase 1: Asos (Foundation) — 1-2 kun
```
1. Spring Boot project yaratish (dependencies)
2. Entity va Repository yozish
3. User registration/login (JWT)
4. Asosiy REST API (chatlar ro'yxati, xabar tarixi)
```

### Phase 2: WebSocket sozlash — 1 kun
```
5. WebSocket + STOMP konfiguratsiya
6. JWT bilan WebSocket autentifikatsiya
7. Oddiy xabar yuborish/qabul qilish (echo test)
```

### Phase 3: Private Chat — 1-2 kun
```
8. Private chat yaratish (REST)
9. Private xabar yuborish (WebSocket)
10. Xabar DB ga saqlash
11. Online/Offline status tracking
12. Typing indicator
```

### Phase 4: Group Chat — 1-2 kun
```
13. Guruh yaratish (REST)
14. A'zo qo'shish/chiqarish (REST)
15. Guruhga xabar yuborish (WebSocket broadcast)
16. Guruhga subscribe/unsubscribe
```

### Phase 5: Polish — 1 kun
```
17. Unread message count
18. Message status (SENT/DELIVERED/READ)
19. Error handling
20. Reconnection logic (client side)
```

---

## 6. Kod yozamiz — Step by Step

### 6.1 Dependencies (build.gradle)

```groovy
dependencies {
    implementation 'org.springframework.boot:spring-boot-starter-websocket'
    implementation 'org.springframework.boot:spring-boot-starter-web'
    implementation 'org.springframework.boot:spring-boot-starter-data-jpa'
    implementation 'org.springframework.boot:spring-boot-starter-security'
    implementation 'org.springframework.boot:spring-boot-starter-validation'

    // JWT
    implementation 'io.jsonwebtoken:jjwt-api:0.12.6'
    runtimeOnly 'io.jsonwebtoken:jjwt-impl:0.12.6'
    runtimeOnly 'io.jsonwebtoken:jjwt-jackson:0.12.6'

    // DB
    runtimeOnly 'org.postgresql:postgresql'

    // Lombok
    compileOnly 'org.projectlombok:lombok'
    annotationProcessor 'org.projectlombok:lombok'
}
```

### 6.2 Entity lar

```java
// ===== User.java =====
@Entity
@Table(name = "users")
@Getter @Setter @NoArgsConstructor
public class User {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(unique = true, nullable = false)
    private String username;

    @Column(nullable = false)
    private String password;

    private String displayName;
    private String avatarUrl;

    @Enumerated(EnumType.STRING)
    private UserStatus status = UserStatus.OFFLINE; // ONLINE, OFFLINE

    private Instant lastSeen;
}
```

```java
// ===== ChatRoom.java =====
@Entity
@Getter @Setter @NoArgsConstructor
public class ChatRoom {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String name; // Guruh uchun nom. Private chatda null bo'lishi mumkin.

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private ChatRoomType type; // PRIVATE, GROUP

    @ManyToOne(fetch = FetchType.LAZY)
    private User createdBy;

    private Instant createdAt = Instant.now();

    @OneToMany(mappedBy = "chatRoom", cascade = CascadeType.ALL)
    private List<ChatMember> members = new ArrayList<>();
}
```

```java
// ===== ChatMember.java =====
@Entity
@Getter @Setter @NoArgsConstructor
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
    private MemberRole role = MemberRole.MEMBER; // ADMIN, MEMBER

    private Instant joinedAt = Instant.now();
}
```

```java
// ===== Message.java =====
@Entity
@Getter @Setter @NoArgsConstructor
public class Message {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 4000)
    private String content;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(nullable = false)
    private User sender;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(nullable = false)
    private ChatRoom chatRoom;

    @Enumerated(EnumType.STRING)
    private MessageStatus status = MessageStatus.SENT; // SENT, DELIVERED, READ

    private Instant timestamp = Instant.now();
}
```

### 6.3 WebSocket Konfiguratsiya

```java
@Configuration
@EnableWebSocketMessageBroker
public class WebSocketConfig implements WebSocketMessageBrokerConfigurer {

    @Override
    public void configureMessageBroker(MessageBrokerRegistry registry) {
        // Server → Client ga yuborish uchun prefixlar
        // /topic — group (broadcast), /queue — private (1-to-1)
        registry.enableSimpleBroker("/topic", "/queue");

        // Client → Server ga yuborish uchun prefix
        // Client /app/chat.send ga yuborsa, @MessageMapping("/chat.send") ishlaydi
        registry.setApplicationDestinationPrefixes("/app");

        // /user/queue/... formatda specific userga yuborish uchun
        registry.setUserDestinationPrefix("/user");
    }

    @Override
    public void registerStompEndpoints(StompEndpointRegistry registry) {
        // Client shu URL ga WebSocket connection ochadi
        registry.addEndpoint("/ws")
                .setAllowedOriginPatterns("*"); // Production da aniq domain yozing!
                // .withSockJS(); // fallback uchun — agar kerak bo'lsa
    }
}
```

> **MUAMMO #1:** `setAllowedOrigins("*")` ishlatmang — u SockJS bilan ishlamaydi. `setAllowedOriginPatterns("*")` ishlating. Production da aniq domainlar ko'rsating.

### 6.4 JWT bilan WebSocket Autentifikatsiya

Bu eng muhim va eng ko'p xato qilinadigan joy!

```java
@Component
@RequiredArgsConstructor
public class WebSocketAuthInterceptor implements ChannelInterceptor {

    private final JwtTokenProvider jwtTokenProvider;
    private final UserService userService;

    @Override
    public Message<?> preSend(Message<?> message, MessageChannel channel) {
        StompHeaderAccessor accessor = MessageHeaderAccessor
                .getAccessor(message, StompHeaderAccessor.class);

        if (accessor != null && StompCommand.CONNECT.equals(accessor.getCommand())) {
            // Token ni header dan olish
            String token = accessor.getFirstNativeHeader("Authorization");

            if (token != null && token.startsWith("Bearer ")) {
                token = token.substring(7);

                if (jwtTokenProvider.validateToken(token)) {
                    String username = jwtTokenProvider.getUsername(token);
                    User user = userService.findByUsername(username);

                    // Principal o'rnatish — keyinchalik @MessageMapping da ishlatamiz
                    UsernamePasswordAuthenticationToken auth =
                        new UsernamePasswordAuthenticationToken(
                            user.getUsername(), null, List.of()
                        );
                    accessor.setUser(auth);
                } else {
                    throw new MessageDeliveryException("Invalid JWT token");
                }
            } else {
                throw new MessageDeliveryException("Missing Authorization header");
            }
        }
        return message;
    }
}
```

```java
// Interceptorni WebSocket config ga qo'shish
@Configuration
@EnableWebSocketMessageBroker
@RequiredArgsConstructor
public class WebSocketConfig implements WebSocketMessageBrokerConfigurer {

    private final WebSocketAuthInterceptor authInterceptor;

    // ... oldingi configlar ...

    @Override
    public void configureClientInboundChannel(ChannelRegistration registration) {
        registration.interceptors(authInterceptor);
    }
}
```

> **MUAMMO #2:** WebSocket handshake paytida HTTP headerlar yuboriladi, lekin STOMP CONNECT frameda alohida headerlar bo'ladi. JWT ni STOMP header orqali yuborish to'g'riroq, chunki ba'zi proxy/load balancer lar WebSocket upgrade requestdagi headerlarni o'chirib yuborishi mumkin.

> **MUAMMO #3:** `accessor.setUser()` qilmasangiz, keyinchalik `convertAndSendToUser()` ishlamaydi! Bu eng ko'p uchraydigan xato.

### 6.5 Online Status Tracking

```java
@Component
@RequiredArgsConstructor
@Slf4j
public class WebSocketEventListener {

    private final UserService userService;
    private final SimpMessagingTemplate messagingTemplate;

    @EventListener
    public void handleConnect(SessionConnectedEvent event) {
        StompHeaderAccessor accessor = StompHeaderAccessor.wrap(event.getMessage());
        String username = getUsername(accessor);

        if (username != null) {
            log.info("User connected: {}", username);
            userService.setUserOnline(username);

            // Barcha friendlarga "online bo'ldi" deb xabar berish
            broadcastStatusChange(username, "ONLINE");
        }
    }

    @EventListener
    public void handleDisconnect(SessionDisconnectEvent event) {
        StompHeaderAccessor accessor = StompHeaderAccessor.wrap(event.getMessage());
        String username = getUsername(accessor);

        if (username != null) {
            log.info("User disconnected: {}", username);
            userService.setUserOffline(username);
            broadcastStatusChange(username, "OFFLINE");
        }
    }

    private void broadcastStatusChange(String username, String status) {
        // User ishtirok etgan barcha chatlarga status o'zgarganini yuborish
        StatusChangeDto dto = new StatusChangeDto(username, status, Instant.now());
        messagingTemplate.convertAndSend("/topic/status", dto);
    }

    private String getUsername(StompHeaderAccessor accessor) {
        Principal principal = accessor.getUser();
        return principal != null ? principal.getName() : null;
    }
}
```

> **MUAMMO #4:** Bir user bir nechta qurilmadan (telefon + kompyuter) ulanishi mumkin. `SessionDisconnect` bitta session uchun chaqiriladi, lekin user hali boshqa sessiondan online bo'lishi mumkin! **Yechim:** Session counterni saqlang:

```java
// SessionRegistry — bir userning barcha sessionlarini kuzatish
@Component
public class WebSocketSessionRegistry {

    // username → Set<sessionId>
    private final ConcurrentHashMap<String, Set<String>> userSessions = new ConcurrentHashMap<>();

    public void addSession(String username, String sessionId) {
        userSessions.computeIfAbsent(username, k -> ConcurrentHashMap.newKeySet())
                     .add(sessionId);
    }

    public void removeSession(String username, String sessionId) {
        Set<String> sessions = userSessions.get(username);
        if (sessions != null) {
            sessions.remove(sessionId);
            if (sessions.isEmpty()) {
                userSessions.remove(username);
            }
        }
    }

    public boolean isUserOnline(String username) {
        Set<String> sessions = userSessions.get(username);
        return sessions != null && !sessions.isEmpty();
    }

    public int getSessionCount(String username) {
        Set<String> sessions = userSessions.get(username);
        return sessions != null ? sessions.size() : 0;
    }
}
```

### 6.6 Chat Controller (WebSocket)

```java
@Controller
@RequiredArgsConstructor
@Slf4j
public class ChatWebSocketController {

    private final ChatService chatService;
    private final SimpMessagingTemplate messagingTemplate;

    // ==========================================
    // PRIVATE CHAT — User to User
    // ==========================================
    @MessageMapping("/chat.sendPrivate")
    public void sendPrivateMessage(
            @Payload PrivateMessageRequest request,
            Principal principal  // JWT dan kelgan user
    ) {
        String senderUsername = principal.getName();

        // 1. Validatsiya
        // 2. DB ga saqlash
        // 3. Qabul qiluvchiga yuborish

        Message savedMessage = chatService.sendPrivateMessage(
            senderUsername,
            request.getRecipientUsername(),
            request.getContent()
        );

        MessageResponse response = MessageResponse.from(savedMessage);

        // Qabul qiluvchiga yuborish
        // convertAndSendToUser ichida /user/queue/messages ga aylanadi
        messagingTemplate.convertAndSendToUser(
            request.getRecipientUsername(),
            "/queue/messages",
            response
        );

        // Yuboruvchiga ham confirmation qaytarish (boshqa qurilmalari uchun)
        messagingTemplate.convertAndSendToUser(
            senderUsername,
            "/queue/messages",
            response
        );
    }

    // ==========================================
    // GROUP CHAT — Group to Users
    // ==========================================
    @MessageMapping("/chat.sendGroup")
    public void sendGroupMessage(
            @Payload GroupMessageRequest request,
            Principal principal
    ) {
        String senderUsername = principal.getName();

        // 1. User bu guruh a'zosi ekanligini tekshirish!
        // 2. DB ga saqlash
        // 3. Guruhga broadcast qilish

        Message savedMessage = chatService.sendGroupMessage(
            senderUsername,
            request.getGroupId(),
            request.getContent()
        );

        MessageResponse response = MessageResponse.from(savedMessage);

        // Guruhning barcha a'zolariga yuborish
        messagingTemplate.convertAndSend(
            "/topic/group." + request.getGroupId(),
            response
        );
    }

    // ==========================================
    // TYPING INDICATOR
    // ==========================================
    @MessageMapping("/chat.typing")
    public void handleTyping(
            @Payload TypingRequest request,
            Principal principal
    ) {
        String username = principal.getName();

        TypingResponse response = new TypingResponse(
            username, request.getChatId(), true
        );

        if (request.getChatType() == ChatRoomType.PRIVATE) {
            messagingTemplate.convertAndSendToUser(
                request.getRecipientUsername(),
                "/queue/typing",
                response
            );
        } else {
            messagingTemplate.convertAndSend(
                "/topic/chat." + request.getChatId() + ".typing",
                response
            );
        }
    }

    // ==========================================
    // MARK AS READ
    // ==========================================
    @MessageMapping("/chat.markRead")
    public void markAsRead(
            @Payload MarkReadRequest request,
            Principal principal
    ) {
        String username = principal.getName();
        chatService.markMessagesAsRead(username, request.getChatId(), request.getLastMessageId());

        // Xabar yuboruvchiga "o'qildi" deb signal berish
        ReadReceiptResponse receipt = new ReadReceiptResponse(
            username, request.getChatId(), request.getLastMessageId(), Instant.now()
        );

        messagingTemplate.convertAndSend(
            "/topic/chat." + request.getChatId() + ".read",
            receipt
        );
    }
}
```

> **MUAMMO #5:** `@MessageMapping` da exception throw qilsangiz, client hech narsa ko'rmaydi — xabar shunchaki yo'qoladi! Maxsus error handler kerak:

```java
@ControllerAdvice
public class WebSocketExceptionHandler {

    @MessageExceptionHandler(Exception.class)
    @SendToUser("/queue/errors") // Faqat shu userga error yuboriladi
    public ErrorResponse handleException(Exception ex, Principal principal) {
        return new ErrorResponse(
            "ERROR",
            ex.getMessage(),
            Instant.now()
        );
    }
}
```

### 6.7 Chat Service

```java
@Service
@RequiredArgsConstructor
@Transactional
public class ChatService {

    private final ChatRoomRepository chatRoomRepository;
    private final ChatMemberRepository chatMemberRepository;
    private final MessageRepository messageRepository;
    private final UserRepository userRepository;

    // ===== PRIVATE CHAT =====

    public Message sendPrivateMessage(String senderUsername, String recipientUsername, String content) {
        User sender = userRepository.findByUsername(senderUsername)
                .orElseThrow(() -> new RuntimeException("Sender not found"));
        User recipient = userRepository.findByUsername(recipientUsername)
                .orElseThrow(() -> new RuntimeException("Recipient not found"));

        // Mavjud private chatni topish yoki yangi yaratish
        ChatRoom chatRoom = findOrCreatePrivateChat(sender, recipient);

        Message message = new Message();
        message.setContent(content);
        message.setSender(sender);
        message.setChatRoom(chatRoom);
        message.setTimestamp(Instant.now());
        message.setStatus(MessageStatus.SENT);

        return messageRepository.save(message);
    }

    /**
     * MUHIM: Ikki user orasida faqat BITTA private chat bo'lishi kerak!
     * Aks holda har safar yangi chat yaratiladi — bu katta xato.
     */
    private ChatRoom findOrCreatePrivateChat(User user1, User user2) {
        // Avval mavjud chatni qidirish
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

        // Ikki a'zoni qo'shish
        addMember(chatRoom, user1, MemberRole.MEMBER);
        addMember(chatRoom, user2, MemberRole.MEMBER);

        return chatRoom;
    }

    // ===== GROUP CHAT =====

    public ChatRoom createGroup(String creatorUsername, String groupName, List<String> memberUsernames) {
        User creator = userRepository.findByUsername(creatorUsername)
                .orElseThrow(() -> new RuntimeException("Creator not found"));

        ChatRoom chatRoom = new ChatRoom();
        chatRoom.setName(groupName);
        chatRoom.setType(ChatRoomType.GROUP);
        chatRoom.setCreatedBy(creator);
        chatRoom = chatRoomRepository.save(chatRoom);

        // Yaratuvchini ADMIN sifatida qo'shish
        addMember(chatRoom, creator, MemberRole.ADMIN);

        // Qolgan a'zolarni qo'shish
        for (String username : memberUsernames) {
            User member = userRepository.findByUsername(username)
                    .orElseThrow(() -> new RuntimeException("User not found: " + username));
            addMember(chatRoom, member, MemberRole.MEMBER);
        }

        return chatRoom;
    }

    public Message sendGroupMessage(String senderUsername, Long groupId, String content) {
        User sender = userRepository.findByUsername(senderUsername)
                .orElseThrow(() -> new RuntimeException("Sender not found"));
        ChatRoom chatRoom = chatRoomRepository.findById(groupId)
                .orElseThrow(() -> new RuntimeException("Group not found"));

        // MUHIM: User bu guruhda borligini tekshirish!
        boolean isMember = chatMemberRepository.existsByUserAndChatRoom(sender, chatRoom);
        if (!isMember) {
            throw new RuntimeException("You are not a member of this group");
        }

        Message message = new Message();
        message.setContent(content);
        message.setSender(sender);
        message.setChatRoom(chatRoom);
        message.setTimestamp(Instant.now());

        return messageRepository.save(message);
    }

    // ===== COMMON =====

    public Page<Message> getChatHistory(Long chatRoomId, Pageable pageable) {
        return messageRepository.findByChatRoomIdOrderByTimestampDesc(chatRoomId, pageable);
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
}
```

### 6.8 Repository (muhim query)

```java
public interface ChatRoomRepository extends JpaRepository<ChatRoom, Long> {

    /**
     * Ikki user orasidagi PRIVATE chatni topish.
     * Bu query muhim — aks holda duplicate chatlar paydo bo'ladi!
     */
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

    /**
     * Userning barcha chatlarini olish (oxirgi xabarga qarab tartiblangan)
     */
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
```

> **MUAMMO #6:** `findPrivateChatBetween` — agar bu query yozilmasa, har safar yangi chat yaratiladi. Buni ko'pchilik unutadi. Natijada bitta user bilan 5-6 ta private chat ochiladi.

### 6.9 DTO lar

```java
// ===== Request DTOs =====

@Getter @Setter
public class PrivateMessageRequest {
    @NotBlank
    private String recipientUsername;
    @NotBlank @Size(max = 4000)
    private String content;
}

@Getter @Setter
public class GroupMessageRequest {
    @NotNull
    private Long groupId;
    @NotBlank @Size(max = 4000)
    private String content;
}

@Getter @Setter
public class TypingRequest {
    private Long chatId;
    private ChatRoomType chatType;
    private String recipientUsername; // private chat uchun
}

@Getter @Setter
public class MarkReadRequest {
    private Long chatId;
    private Long lastMessageId;
}

// ===== Response DTOs =====

@Getter @AllArgsConstructor
public class MessageResponse {
    private Long id;
    private String content;
    private String senderUsername;
    private String senderDisplayName;
    private Long chatRoomId;
    private ChatRoomType chatRoomType;
    private MessageStatus status;
    private Instant timestamp;

    public static MessageResponse from(Message message) {
        return new MessageResponse(
            message.getId(),
            message.getContent(),
            message.getSender().getUsername(),
            message.getSender().getDisplayName(),
            message.getChatRoom().getId(),
            message.getChatRoom().getType(),
            message.getStatus(),
            message.getTimestamp()
        );
    }
}

@Getter @AllArgsConstructor
public class TypingResponse {
    private String username;
    private Long chatId;
    private boolean typing;
}

@Getter @AllArgsConstructor
public class ErrorResponse {
    private String type;
    private String message;
    private Instant timestamp;
}

@Getter @AllArgsConstructor
public class StatusChangeDto {
    private String username;
    private String status;
    private Instant timestamp;
}

@Getter @AllArgsConstructor
public class ReadReceiptResponse {
    private String username;
    private Long chatId;
    private Long lastReadMessageId;
    private Instant readAt;
}
```

### 6.10 Security Config

```java
@Configuration
@EnableWebSecurity
@RequiredArgsConstructor
public class SecurityConfig {

    private final JwtTokenProvider jwtTokenProvider;

    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
        http
            .csrf(csrf -> csrf.disable()) // WebSocket o'zi CSRF himoyasini ta'minlaydi
            .sessionManagement(sm -> sm.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            .authorizeHttpRequests(auth -> auth
                .requestMatchers("/api/auth/**").permitAll()
                .requestMatchers("/ws/**").permitAll() // WebSocket endpoint — auth STOMP levelda
                .anyRequest().authenticated()
            )
            .addFilterBefore(
                new JwtAuthenticationFilter(jwtTokenProvider),
                UsernamePasswordAuthenticationFilter.class
            );

        return http.build();
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }
}
```

> **MUAMMO #7:** `/ws/**` ni `permitAll()` qilish kerak, chunki WebSocket autentifikatsiyasi STOMP levelda (interceptor da) bo'ladi. Agar bu yerda himoyalasangiz, WebSocket handshake ham o'tmaydi.

---

## 7. Muammolar va Yechimlar

### 7.1 Connection uzilishi (Network muammolari)

**Muammo:** User internet yo'qolganda yoki telefon sleep modega o'tganda WebSocket uziladi. Xabarlar yo'qoladi.

**Yechim:**
```java
// Server side — Offline userlar uchun xabarni DB da saqlash
public void sendPrivateMessage(...) {
    Message saved = messageRepository.save(message);

    if (sessionRegistry.isUserOnline(recipientUsername)) {
        // Online — real-time yuborish
        messagingTemplate.convertAndSendToUser(recipientUsername, "/queue/messages", response);
    }
    // Xabar har doim DB da saqlanadi!
    // User online bo'lganda REST API orqali o'qilmagan xabarlarni oladi
}
```

```java
// REST API — User reconnect bo'lganda o'qilmagan xabarlarni olish
@GetMapping("/api/chats/{chatId}/messages/unread")
public List<MessageResponse> getUnreadMessages(
        @PathVariable Long chatId,
        @AuthenticationPrincipal UserDetails user
) {
    return chatService.getUnreadMessages(chatId, user.getUsername());
}
```

### 7.2 Xabarlar tartibi buzilishi

**Muammo:** Network kechikish tufayli xabarlar noto'g'ri tartibda kelishi mumkin.

**Yechim:**
```java
// Har bir xabarga server timestamp berish — client tomondan emas!
message.setTimestamp(Instant.now()); // Server vaqti

// Client side — xabarlarni timestamp bo'yicha tartiblash
// HECH QACHON client vaqtiga ishonmang!
```

### 7.3 Duplicate xabarlar

**Muammo:** Network timeout bo'lganda client xabarni qayta yuboradi. Natijada bitta xabar ikki marta saqlanadi.

**Yechim — Idempotency key:**
```java
@Getter @Setter
public class PrivateMessageRequest {
    private String recipientUsername;
    private String content;
    private String idempotencyKey; // Client yaratadigan UUID
}

@Service
public class ChatService {

    public Message sendPrivateMessage(String sender, String recipient,
                                       String content, String idempotencyKey) {
        // Avval bu key bilan xabar bormi tekshirish
        if (idempotencyKey != null) {
            Optional<Message> existing = messageRepository
                .findByIdempotencyKey(idempotencyKey);
            if (existing.isPresent()) {
                return existing.get(); // Duplicate — mavjud xabarni qaytarish
            }
        }
        // Yangi xabar saqlash...
    }
}
```

### 7.4 Memory leak — Subscription tozalanmaydi

**Muammo:** User disconnect bo'lganda subscription lar tozalanmaydi. Vaqt o'tishi bilan server memory oshadi.

**Yechim:** Spring STOMP avtomatik tozalaydi, lekin custom registry ishlatsangiz:
```java
@EventListener
public void handleDisconnect(SessionDisconnectEvent event) {
    String sessionId = event.getSessionId();
    String username = getUsername(event);

    // Custom registrydan tozalash
    sessionRegistry.removeSession(username, sessionId);

    // Agar boshqa session qolmasa — offline qilish
    if (!sessionRegistry.isUserOnline(username)) {
        userService.setUserOffline(username);
        broadcastStatusChange(username, "OFFLINE");
    }
}
```

### 7.5 Guruh chatda unauthorized access

**Muammo:** User boshqa guruhning topic iga subscribe bo'lishi mumkin (`/topic/group.456`).

**Yechim — Subscription interceptor:**
```java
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

            // /topic/group.{id} ga subscribe bo'lmoqchi bo'lsa
            if (destination != null && destination.startsWith("/topic/group.")) {
                Long groupId = extractGroupId(destination);
                String username = principal.getName();

                User user = userRepository.findByUsername(username).orElseThrow();
                ChatRoom chatRoom = new ChatRoom();
                chatRoom.setId(groupId);

                boolean isMember = chatMemberRepository
                    .existsByUserAndChatRoom(user, chatRoom);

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
        // "/topic/group.123" → 123
        String[] parts = destination.split("\\.");
        return Long.parseLong(parts[parts.length - 1]);
    }
}
```

### 7.6 Xabar hajmi va flood protection

**Muammo:** User juda katta xabar yoki juda tez-tez xabar yuborishi mumkin (spam/DDoS).

**Yechim:**
```java
// application.yml — WebSocket frame hajmini cheklash
spring:
  websocket:
    max-text-message-buffer-size: 8192    # 8KB max
    max-binary-message-buffer-size: 8192

// Rate limiting — oddiy in-memory yechim
@Component
public class RateLimitInterceptor implements ChannelInterceptor {

    // username → oxirgi xabar vaqtlari
    private final ConcurrentHashMap<String, Queue<Instant>> userMessageTimes =
        new ConcurrentHashMap<>();

    private static final int MAX_MESSAGES_PER_SECOND = 5;

    @Override
    public Message<?> preSend(Message<?> message, MessageChannel channel) {
        StompHeaderAccessor accessor = StompHeaderAccessor.wrap(message);

        if (StompCommand.SEND.equals(accessor.getCommand())) {
            String username = accessor.getUser().getName();

            Queue<Instant> times = userMessageTimes
                .computeIfAbsent(username, k -> new ConcurrentLinkedQueue<>());

            Instant now = Instant.now();
            // 1 soniyadan eski recordlarni tozalash
            times.removeIf(t -> t.isBefore(now.minusSeconds(1)));

            if (times.size() >= MAX_MESSAGES_PER_SECOND) {
                throw new MessageDeliveryException("Rate limit exceeded. Max "
                    + MAX_MESSAGES_PER_SECOND + " messages per second.");
            }

            times.add(now);
        }
        return message;
    }
}
```

---

## 8. Best Practices

### 8.1 DTO va Entity ni aralashtirib yubormang

```java
// YOMON — Entity ni to'g'ridan-to'g'ri WebSocket ga yuborish
messagingTemplate.convertAndSend("/topic/group.1", messageEntity);
// Lazy loading exception, circular reference, keraksiz ma'lumotlar

// YAXSHI — DTO ishlatish
messagingTemplate.convertAndSend("/topic/group.1", MessageResponse.from(messageEntity));
```

### 8.2 Har doim server-side validatsiya qiling

```java
// YOMON — client timestamp ga ishonish
message.setTimestamp(request.getTimestamp()); // Client soatni o'zgartirishi mumkin!

// YAXSHI — server timestamp
message.setTimestamp(Instant.now());
```

```java
// YOMON — content ni tekshirmasdan saqlash
message.setContent(request.getContent());

// YAXSHI — tozalash va tekshirish
String content = request.getContent().trim();
if (content.isEmpty() || content.length() > 4000) {
    throw new IllegalArgumentException("Invalid message content");
}
// XSS uchun ham tozalang agar HTML render qilinsa
message.setContent(HtmlUtils.htmlEscape(content));
```

### 8.3 Transactional + WebSocket yuborish

```java
// YOMON — Transaction ichida WebSocket xabar yuborish
@Transactional
public void sendMessage(...) {
    Message saved = messageRepository.save(message);
    messagingTemplate.convertAndSend(...); // DB rollback bo'lsa ham xabar ketadi!
}

// YAXSHI — Transaction tugagandan keyin yuborish
@Transactional
public Message saveMessage(...) {
    return messageRepository.save(message);
}

// Controllerda:
Message saved = chatService.saveMessage(...);
// Transaction commit bo'lgandan keyin yuboramiz
messagingTemplate.convertAndSend("/topic/group." + groupId, MessageResponse.from(saved));
```

Yoki `TransactionalEventListener` ishlatish:
```java
// Event
public record MessageSentEvent(Message message) {}

// Service
@Transactional
public void sendMessage(...) {
    Message saved = messageRepository.save(message);
    applicationEventPublisher.publishEvent(new MessageSentEvent(saved));
}

// Listener — FAQAT transaction muvaffaqiyatli commit bo'lganda ishlaydi
@TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
public void onMessageSent(MessageSentEvent event) {
    messagingTemplate.convertAndSend(...);
}
```

### 8.4 Graceful error handling

```java
// Har bir WebSocket action uchun try-catch
@MessageMapping("/chat.sendPrivate")
public void sendPrivateMessage(@Payload PrivateMessageRequest request, Principal principal) {
    try {
        // ... business logic
    } catch (Exception e) {
        log.error("Error sending private message: {}", e.getMessage(), e);
        messagingTemplate.convertAndSendToUser(
            principal.getName(),
            "/queue/errors",
            new ErrorResponse("SEND_FAILED", e.getMessage(), Instant.now())
        );
    }
}
```

### 8.5 Konfiguratsiya — application.yml

```yaml
spring:
  datasource:
    url: jdbc:postgresql://localhost:5432/chatdb
    username: ${DB_USERNAME}
    password: ${DB_PASSWORD}

  jpa:
    hibernate:
      ddl-auto: validate  # Production da HECH QACHON update/create ishlatmang!
    show-sql: false
    properties:
      hibernate:
        format_sql: true
        default_batch_fetch_size: 20  # N+1 muammosini kamaytirish

  # WebSocket sozlamalari
  websocket:
    max-text-message-buffer-size: 8192
    max-binary-message-buffer-size: 8192

# JWT
jwt:
  secret: ${JWT_SECRET}  # Env variable dan oling, hardcode QILMANG!
  expiration: 86400000     # 24 soat

# Logging
logging:
  level:
    org.springframework.web.socket: DEBUG  # Development da
    org.springframework.messaging: DEBUG   # Development da
```

---

## 9. Production uchun qo'shimcha maslahatlar

### 9.1 Scaling muammosi — External Message Broker

`enableSimpleBroker()` — faqat **bitta server** uchun ishlaydi. Agar 2+ server bo'lsa (load balancer orqasida), xabarlar faqat shu serverdagi userlarga boradi.

**Yechim — RabbitMQ yoki Redis broker:**

```java
@Override
public void configureMessageBroker(MessageBrokerRegistry registry) {
    // Simple broker o'rniga RabbitMQ
    registry.enableStompBrokerRelay("/topic", "/queue")
            .setRelayHost("localhost")
            .setRelayPort(61613)
            .setClientLogin("guest")
            .setClientPasscode("guest");

    registry.setApplicationDestinationPrefixes("/app");
    registry.setUserDestinationPrefix("/user");
}
```

```
Production arxitektura:

┌──────────┐     ┌─────────────────┐     ┌──────────────┐
│ Client 1 │────→│  Server 1       │────→│              │
└──────────┘     └─────────────────┘     │   RabbitMQ   │
                                         │   (broker)   │
┌──────────┐     ┌─────────────────┐     │              │
│ Client 2 │────→│  Server 2       │────→│              │
└──────────┘     └─────────────────┘     └──────────────┘
```

### 9.2 Monitoring

```java
// WebSocket session sonini monitoring qilish
@RestController
@RequestMapping("/api/admin/ws")
public class WebSocketMonitorController {

    @Autowired
    private WebSocketSessionRegistry sessionRegistry;

    @GetMapping("/stats")
    public Map<String, Object> getStats() {
        return Map.of(
            "totalOnlineUsers", sessionRegistry.getOnlineUserCount(),
            "totalSessions", sessionRegistry.getTotalSessionCount()
        );
    }
}
```

### 9.3 Heartbeat

```java
// Server va client bir-birini "tirikmi?" deb tekshirib turadi
@Override
public void configureMessageBroker(MessageBrokerRegistry registry) {
    registry.enableSimpleBroker("/topic", "/queue")
            .setHeartbeatValue(new long[]{10000, 10000});
            // 10 soniyada bir heartbeat (server→client, client→server)
}
```

### 9.4 Xulosa — Telegram-like Chat arxitektura

```
┌─────────────────────────────────────────────────────────┐
│                      CLIENT SIDE                        │
│                                                         │
│  1. Connect: ws://server/ws (JWT header bilan)          │
│  2. Subscribe:                                          │
│     - /user/queue/messages    (private xabarlar)        │
│     - /user/queue/errors      (xatolar)                 │
│     - /user/queue/typing      (typing indicator)        │
│     - /topic/group.{id}       (har bir guruh uchun)     │
│     - /topic/status           (online/offline)          │
│  3. Send:                                               │
│     - /app/chat.sendPrivate   (private xabar)           │
│     - /app/chat.sendGroup     (guruh xabar)             │
│     - /app/chat.typing        (yozmoqda signal)         │
│     - /app/chat.markRead      (o'qidim signal)          │
│  4. REST API (initial data, history, search, etc.)      │
└───────────────────────┬─────────────────────────────────┘
                        │ WebSocket + STOMP
                        ▼
┌─────────────────────────────────────────────────────────┐
│                     SERVER SIDE                          │
│                                                         │
│  ┌─────────────────┐  ┌──────────────────────────────┐  │
│  │  Auth Layer      │  │  WebSocket Layer             │  │
│  │  - JWT Filter    │  │  - STOMP Config              │  │
│  │  - WS Interceptor│  │  - Subscription Interceptor  │  │
│  └─────────────────┘  │  - Rate Limit Interceptor    │  │
│                        │  - Event Listener (connect/  │  │
│  ┌─────────────────┐  │    disconnect)               │  │
│  │  REST API        │  └──────────────────────────────┘  │
│  │  - Auth          │                                    │
│  │  - Chat CRUD     │  ┌──────────────────────────────┐  │
│  │  - History       │  │  Business Logic               │  │
│  │  - User Search   │  │  - ChatService               │  │
│  └─────────────────┘  │  - UserService               │  │
│                        │  - SessionRegistry           │  │
│                        └──────────────────────────────┘  │
│                                                         │
│  ┌──────────────────────────────────────────────────┐   │
│  │  Data Layer                                       │   │
│  │  - PostgreSQL (messages, users, chatrooms)        │   │
│  │  - Redis (session registry, rate limiting) [opt]  │   │
│  └──────────────────────────────────────────────────┘   │
└─────────────────────────────────────────────────────────┘
```

---

## Eslatma

Bu material dars o'tish uchun tayorlangan. Har bir bo'limni ketma-ket o'ting:
1. **Nazariya** (1-3 bo'limlar) — WebSocket va STOMP nimdaligini tushuntiring
2. **TZ ko'rish** (4-bo'lim) — Nima qurishni rejalashtiramiz
3. **Kod yozish** (5-6 bo'limlar) — Birga yozamiz
4. **Muammolar** (7-bo'lim) — "Real dunyo"da nima bo'ladi
5. **Best practices** (8-bo'lim) — Professional darajadagi yondashuv
6. **Production** (9-bo'lim) — Scaling va monitoring

Muvaffaqiyat!
