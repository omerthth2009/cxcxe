# Wesal (وصال) — Firebase Architecture, Messaging & Deployment Guide

## 1. Provisioned Runtime Backend
This project (`gen-lang-client-0475217599`) connects to Firebase Authentication (Google Sign-In via Jetpack Credential Manager), Cloud Firestore Enterprise using named database ID `ai-studio-android-cxcxe-70c4eed2-af11-4fbd-8326-f7e2d305332a` (configured in `app/src/main/res/values/firebase_applet_config.xml`), Firebase Storage (`gen-lang-client-0475217599.firebasestorage.app`), and Firebase Cloud Messaging (`WesalMessagingService`).

> **Environment & Storage Notes:**
> - Voice messages up to 120 seconds record to `.m4a` and upload to Firebase Storage at `voice_messages/{conversationId}/{messageId}.m4a` via durable WorkManager retries (`MessageOutboxWorker`), storing metadata and `mediaUrl` in Firestore (inline audio Base64 in Firestore is strictly disabled).
> - Text Status stories (`TEXT`) operate end-to-end via Firestore (`statuses/{statusId}`) with backend-enforced `audienceUids` privacy (`CONTACTS` default, `CUSTOM`, `EXCLUDE`, `EVERYONE`); photo/video attachments, image/video story creation, and voice/video calling UI workflows are temporarily disabled while keeping their architecture intact for a future phase.
> - FCM push notifications suppress foreground banners when the user is already viewing the target conversation (`WesalNotificationHelper.activeChatId`).
> - Production `/storage.rules`, `/functions/index.js`, and `/firestore.indexes.json` are included at the repository root for Firebase CLI deployment.

## 2. Firestore Data Model
- `/users/{userId}` (`PrivateUser`): Private account metadata, email, `photoBase64`, pinned/archived/muted chat lists, `blockedUserIds`, `customFolders`, privacy settings (`lastSeenPrivacy`, `profilePhotoPrivacy`, `storyPrivacyDefault`, `readReceiptsEnabled`), `fcmToken`, and `wallpaperPreset`.
  - `/users/{userId}/contacts/{contactUid}` (`ContactRecord`): Accepted mutual contacts unlocked without phone numbers.
  - `/users/{userId}/outboxMessages/{outboxId}` (`OutboxMessage`): Durable queued messages & pending voice uploads for WorkManager retries.
  - `/users/{userId}/backups/{backupId}`: Cloud backup snapshots.
  - `/users/{userId}/sessions/{sessionId}`: Active device sessions.
  - `/users/{userId}/bookmarks/{bookmarkId}`: Starred/bookmarked messages (owner-only read/create/delete).
  - `/users/{userId}/notifications/{notificationId}`: Owner-scoped notification log & read markers (owner-only read/create/update `read`/delete).
- `/contact_requests/{pairId}` (`ContactRequest`): Username/directory contact requests (`PENDING`, `ACCEPTED`, `REJECTED`, `CANCELLED`).
- `/directory/{userId}` (`DirectoryUser`): Public searchable non-PII directory with privacy-filtered `showOnlineStatus`, `showPhoto`, and `photoBase64`.
- `/chats/{chatId}` (`Chat`) & `/chats/{chatId}/messages/{messageId}` (`Message`): Direct 1:1, Group, and Channel conversations with delivery/read ticks (`deliveredTo`, `readBy`), unread counters, pinning, typing indicators, polls, reactions, replies, editing, and soft deletion.
- `/invites/{inviteCode}` (`ChatInvite`): Direct invite-code lookup (get-only, list disabled).
- `/statuses/{statusId}` (`StatusItem`): Text (active) and Photo/Video (temporarily paused creation) stories with privacy modes (`CONTACTS`, `EVERYONE`, `EXCLUDE`, `CUSTOM`), `audienceUids`, viewer lists, reactions, archival, and 24-hour `expiresAt`.
- `/calls/{callId}` (`CallRecord`) & `/calls/{callId}/iceCandidates/{candidateId}`: WebRTC SDP Offer/Answer and ICE signaling architecture (currently paused in UI).
- `/reports/{reportId}` (`UserReport`): Authenticated abuse/safety reports.

## 3. Deploying Rules, Indexes, Storage & Functions via Firebase CLI
```bash
# 1. Deploy Firestore rules & composite indexes
firebase deploy --only firestore:rules,firestore:indexes

# 2. Deploy Storage rules (when Firebase Storage bucket is enabled)
firebase deploy --only storage

# 3. Deploy Cloud Functions (Blaze plan required)
cd functions && npm install && cd ..
firebase deploy --only functions
```

## 4. Running Local Security Rules Tests
```bash
firebase emulators:exec --only firestore "node --test firestore.test.js"
```
