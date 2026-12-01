# M11 — Typing indicators, read receipts, recipe cards, unread counts

## Goal
Messaging feels alive: you see when the other person is typing and when they've read your message, you can share a recipe into a conversation as a rich card, and the nav shows how many conversations have unread messages.

## In scope
- `/app/chat.typing` → `/user/queue/typing` (not persisted; server-side throttle 1/s per user per conversation, dropped silently; only delivered to the other participant).
- `/app/chat.read` → updates `conversation_participants.last_read_message_id = GREATEST(current, given)` and `last_read_at`; publishes `READ` to the other participant only if the value advanced.
- `RECIPE_CARD` messages via `/app/chat.send` with `recipeId` (+ optional body). `Message.recipe` populated with `RecipeCard` including `senderScore` (sender's current score or null).
- `Conversation.unread`, `Conversation.otherLastReadMessageId`, `GET /api/conversations/unread-count`.
- Web:
  - Typing: composer emits `typing:true` at most every 3 s while the input changes, `typing:false` on clear/send/5 s idle/unmount; conversation header shows "typing…" (hidden after 6 s without refresh, on `typing:false`, or on a message from them).
  - Read receipts: while a conversation is open **and the tab is visible** (`document.visibilityState`), send `chat.read` for the newest message on open and on each new incoming message. Under the sender's last message that the other user has read, show "Seen" (only on the most recent such message).
  - Unread: nav **Messages** item shows a badge with `unread-count`; incremented locally on incoming MESSAGE events for conversations not currently open, refetched on reconnect and window focus. Inbox rows bold when `unread`.
  - **Share recipe:** "Send" button on recipe detail page and on COOKED/SAVED `PostCard`s → modal listing mutual followers (search filter) → optional note → sends RECIPE_CARD (creating the conversation if needed) → toast "Sent to @sam" with link.
  - UI per `09-ui-ux.md` §5 "Messages": "typing…" is a static italic caption that fades in/out (no looping dots); the unread badge is an inverted grey chip (not yellow); the share modal uses `ui/dialog` with `ListRow`s; the "Sent to @sam" toast's link is a plain link action; a card's note renders as a `Quote`.
  - `RecipeCardMessage` bubble: image, title, domain, sender's score badge if present, click → `/recipes/[id]`; "Recipe unavailable" if `recipe` is null.

## Out of scope
Online presence ("active now"), push notifications, typing in the inbox list.

## Files to create / change
```
backend/src/main/java/com/recipi/chat/{ChatService,ChatStompController,TypingThrottle,ReadReceiptService,ConversationService}.java
backend/src/main/java/com/recipi/chat/dto/{TypingCommand,ReadCommand,RecipeCardDto}.java
backend/src/test/java/com/recipi/chat/{TypingIT,ReadReceiptIT,RecipeCardMessageIT,UnreadCountIT}.java
web/src/features/messages/{TypingIndicator,SeenMarker,RecipeCardMessage,ShareRecipeModal,useTyping,useReadReceipts,useUnreadCount}.tsx
web/src/components/AppShell.tsx (badge)
web/src/features/recipes/RecipeDetail.tsx, web/src/components/PostCard.tsx (Send button)
e2e/tests/messages-extras.spec.ts
```

## Acceptance criteria
- [ ] Typing frames reach only the other participant, are never stored, and > 1/s are dropped (count delivered frames in test).
- [ ] Read receipt for a message in another conversation is ignored; read pointer never moves backwards; READ event emitted only when it advances; delivered across instances.
- [ ] `unread` true when the last message is from the other user and newer than my read pointer; `unread-count` matches across 3 conversations in various states.
- [ ] RECIPE_CARD without `recipeId` or with an unknown id → ERROR ack `VALIDATION_FAILED`/`NOT_FOUND`; valid card includes `senderScore` when the sender has made it.
- [ ] Deleting the recipe (test-only repository delete) leaves the message with `recipe: null`.
- [ ] Web: B typing shows "typing…" for A and disappears after B stops; A sees "Seen" after B opens the conversation; background tab (hidden) does not send read receipts; unread badge increments and clears on open.
- [ ] Web: sharing a recipe from a post sends a card that B can click through to the recipe.

## Tests required
- Integration: `TypingIT`, `ReadReceiptIT` (incl. cross-instance), `RecipeCardMessageIT`, `UnreadCountIT`.
- Web unit: `useTyping` throttle/idle timers with fake timers; `useReadReceipts` respects visibility; unread badge reducer.
- E2E `messages-extras.spec.ts`: typing indicator, Seen, unread badge, share recipe card.

## Definition of done
- [ ] All acceptance criteria covered by named tests.
- [ ] Full suite green locally and in CI.
