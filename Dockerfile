# ---------- Build (Java + Angular) ----------
FROM eclipse-temurin:17-jdk AS build
WORKDIR /workspace
COPY backend/mvnw backend/pom.xml backend/
COPY backend/.mvn backend/.mvn
RUN cd backend && chmod +x mvnw && ./mvnw -B -q dependency:go-offline
COPY frontend/package.json frontend/package-lock.json frontend/
COPY frontend frontend
COPY backend/src backend/src
# Maven installe Node, construit Angular dans target/classes/static/app, puis empaquette le tout
RUN cd backend && ./mvnw -B -q package -DskipTests

# ---------- Run ----------
FROM eclipse-temurin:17-jre
WORKDIR /app
RUN useradd --system --uid 1001 app
# pg_dump / pg_restore (sauvegardes) : client PostgreSQL 17, capable de sauvegarder une base 17 ou plus ancienne
RUN apt-get update \
 && apt-get install -y --no-install-recommends ca-certificates curl gnupg postgresql-common \
 && /usr/share/postgresql-common/pgdg/apt.postgresql.org.sh -y \
 && apt-get install -y --no-install-recommends postgresql-client-17 \
 && apt-get purge -y gnupg && apt-get autoremove -y && rm -rf /var/lib/apt/lists/*
COPY --from=build /workspace/backend/target/*.jar app.jar
# Photos envoyées et sauvegardes : monter un volume persistant sur /data
RUN mkdir -p /data/uploads /data/sauvegardes && chown -R app /data
USER app
ENV PORT=8080 \
    COOKIE_SECURE=true \
    UPLOADS_DIR=/data/uploads \
    SAUVEGARDE_DOSSIER=/data/sauvegardes \
    PG_DUMP=/usr/lib/postgresql/17/bin/pg_dump \
    JAVA_OPTS="-XX:MaxRAMPercentage=75"
EXPOSE 8080
ENTRYPOINT ["sh", "-c", "exec java $JAVA_OPTS -jar app.jar"]
