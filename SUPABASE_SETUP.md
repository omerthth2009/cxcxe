# Supabase Storage Setup Guide for Wesal (وصال) — Free Plan

> **Permanent Supabase Configuration (GitHub Single Source of Truth):**
> - **Project Reference:** `fdljfaohfwlqdcroxpen` (tracked in `supabase/config.toml`)
> - **Project URL:** `https://fdljfaohfwlqdcroxpen.supabase.co` (tracked in `backend-config.properties`)
> - **Required Server-Side Edge Function Secrets (`media-gate`):** `FIREBASE_PROJECT_ID=wesal-ff549`, `FIRESTORE_DATABASE_ID=(default)`
> - Never create another Supabase project, replace `fdljfaohfwlqdcroxpen`, overwrite production secrets with guesses, or commit `SUPABASE_SERVICE_ROLE_KEY`.

Wesal uses **Firebase Authentication** and **Cloud Firestore** for user identity, contacts, chat metadata, and security rules, and **Supabase Storage (Free plan)** for media files (voice messages up to 2 minutes, chat images/videos/documents, image/video stories, and profile avatars).

All media buckets are locked behind a Supabase Edge Function (`media-gate`) that:
1. Verifies the caller's **Firebase Auth ID Token** using Google's public JWKS.
2. Verifies **Cloud Firestore permissions** (conversation `participantIds`, admin/send permissions, and story audience rules) using the caller's Firebase ID token.
3. Mints short-lived **signed upload/download URLs** using `SUPABASE_SERVICE_ROLE_KEY` strictly on the server—never inside the Android app.

---

## 1. Create a Free Supabase Project (No Payment Card Required)
1. Go to [https://supabase.com](https://supabase.com) and sign in / create a free account.
2. Click **New Project**, choose the **Free** plan, pick a region near your users, and create the project.
3. Once provisioned, open **Project Settings -> API** and copy:
   - **Project URL** (`https://<your-project-ref>.supabase.co`)
   - **anon / public** key (`eyJ...`)
   > ⚠️ Never copy `service_role` into Android `.env`, `BuildConfig`, or client source code.

---

## 2. Create Storage Buckets & Zero-Trust RLS Policies
1. Open **SQL Editor** in your Supabase Dashboard.
2. Paste and run the contents of `/supabase/storage_setup.sql`.
3. Verify under **Storage -> Buckets** that these 4 buckets exist:
   - `wesal-voice` (Private, 10 MB limit)
   - `wesal-chat-media` (Private, 30 MB limit)
   - `wesal-statuses` (Private, 30 MB limit)
   - `wesal-avatars` (Public read-only, 5 MB limit; writes gated)

---

## 3. Deploy the `media-gate` Edge Function (Free Plan)
You can deploy via the Supabase CLI (recommended) or the Supabase Dashboard **Edge Functions** UI.

### Option A — Supabase CLI
```bash
npm install -g supabase
supabase login
supabase link --project-ref <your-project-ref>

# Optional overrides (already defaulted to this project):
supabase secrets set \
  FIREBASE_PROJECT_ID=wesal-ff549 \
  FIRESTORE_DATABASE_ID="(default)"

supabase functions deploy media-gate --no-verify-jwt
```
*(Supabase automatically injects `SUPABASE_URL` and `SUPABASE_SERVICE_ROLE_KEY` into Edge Functions. `--no-verify-jwt` is safe and recommended because `media-gate` verifies the Firebase ID Token via `X-Firebase-Auth` directly against Google's public JWKS.)*

### Option B — Supabase Dashboard UI (No CLI needed)
1. In Supabase Dashboard, go to **Edge Functions -> Create a new function** and name it `media-gate`.
2. Copy the contents of `/supabase/functions/media-gate/index.ts` into the editor, turn off **Verify JWT** in function settings (since verification uses Firebase Auth tokens), and click **Deploy**.

---

## 4. Configure Tracked Android Client Config (Single Authoritative Source)
Tracked non-secret client configuration lives strictly in `/backend-config.properties`:
- `SUPABASE_URL` = `https://fdljfaohfwlqdcroxpen.supabase.co`
- `SUPABASE_ANON_KEY` = `sb_publishable_HtPkF9lBmXfhqV1LhQH4cw_JLu61cFq`

Do **NOT** duplicate or override `SUPABASE_URL` or `SUPABASE_ANON_KEY` in `.env`, `local.properties`, or AI Studio Secrets—Gradle `validateBackendConfig` rejects conflicting client overrides so clean GitHub imports stay pinned to `fdljfaohfwlqdcroxpen`. Never store `SUPABASE_SERVICE_ROLE_KEY` on the client.

Verify clean-import consistency at any time without creating new projects:
```bash
gradle verifyCleanImport
```
