# WeightWin 🏆

A buffet restaurant game where customers guess the weight of their food to win a free meal. When someone wins, every TV in the restaurant shows a fullscreen celebration simultaneously.

---

## Architecture

```
WeightWin/
├── web/       React + Vite + Tailwind  (TV Display + Admin Panel)
├── mobile/    Expo (React Native)      (Cashier App + Android Widget)
└── supabase/  Schema SQL               (PostgreSQL + Realtime + Storage)
```

**Backend:** Supabase only — no self-hosted server.  
**Win events:** TV displays connect directly to the POS WebSocket server. Supabase is used for ad playlists, screens, winner log, and settings.

---

## 1. Supabase Setup

### 1.1 Create a project
Go to [supabase.com](https://supabase.com), create a new project, and note your **Project URL** and **anon public key**.

### 1.2 Run the schema
In your Supabase project → **SQL Editor** → **New query**, paste and run the contents of [`supabase/schema.sql`](./supabase/schema.sql).

### 1.3 Create the storage bucket
1. Go to **Storage** → **New bucket**
2. Name: `ad-images`
3. Toggle **Public** ON
4. Click **Save**

### 1.4 Add storage policies
In **Storage** → `ad-images` → **Policies**, create three policies:

| Name | Operation | Roles | Definition |
|------|-----------|-------|------------|
| Public read | SELECT | (all) | `bucket_id = 'ad-images'` |
| Auth upload | INSERT | authenticated | `bucket_id = 'ad-images'` |
| Auth delete | DELETE | authenticated | `bucket_id = 'ad-images'` |

### 1.5 Create the admin user
In **Authentication** → **Users** → **Invite user** (or **Add user**), create one email/password user for the admin panel.

---

## 2. Web App (TV Display + Admin)

### Setup

```bash
cd web
cp .env.example .env
# Fill in VITE_SUPABASE_URL and VITE_SUPABASE_ANON_KEY
npm install
npm run dev
```

### Routes

| URL | Description |
|-----|-------------|
| `/display?screen=screen_1` | Fullscreen TV display for a screen |
| `/admin` | Admin panel (requires login) |
| `/login` | Admin login |

### How it works

**TV Display (`/tv/<code>`)**  
- Reads the screen code from the URL param
- Fetches the screen's playlist from Supabase
- Loops through ad images as a fullscreen slideshow
- Connects to the POS WebSocket server (`VITE_POS_WS_URL`)
- On receiving the configured event (`VITE_POS_WS_EVENT`): pauses ads, shows celebration overlay with confetti
- After countdown: dismisses overlay, resumes slideshow

**Admin Panel (`/admin`)**  
- **Screens** — add/delete screens, copy each screen's display URL
- **Playlists** — per-screen image upload, duration control, drag-to-reorder
- **Winner Log** — full history table
- **Settings** — set the default tolerance (synced to Supabase, read by cashier app)

### Deploy to Vercel

```bash
# Install Vercel CLI
npm i -g vercel

cd web
vercel

# Set environment variables in Vercel dashboard:
# VITE_SUPABASE_URL
# VITE_SUPABASE_ANON_KEY
```

For the TV displays to work correctly with client-side routing, add a `vercel.json`:

```json
{
  "rewrites": [{ "source": "/(.*)", "destination": "/" }]
}
```

Or run this from the `web/` directory:

```bash
echo '{"rewrites":[{"source":"/(.*)","destination":"/"}]}' > vercel.json
vercel --prod
```

---

## 3. Mobile App (Cashier — Expo)

### Prerequisites

- Node.js 18+
- [Expo CLI](https://docs.expo.dev/more/expo-cli/): `npm install -g expo-cli`
- [EAS CLI](https://docs.expo.dev/build/setup/): `npm install -g eas-cli` (required for Android builds with the widget)
- Android device or emulator (widget is Android-only)

### Setup

```bash
cd mobile
cp .env.example .env
# Fill in EXPO_PUBLIC_SUPABASE_URL and EXPO_PUBLIC_SUPABASE_ANON_KEY
npm install
```

### Add app icon assets

The following image files are required before building (Expo will error without them):

| File | Size | Purpose |
|------|------|---------|
| `assets/icon.png` | 1024×1024 | App icon |
| `assets/splash.png` | 1284×2778 | Splash screen |
| `assets/adaptive-icon.png` | 1024×1024 | Android adaptive icon |

You can use any PNG. For development, copy the same image to all three paths.

### Run (Expo Go — no widget)

```bash
cd mobile
npm start
# Then press 'a' for Android emulator or scan QR with Expo Go
```

> **Note:** The Android home screen widget requires a custom dev build (see below). Everything else works in Expo Go.

### Build with widget support (EAS)

The `react-native-android-widget` package uses native Android code and cannot run in Expo Go.

```bash
cd mobile
eas login
eas build:configure   # Creates eas.json

# Development build (installs on device, supports fast refresh)
eas build --platform android --profile development

# Preview APK (shareable, no dev tools)
eas build --platform android --profile preview
```

### Cashier screen features

- Customer name, guessed weight, actual weight inputs
- Tolerance slider (±1–100g), pre-filled from admin Settings
- Live diff display: shows ±Xg and WIN / MISS status as you type
- **CHECK WEIGHT** button — turns gold "🏆 CONFIRM WIN!" when the guess is within tolerance
- On confirm: broadcasts `win` event to all TV displays AND inserts record into `winners` table
- Result card animates in after each check

### Android widget

Long-press your home screen → Widgets → WeightWin. The widget shows a **"TRIGGER WIN"** button that opens the app directly when tapped.

---

## 4. Win Event Flow

```
POS system sends WebSocket message to all connected TV displays
  └─► message: { event: "<VITE_POS_WS_EVENT>", guessed_weight, duration, ... }

Cashier taps "CONFIRM WIN" in the mobile app
  └─► inserts row into winners table (Supabase)

Each TV display (connected to VITE_POS_WS_URL)
  └─► receives message, checks event name matches VITE_POS_WS_EVENT
  └─► pause ad slideshow
  └─► show CelebrationOverlay (confetti + guessed weight + "YOUR FOOD IS FREE!")
  └─► countdown bar
  └─► dismiss overlay, resume slideshow
```

The WebSocket connection auto-reconnects every 3 seconds if dropped.

---

## 5. Environment Variables

### web/.env
```
VITE_SUPABASE_URL=https://your-project-ref.supabase.co
VITE_SUPABASE_ANON_KEY=eyJhbGci...
VITE_POS_WS_URL=ws://[IP:PORT]
VITE_POS_WS_EVENT=[event name]
```

### mobile/.env
```
EXPO_PUBLIC_SUPABASE_URL=https://your-project-ref.supabase.co
EXPO_PUBLIC_SUPABASE_ANON_KEY=eyJhbGci...
```

---

## 6. Tech Stack

| Layer | Tech |
|-------|------|
| TV Display + Admin | React 18, Vite, Tailwind CSS, react-router-dom |
| Drag & drop | @dnd-kit/core + @dnd-kit/sortable |
| Confetti | canvas-confetti |
| Cashier app | Expo 51, React Native 0.74 |
| Android widget | react-native-android-widget |
| Backend | Supabase (PostgreSQL + Realtime + Storage) |
| Auth | Supabase Auth (admin only) |
| Fonts | Black Han Sans (headings), DM Sans (body) — Google Fonts |

---

## 7. Troubleshooting

**TV display shows "Screen not found"**  
Make sure the `screen_code` in the URL exactly matches what's in the `screens` table (case-sensitive).

**Win event not showing on TV**  
- Confirm `VITE_POS_WS_URL` points to the correct POS WebSocket server (IP and port)
- Confirm `VITE_POS_WS_EVENT` matches exactly the event name the POS system sends
- Check the browser console for WebSocket connection errors
- The TV display auto-reconnects every 3 seconds if the connection drops

**Image uploads fail**  
- Confirm the `ad-images` bucket exists and is set to Public
- Check the INSERT storage policy is applied for `authenticated` role
- Make sure you're signed into the admin panel before uploading

**Widget not appearing on Android**  
The widget requires a custom Expo dev build via EAS — it will not appear in Expo Go. Run `eas build --platform android --profile development` and install the resulting APK.
