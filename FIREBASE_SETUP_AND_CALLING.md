# Wesal (وصال) — Firebase Architecture, Calling & Deployment Guide

## 1. Provisioned Runtime Backend
This project connects to Firebase Authentication (Google Sign-In via Jetpack Credential Manager) and Cloud Firestore Enterprise using named database ID `ai-studio-android-cxcxe-b9fa23f3-501b-40a4-8271-984af508e453` (configured in `app/src/main/res/values/firebase_applet_config.xml`).

> **Environment Note:** The AI Studio integration sandbox provisions Firestore Enterprise, Google Sign-In authentication, and Firestore Security Rules deployment (`DeployRules`). Firebase Cloud Storage, FCM server push triggers, and Cloud Functions runtime hosting are not provisioned inside the sandbox container, so:
> - Compressed avatars, story photos/videos, thumbnails, voice notes, and small attachments run live today through validated Firestore documents (`MediaCompressor` + `firestore.rules`).
> - Real-time notifications work live via Firestore listeners + Android `NotificationCompat` channels (`WesalNotificationHelper`) + the in-app Notifications Center.
> - Production-ready `/storage.rules`, `/functions/index.js`, and `/firestore.indexes.json` are included in the repository root for standard Firebase CLI deployment.

## 2. Firestore Data Model
- `/users/{userId}` (`PrivateUser`): Private account metadata, email, `photoBase64`, pinned/archived/muted chat lists, `blockedUserIds`, `customFolders`, privacy settings (`lastSeenPrivacy`, `profilePhotoPrivacy`, `storyPrivacyDefault`, `readReceiptsEnabled`), and `wallpaperPreset`.
  - `/users/{userId}/backups/{backupId}`: Cloud backup snapshots.
  - `/users/{userId}/sessions/{sessionId}`: Active device sessions.
  - `/users/{userId}/bookmarks/{bookmarkId}`: Starred/bookmarked messages (owner-only read/create/delete).
  - `/users/{userId}/notifications/{notificationId}`: Owner-scoped notification log & read markers (owner-only read/create/update `read`/delete).
- `/directory/{userId}` (`DirectoryUser`): Public searchable non-PII directory with privacy-filtered `showOnlineStatus`, `showPhoto`, and `photoBase64`.
- `/chats/{chatId}` (`Chat`) & `/chats/{chatId}/messages/{messageId}` (`Message`): Direct 1:1, Group, and Channel conversations with unread counters, pinning, typing indicators, polls, reactions, replies, editing, and soft deletion.
- `/invites/{inviteCode}` (`ChatInvite`): Direct invite-code lookup (get-only, list disabled).
- `/statuses/{statusId}` (`StatusItem`): Photo and video stories with privacy modes (`EVERYONE`, `CONTACTS`, `EXCLUDE`, `CUSTOM`), viewer lists, reactions, archival, and 24-hour `expiresAt`.
- `/calls/{callId}` (`CallRecord`) & `/calls/{callId}/iceCandidates/{candidateId}`: WebRTC SDP Offer/Answer and ICE signaling with automatic 45s caller missed-call timeout.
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
