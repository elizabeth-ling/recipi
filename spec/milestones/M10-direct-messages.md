# M10 — Real-time direct messages (core)

## Goal
Mutual followers can open a 1:1 conversation and exchange text messages in real time over WebSockets (STOMP), with persistence, idempotent sends, history, and correct delivery across two API instances via Redis pub/sub.

## In scope
- Migration `V8__messaging.sql`.
- REST: `GET /api/conversations`, `POST /api/conversations`, `GET /api/conversations/{id}`, `GET /api/conversations/{id}/messages`.
- WebSocket config per `03-api-contract.md`: `/ws` endpoint, allowed origin, heartbeats, `StompAuthInterceptor` (JWT on CONNECT, reject ext tokens), subscription guard (`/user/queue/*` only), 64 KB frame limit, `SessionLimiter` (5 per user, tracked in Redis set `ws:sessions:{userId}` with session ids and a 24 h TTL, cleaned on disconnect), 24 h max session lifetime (scheduled sweep closes older sessions).
- `/app/chat.send` (TEXT only in this milestone; RECIPE_CARD in M11), `/user/queue/messages`, `/user/queue/acks`, `/user/queue/errors`.
- Send pipeline: validate → authorise (participant + mutual follow, re-checked every send) → idempotency on `(sender_id, client_message_id)` → insert message + update `conversations.last_message_id/at` in one transaction → ack to sender → publish `MESSAGE` to `chat:events` → every instance delivers to local sessions of recipients (both participants; sender's other tabs get it too).
- `ChatEventPublisher` / `ChatEventSubscriber` (Spring Data Redis `RedisMessageListenerContainer`), envelope per contract, `DISCONNECT_USER` handling; logout publishes `DISCONNECT_USER`.
- Rate limits `chat-send`, `conversation-create`.
- Metrics `recipi.ws.sessions`, `recipi.chat.messages`, `recipi.chat.persist_to_publish`, `recipi.chat.relay.lag`.
- Instance id: env `INSTANCE_ID` (default hostname), added to CONNECTED frame header `server: recipi/<INSTANCE_ID>` and to logs.
- Web:
  - `lib/ws`: singleton `@stomp/stompjs` client created after login, JWT in CONNECT headers, auto-reconnect with backoff and fresh token, subscriptions re-established on reconnect, **catch-up on reconnect** (refetch messages for the open conversation and the conversation list).
  - `/messages`: inbox list (avatar, name, last message preview, relative time, bold when unread — unread logic arrives in M11, so bold is off for now).
  - `/messages/[conversationId]`: message list (newest at bottom, load older on scroll-up with `before`), composer (Enter sends, Shift+Enter newline, 4000 limit), optimistic message with `clientMessageId` shown as "Sending…" until ack; failed acks show "Not sent — Retry".
  - Profile **Message** button enabled when `canMessage` → `POST /api/conversations` → navigate.
  - Composer disabled with explanation when `canSend` is false (no longer mutual).
  - UI per `09-ui-ux.md` §5 "Messages": inbox rows are `ListRow`s with `j`/`k` ("bold" = `font-medium`), flat bubbles, status captions, new messages enter with `fadeRise` (no stagger).

## Out of scope
Typing indicators, read receipts, recipe cards, unread counts (M11). Group chats. Message edit/delete.

## Files to create / change
```
backend/src/main/resources/db/migration/V8__messaging.sql
backend/src/main/java/com/recipi/config/WebSocketConfig.java
backend/src/main/java/com/recipi/chat/{Conversation,ConversationParticipant,ConversationRepository,Message,MessageRepository,ConversationService,ConversationController,ChatService,ChatStompController,StompAuthInterceptor,SubscriptionGuard,SessionLimiter,SessionLifetimeSweeper,ChatEvent,ChatEventPublisher,ChatEventSubscriber,ChatDelivery,InstanceInfo}.java
backend/src/main/java/com/recipi/auth/AuthService.java (logout → DISCONNECT_USER)
backend/src/test/java/com/recipi/support/StompTestClient.java (WebSocketStompClient wrapper with blocking queues per destination)
backend/src/test/java/com/recipi/chat/{ConversationIT,ChatSendIT,ChatAuthorizationIT,ChatIdempotencyIT,StompAuthIT,SessionLimitIT,CrossInstanceDeliveryIT}.java
web/src/lib/ws/{stompClient.ts,useChatSocket.ts,events.ts}
web/src/app/(app)/messages/page.tsx, messages/[conversationId]/page.tsx
web/src/features/messages/{ConversationList,ConversationView,MessageList,MessageBubble,Composer,useConversation,useSendMessage}.tsx
e2e/tests/messages.spec.ts
```

`CrossInstanceDeliveryIT`: starts a **second** Spring application context in the same JVM (`new SpringApplicationBuilder(RecipiApplication.class).properties("server.port=0", "management.server.port=0", "INSTANCE_ID=api-2", …same container URLs…).run()`), connects user A to instance 1 and user B to instance 2, and asserts B receives A's message and vice versa.

## Acceptance criteria
- [ ] `POST /api/conversations` creates once and returns the same conversation thereafter (200); non-mutual → 403 `MUTUAL_FOLLOW_REQUIRED`; self → 400.
- [ ] CONNECT without/with invalid/with expired JWT or with an ext token → ERROR frame `UNAUTHENTICATED`; 6th concurrent session → `TOO_MANY_SESSIONS`.
- [ ] SUBSCRIBE to `/topic/anything` or another user's queue → rejected.
- [ ] A sends to B: A gets an ack with the persisted message; B (subscribed) receives a MESSAGE frame within 1 s in tests; the message is in history via REST.
- [ ] Re-sending the same `clientMessageId` returns the original ack and B receives nothing new.
- [ ] After B unfollows A, A's next send gets an ERROR ack `MUTUAL_FOLLOW_REQUIRED`; history still readable by both.
- [ ] Non-participant SEND to a conversation id → ERROR ack `NOT_FOUND`; REST history → 404.
- [ ] 31st message within 10 s → ERROR ack `RATE_LIMITED`.
- [ ] Cross-instance delivery works in both directions (`CrossInstanceDeliveryIT`).
- [ ] Logout closes the user's WebSocket sessions on all instances.
- [ ] Web: two browser contexts (A and B) chat in real time; killing and restoring B's network (Playwright `context.setOffline`) then sending from A → B shows the message after reconnect via catch-up.

## Tests required
- Integration: all `*IT` files listed above.
- Web unit: optimistic send reconciliation by `clientMessageId`; reconnect re-subscribes and triggers catch-up.
- E2E `messages.spec.ts`: mutual follow via API → A opens conversation from B's profile → real-time exchange both ways → offline/online catch-up.

## Definition of done
- [ ] All acceptance criteria covered by named tests.
- [ ] Full suite green locally and in CI.
- [ ] `docker compose --profile app --profile scale up` runs two API instances behind nginx with WebSocket upgrade (`infra/nginx-ws-lb.conf`), and a manual two-browser chat across instances works (note instance ids from the CONNECTED header in the PR).
