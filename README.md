# Files Manager

Web app for compressing video files with an FFmpeg-backed API and a Next.js interface.

## Stack

- `apps/web`: Next.js 16, React 19, TypeScript, Tailwind CSS, Playwright.
- `apps/api`: Spring Boot 4 WebFlux, Java 25, hexagonal architecture, FFmpeg adapter.
- `docker-compose.yml`: local runtime with native FFmpeg inside the API container.

## Run Locally

```powershell
docker compose up --build
```

Then open:

- Web: http://localhost:3000
- API health: http://localhost:18080/actuator/health

The API container still listens on port `8080` internally, but Docker publishes it on host port `18080` by default to avoid common local conflicts. Override with `API_HOST_PORT=8080` only if that port is free, and keep `NEXT_PUBLIC_API_BASE_URL` pointed at the same host URL.

## API

- `POST /api/videos/compressions`: multipart `file` and optional `profile` (`high`, `balanced`, `smaller`).
- `GET /api/videos/compressions/{id}`: job state.
- `GET /api/videos/compressions/{id}/events`: server-sent progress stream.
- `GET /api/videos/compressions/{id}/download`: compressed MP4 download.
- `DELETE /api/videos/compressions/{id}`: cancel/delete job files.

## Profiles

- `high`: H.264/AAC MP4, CRF 18, `slow`, 192k audio.
- `balanced`: H.264/AAC MP4, CRF 21, `slow`, 160k audio.
- `smaller`: H.264/AAC MP4, CRF 24, `medium`, 128k audio.

## Host Notes

PowerShell on this machine blocks `npm.ps1`, so use `npm.cmd` for frontend commands:

```powershell
npm.cmd install --prefix apps/web
npm.cmd run build --prefix apps/web
```

Maven and FFmpeg do not need to be installed on Windows for the Docker workflow.

## Verification

```powershell
npm.cmd audit --prefix apps/web --audit-level=moderate
npm.cmd run lint --prefix apps/web
npm.cmd run build --prefix apps/web
npm.cmd run test:e2e --prefix apps/web
& 'C:\Program Files\JetBrains\IntelliJ IDEA 2026.1.1\plugins\maven\lib\maven3\bin\mvn.cmd' package -f apps/api/pom.xml
```

When Docker can reach Docker Hub, run the end-to-end smoke:

```powershell
.\scripts\smoke.ps1
```
