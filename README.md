 <div align="center">

# 🌍 Voyager

### **Plan less. Explore more.**

An AI-powered, **map-first travel platform** that transforms destinations into intelligent, interactive journeys.

<p>
  <img src="https://img.shields.io/badge/Spring_Boot-3.5-6DB33F?style=for-the-badge&logo=springboot&logoColor=white"/>
  <img src="https://img.shields.io/badge/React-19-61DAFB?style=for-the-badge&logo=react&logoColor=black"/>
  <img src="https://img.shields.io/badge/TypeScript-3178C6?style=for-the-badge&logo=typescript&logoColor=white"/>
  <img src="https://img.shields.io/badge/PostgreSQL-4169E1?style=for-the-badge&logo=postgresql&logoColor=white"/>
  <img src="https://img.shields.io/badge/Gemini-AI-8E75FF?style=for-the-badge"/>
</p>

---

### 🚀 Live

https://voyager-expedition.vercel.app/

</div>

---

# 📸 Preview

## Landing Page

<p align="center">
<img width="1917" height="1086" alt="image" src="https://github.com/user-attachments/assets/5d0ff934-cc7f-4394-8b68-f83f58d4c5e1" />
</p>

---

## Interactive Map

<p align="center">
<img width="1919" height="1098" alt="Screenshot 2026-08-16 131228" src="https://github.com/user-attachments/assets/6fb0e90b-64c3-4fd0-955a-fbc7b97da2a5" />
</p>

---

## Dashboard

<p align="center">
<img width="1919" height="1097" alt="Screenshot 2026-08-16 131239" src="https://github.com/user-attachments/assets/3f54c06a-5245-4e2c-9189-bd3731879e7c" />
</p>

---

# ✨ What is Voyager?

Planning a trip today is frustrating.

You open Google Maps.

Then a travel blog.

Then Reddit.

Then weather.

Then another tab for restaurants.

Then Notes.

Then back to Maps.

Voyager brings all of this into one intelligent workspace.

Simply enter a destination and Voyager generates a personalized journey that you can visualize, modify, and explore directly on an interactive map.

---

# 🚀 Features

## 🗺️ Map-First Experience

Unlike traditional itinerary planners, Voyager is built around the map.

Every activity, route, and recommendation is visualized geographically.

---

## 🤖 AI Itinerary Generation

Generate complete multi-day travel plans within seconds.

- Personalized schedules
- Smart activity ordering
- Estimated duration
- Budget estimation

---

## 🌤 Weather Integration

Integrated weather forecasts help travelers make smarter decisions throughout the trip.

---

## 📍 Route Visualization

Every day is displayed as an interactive route.

- Connected paths
- Activity markers
- Timeline synchronization

---

## 💬 AI Trip Editing

Modify your itinerary using natural language.

Examples:

> Replace today's lunch with something local.

> Reduce walking distance.

> Add more cultural places.

---

## 🔐 Authentication

- JWT Authentication
- Protected APIs
- Secure Sessions

---

# 🏗 Architecture

```text
                     React + TypeScript
                             │
          TanStack Query + Zustand + Axios
                             │
                             ▼
                  Spring Boot REST API
                             │
      ┌────────────┬─────────────┬────────────┐
      ▼            ▼             ▼
 Gemini API   Google Maps API   Weather API
                             │
                             ▼
                        PostgreSQL
```

---

# 🛠 Tech Stack

| Frontend | Backend | APIs |
|-----------|----------|------|
| React | Spring Boot | Gemini |
| TypeScript | Spring Security | Google Maps |
| Vite | JWT | OpenWeather |
| Zustand | PostgreSQL | |
| TanStack Query | Maven | |

---

# 📂 Project Structure

```text
Voyager

├── Backend
│
│   ├── controller
│   ├── service
│   ├── repository
│   ├── security
│   ├── config
│   └── dto
│
├── Frontend
│
│   ├── components
│   ├── hooks
│   ├── pages
│   ├── services
│   ├── store
│   └── assets
│
└── README.md
```

---

# ⚙️ Installation

Clone the repository:

```bash
git clone https://github.com/gaurang2456/Voyager.git

cd Voyager
```

Backend:

```bash
cd Backend

./mvnw spring-boot:run
```

Frontend:

```bash
cd Frontend

npm install

npm run dev
```

Docker Compose (PostgreSQL + Backend):

```bash
cp .env.example .env
# Edit .env and fill in your local database credentials, JWT_SECRET, and API keys
docker compose up --build
```

### Photo Storage (Local Dev vs Production)

- **Local development**: Uploaded trip photos are stored outside public/static web directories at `PHOTO_STORAGE_DIR` (defaults to `./data/trip-photos` in `Backend/src/main/resources/application.properties` when run directly on the host), served only through authenticated owner-checked API endpoints (`/api/trips/{tripId}/photos/{photoId}/file`), and limited to 5 MB (`PNG`, `JPEG`, `WEBP`, `GIF` verified by file bytes).
- **Docker Compose**: `docker-compose.yml` forwards `PHOTO_STORAGE_DIR` (defaulting to `/app/data/trip-photos`) and mounts the persistent `trip-photos-data` volume at that exact path alongside `postgres-data`.
- **Production deployment**: Ephemeral container disks lose local files on redeploy/restart and do not share storage across replicas. Keep `PHOTO_STORAGE_DIR` backed by a persistent volume for single-instance deployments, or replace local disk storage in `TripPhotoService` with private object storage (e.g., S3 or GCS) with signed or backend-proxied owner-authorized reads.

### Database Migrations & Profiles

- **Schema migrations (Flyway)**: Schema changes are versioned in `Backend/src/main/resources/db/migration/` (`V1__initial_schema.sql` and `V2__add_trip_photo_storage_columns.sql`), and Hibernate enforces `spring.jpa.hibernate.ddl-auto=validate` instead of `update`.
- **Existing deployments (do not blindly baseline)**: `spring.flyway.baseline-on-migrate` defaults to `false` (`${FLYWAY_BASELINE_ON_MIGRATE:false}`) with `spring.flyway.baseline-version=1` so an existing non-empty database is not silently baselined on startup without verification. Before running the first migration against an existing Neon database:
  1. **Verify V1 compatibility first**: Inspect the existing Neon tables and columns and confirm they match `Backend/src/main/resources/db/migration/V1__initial_schema.sql` (reconcile any manual schema drift before baselining, otherwise `ddl-auto=validate` will reject startup).
  2. **Back up Neon**: Create a Neon branch/snapshot or run `pg_dump` before applying schema changes.
  3. **Baseline and migrate to V2**: Temporarily set `FLYWAY_BASELINE_ON_MIGRATE=true` for the first migration startup (or run Flyway `baseline` manually at version `1`), which baselines at `V1` and applies `V2__add_trip_photo_storage_columns.sql` (adding nullable `trip_photos.storage_key` and `trip_photos.content_type` while preserving existing URL-only photo rows), then unset/reset `FLYWAY_BASELINE_ON_MIGRATE=false`.
- **Profiles**: Base `application.properties` disables SQL logging and Spring Security `TRACE` logging by default. `docker-compose.yml` activates `SPRING_PROFILES_ACTIVE=prod` (`application-prod.properties`). For local SQL and security debug logs, activate `SPRING_PROFILES_ACTIVE=dev` (`application-dev.properties`).

### Render + Neon Production Deployment

- **Persistent Disk & Photo Storage**: Render ignores `docker-compose.yml` volumes. Attach a single-instance **Render Persistent Disk** mounted at `/var/data/trip-photos` and set `PHOTO_STORAGE_DIR=/var/data/trip-photos` in Render's Environment Variables so uploads persist across restarts. (Persistent disks do not support multi-instance horizontal scaling; use private S3/GCS storage before scaling beyond 1 instance.)
- **Required Render Environment Variables**:
  - `SPRING_PROFILES_ACTIVE=prod`
  - `PHOTO_STORAGE_DIR=/var/data/trip-photos`
  - `DB_URL=jdbc:postgresql://<neon-direct-host>:5432/<db>?sslmode=require` (use Neon's **direct** endpoint without `-pooler`, or set `SPRING_FLYWAY_URL` to the direct endpoint, because Flyway relies on PostgreSQL session advisory locks)
  - `DB_USERNAME`, `DB_PASSWORD`, `JWT_SECRET` (32+ chars), `GEMINI_API_KEY`, `WEATHER_API_KEY`, `GOOGLE_PLACES_API_KEY`
- **Port handling**: `application.properties` configures `server.port=${PORT:8080}`, so Spring Boot binds automatically to Render's injected `PORT` while still defaulting to `8080` locally and in Docker Compose.

---

# 🔑 Environment Variables

Docker Compose PostgreSQL:

```env
POSTGRES_DB=voyager
POSTGRES_USER=postgres
POSTGRES_PASSWORD=
```

Backend:

```env
DB_URL=
DB_USERNAME=
DB_PASSWORD=
JWT_SECRET=
JWT_EXPIRATION=3600000
GEMINI_API_KEY=
WEATHER_API_KEY=
GOOGLE_PLACES_API_KEY=
PHOTO_STORAGE_DIR=/app/data/trip-photos
SPRING_PROFILES_ACTIVE=prod
```

Frontend:

```env
VITE_API_BASE_URL=http://localhost:8080
VITE_API_URL= # Optional fallback alias if VITE_API_BASE_URL is not set
VITE_CARTO_API_KEY= # Optional; falls back to OpenStreetMap tiles when omitted
```

---

# 💡 Why Voyager?

Most travel planners produce a static list of places.

Voyager is built around one simple idea:

> **The map is the experience.**

Instead of planning in disconnected apps, travelers can generate, visualize, and refine their journey inside one intelligent workspace.

---

# 🤝 Contributing

Contributions are welcome! Please read these resources before getting started:

- **Contributing Guide**: [CONTRIBUTING.md](CONTRIBUTING.md)
- **Code of Conduct**: [CODE_OF_CONDUCT.md](CODE_OF_CONDUCT.md)
- **Security Policy**: [SECURITY.md](SECURITY.md) (report vulnerabilities privately rather than in public issues)
- **Issues**: [Report a bug or request a feature](https://github.com/gaurang2456/Voyager/issues/new/choose)
- **Pull Requests**: [Submit a pull request](https://github.com/gaurang2456/Voyager/pulls) against `main` following our [PR template](.github/PULL_REQUEST_TEMPLATE.md)

---

# 📄 License

This project is licensed under the **Apache License 2.0** — see the [LICENSE](LICENSE) file for details.

---

<div align="center">

### ⭐ If you found Voyager interesting, consider giving the repository a star.

Built with Spring Boot, React and a questionable number of iterations over a single route color.

</div>
