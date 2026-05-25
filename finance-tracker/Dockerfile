# =============================================================================
# TUTORIAL: Multi-Stage Dockerfile
# =============================================================================
# A Dockerfile defines HOW to build a Docker image — a self-contained,
# portable snapshot of everything needed to run the application.
#
# WHY MULTI-STAGE?
#   Building needs: Maven + JDK (~500MB)
#   Running needs:  JRE only (~200MB)
#
#   Without multi-stage: the final image includes Maven, JDK, source code,
#   and the .m2 dependency cache — unnecessarily large (~800MB+).
#
#   With multi-stage:
#     Stage 1 (builder) → has Maven + JDK → compiles code → produces JAR
#     Stage 2 (runtime) → has JRE only   → copies JAR    → runs it
#   The final image contains ONLY what Stage 2 puts in it (~250MB).
#
# LAYER CACHING:
#   Each instruction (FROM, RUN, COPY) creates a new layer.
#   If a layer's inputs haven't changed, Docker reuses the cached layer.
#
#   THE TRICK: Copy pom.xml FIRST and download dependencies separately.
#   Dependencies change rarely; source code changes constantly.
#   Result: if only source changes, the slow dependency download is cached.
#   A full rebuild takes ~3 min; a source-only rebuild takes ~30 seconds.
#
# NON-ROOT USER:
#   Containers run as root by default — a security risk.
#   If the container is compromised, the attacker has root in the container.
#   Running as a non-root "appuser" limits the blast radius.
# =============================================================================

# ── Stage 1: Build ────────────────────────────────────────────────────────────
# "AS builder" names this stage so Stage 2 can copy from it
FROM maven:3.9.6-eclipse-temurin-21 AS builder

WORKDIR /app

# LAYER CACHING TRICK:
# 1. Copy only pom.xml first
COPY pom.xml .
# 2. Download all dependencies (slow — ~2 min first time, then cached)
RUN mvn dependency:go-offline -B
# (-B = batch mode: no interactive prompts, required in Docker)

# 3. Now copy source code (this layer is invalidated on every source change,
#    but the dependency layer above is still cached)
COPY src ./src

# 4. Compile and package — produces target/*.jar
# -DskipTests: tests run in CI pipeline, not during image build
RUN mvn clean package -DskipTests -B


# ── Stage 2: Runtime ─────────────────────────────────────────────────────────
# eclipse-temurin:21-jre-alpine — JRE only (no compiler), Alpine Linux (minimal ~5MB base)
FROM eclipse-temurin:21-jre-alpine

WORKDIR /app

# Create a non-root user and group for security
RUN addgroup -S appgroup && adduser -S appuser -G appgroup

# Switch to non-root user BEFORE copying the JAR
# Anything copied after USER runs as appuser, not root
USER appuser

# Copy ONLY the compiled JAR from the builder stage
# Everything else (Maven, JDK, source code, .m2 cache) stays in Stage 1
COPY --from=builder /app/target/*.jar app.jar

# EXPOSE is documentation — it doesn't actually publish the port
# Use -p 8080:8080 in docker run, or the ports: mapping in docker-compose.yml
EXPOSE 8080

# The command that runs when the container starts
# Using exec form ["java", ...] not shell form "java ..." for proper signal handling
# (SIGTERM from Docker reaches the JVM directly — enables graceful shutdown)
ENTRYPOINT ["java", "-jar", "app.jar"]
