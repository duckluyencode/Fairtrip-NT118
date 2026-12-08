# TripFair

An Android app that recommends places to visit and generates travel itineraries within a budget and a time limit, with fair cost splitting for group trips.

**Status:** in development (student project for NT118). The backend runs on a shared team server; there is no public release yet.

## Features

- **Place discovery**: search, suggestions while typing and places nearby, from Google Places (New)
- **Budget-aware itineraries**: routes that fit the budget and time, including zero-budget trips
- **Cost transparency**: per-stop cost, running total and remaining budget, with every price labeled by its source (estimated prices carry a `~`)
- **Lodging**: three real hotels that fit the budget (cheapest, balanced, nearest), or "arrange my own"
- **Group trips**: invite members, vote on places, keep each member within their own budget, track expenses and settle up
- **Photo search**: recognize a landmark from a photo (Cloud Vision) and open its place
- **SOS**: open the phone's messaging app with your location ready to send to saved emergency contacts
- **Web admin**: statistics and management of users, trips and published prices (runs locally)

The budget covers tickets, food and lodging; transport is not included yet.

## Tech stack

| Layer | Technologies |
| --- | --- |
| Android | Kotlin, Jetpack Compose (Material 3), Navigation 3, Google Maps SDK (maps-compose), Retrofit/OkHttp, DataStore |
| Backend | NestJS 12 (Node.js 24), Prisma 7, JWT, Docker |
| Web admin | React Admin, Vite, TypeScript |
| Database | MySQL 8.4 (Amazon RDS) |
| Infrastructure | AWS EC2 (Caddy for HTTPS), RDS, ECR, SSM Parameter Store, GitHub Actions |
| External APIs | Google Places API (New), Routes API, Cloud Vision API, Maps SDK for Android |

## Repository layout

```
.github/   CI for the backend, Android and the web admin
admin/     Web admin (React Admin), run locally
android/   Android app (Kotlin, Jetpack Compose)
backend/   API server (NestJS, TypeScript)
docs/      Project documents: overview, database, algorithm, roadmap
```

## Getting started

### Android (`android/`)

1. Open `android/` in Android Studio. Command-line Gradle needs `JAVA_HOME` set to JDK 17 or newer (for example the `jbr` folder of Android Studio).
2. Optional: add `MAPS_API_KEY=...` to `android/local.properties` (a key for Maps SDK for Android, restricted to `com.tripfair.app` and your signing SHA-1, shown by `./gradlew :app:signingReport`). Without it the app still runs and shows a placeholder instead of the map.
3. The app calls the shared team server over HTTPS by default. To use another server, add `tripfair.apiBaseUrl=https://.../api/v1/` to `local.properties`.

| Command (in `android/`) | What it does |
| --- | --- |
| `./gradlew assembleDebug` | Build the debug APK |
| `./gradlew installDebug` | Install it on a connected device or emulator |
| `./gradlew testDebugUnitTest` | Unit tests (JUnit 4) |
| `./gradlew lint` | Android Lint |

### Backend (`backend/`)

The team does not run the backend or MySQL on personal machines: changes go through a branch and a pull request, CI checks them, and they are deployed to the shared server after merging into `main`. Running locally is for reproducing a bug.

1. `npm install`
2. Copy `.env.example` to `.env` and fill it in (database password, `JWT_SECRET`, optional `GOOGLE_MAPS_API_KEY`, SMTP settings). Never commit `.env`.
3. `docker compose up -d` starts MySQL 8.4; `npm run start:dev` starts the API at http://localhost:3000 (Swagger docs at `/docs`).

| Command (in `backend/`) | What it does |
| --- | --- |
| `npm run lint` | oxlint |
| `npm run build` | Build to `dist/` |
| `npm test` | Unit tests (Vitest), no database needed |
| `npm run test:e2e` | End-to-end tests against the `tripfair_test` database |
| `npm run db:generate` | Regenerate the Prisma client |
| `npm run bench:planner` | Compare the planner variants (see [docs/algorithm.md](docs/algorithm.md)) |

The API lives under `/api/v1`. Errors have the shape `{ statusCode, code, message, details? }`, where `code` is stable for the app to handle.

### Web admin (`admin/`)

`npm install`, then `npm run dev` (http://localhost:5173). Vite forwards `/api` to the shared server (`VITE_API_TARGET`). Sign in with an app account whose role is `ADMIN`. `npm run build` and `npm run lint` are checked by CI.

## Group itinerary planning

Group planning is a variant of the Team Orienteering Problem with per-member budget fairness, which is NP-hard. The planner chooses and orders places so that the trip fits the time limit, no member exceeds their own budget, and satisfaction is spread as evenly as possible. It works in three stages:

1. **Greedy construction** by value-to-cost ratio, with free places ranked first
2. **Local search** with 2-opt within each day and 1-swap of places
3. **Fairness check** so that no member exceeds their budget, then raising the satisfaction of the least satisfied member

The evaluation compares plain greedy, the full pipeline and the exact optimum on small instances (exhaustive search in TypeScript), measuring total satisfaction, budget deviation, Jain's fairness index and runtime. Results are in [docs/algorithm.md](docs/algorithm.md).

## Documents

- [Project overview](docs/project-overview.md)
- [Roadmap and progress](docs/roadmap.md)
- [Database design](docs/database.md)
- [Planning algorithm](docs/algorithm.md)
- [Backend guide](docs/backend-guide.md)
- [Google Cloud keys](docs/google-cloud.md)
- [Privacy policy](docs/privacy-policy.md)
