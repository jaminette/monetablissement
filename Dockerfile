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
COPY --from=build /workspace/backend/target/*.jar app.jar
# Photos envoyées (élèves, enseignants) : monter un volume persistant sur /data
RUN mkdir -p /data/uploads && chown -R app /data
USER app
ENV PORT=8080 \
    COOKIE_SECURE=true \
    UPLOADS_DIR=/data/uploads \
    JAVA_OPTS="-XX:MaxRAMPercentage=75"
EXPOSE 8080
ENTRYPOINT ["sh", "-c", "exec java $JAVA_OPTS -jar app.jar"]
