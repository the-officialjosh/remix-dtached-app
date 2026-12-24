# Local tournament browser test

Run this against a disposable local PostgreSQL database. Each run adds a published tournament and registrations. The test uses the staging fixtures, Chrome, Java 25, Node 22 and Docker. It blocks external browser requests and simulates the payment provider handoff. Leave mail and provider credentials disabled.

## 1. Start a fresh local API

From the repository root, in a shell without production credentials, run the following commands. The database lives only as long as this test container.

```sh
export SPRING_DATASOURCE_PASSWORD="$(openssl rand -hex 24)"
export JWT_SECRET="$(openssl rand -hex 48)"
export SPRING_DATASOURCE_USERNAME=dtached
export SPRING_DATASOURCE_URL=jdbc:postgresql://127.0.0.1:55486/dtached_test
export SPRING_PROFILES_ACTIVE=staging MAIL_ENABLED=false
export SERVER_ADDRESS=127.0.0.1 SERVER_PORT=18081
export FRONTEND_URL=http://127.0.0.1:5199 APP_CORS_ALLOWED_ORIGINS=http://127.0.0.1:5199
docker run --rm -d --name dtached-browser-test -p 127.0.0.1:55486:5432 \
  -e POSTGRES_DB=dtached_test -e POSTGRES_USER=dtached \
  -e POSTGRES_PASSWORD="$SPRING_DATASOURCE_PASSWORD" postgres:16-alpine
until docker exec dtached-browser-test pg_isready -U dtached -d dtached_test; do
  docker inspect dtached-browser-test >/dev/null || exit 1
  sleep 1
done
cd backend
./mvnw spring-boot:run
```

## 2. Serve the web build

From a second terminal at the repository root, run the following commands.

```sh
cd frontend
npm ci
VITE_API_URL=http://127.0.0.1:18081 npm run build
npm run preview -- --host 127.0.0.1 --port 5199 --strictPort
```

## 3. Exercise the browser flow

Once both servers are ready, run these commands from a third terminal at the repository root. Use the password from the repository's staging seed only.

```sh
curl --fail http://127.0.0.1:18081/actuator/health
export E2E_PASSWORD="$(sed -n 's/^-- All seeded user passwords: //p' backend/src/main/resources/db/migration-staging/R__staging_seed_data.sql)"
cd frontend
E2E_WEB_URL=http://127.0.0.1:5199 E2E_API_URL=http://127.0.0.1:18081 npm run test:e2e
```

The admin creates and publishes an event. Its division and package are created through the local admin API. A coach selects the event division, assigns players, reopens and saves the roster, then starts a simulated checkout. A player signs in at phone width and declares interest. The test also checks login request counts, runtime errors and the saved event division.

Stop both foreground servers with Ctrl+C. Remove the disposable database with `docker stop dtached-browser-test`.
