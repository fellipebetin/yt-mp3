# ── Stage 1: Build da aplicação ───────────────────────────────────────────────
FROM maven:3.9-eclipse-temurin-21 AS builder

WORKDIR /app

# Copia apenas o pom.xml primeiro para aproveitar cache de dependências
COPY pom.xml .
RUN mvn dependency:go-offline -q

# Copia o código-fonte e compila
COPY src ./src
RUN mvn package -DskipTests -q

# ── Stage 2: Runtime enxuto ────────────────────────────────────────────────────
FROM eclipse-temurin:21-jre-alpine

WORKDIR /app

# Instala ffmpeg e dependências básicas
RUN apk add --no-cache \
    ffmpeg \
    python3 \
    curl \
    ca-certificates \
    nodejs \
    npm


# Instala o yt-dlp diretamente do repositório oficial
RUN curl -L https://github.com/yt-dlp/yt-dlp/releases/latest/download/yt-dlp \
        -o /usr/local/bin/yt-dlp \
    && chmod +x /usr/local/bin/yt-dlp \
    && npm install -g js-signal

# Verifica as instalações
RUN ffmpeg -version | head -1 \
    && yt-dlp --version

# Copia o JAR gerado no stage de build
COPY --from=builder /app/target/*.jar app.jar

# Porta exposta
EXPOSE 8080

# Diretório padrão para downloads dentro do container
RUN mkdir -p /downloads
VOLUME ["/downloads"]

ENTRYPOINT ["java", "-jar", "app.jar"]