---
# YT → MP3 Converter

Conversor de YouTube para MP3 usando **Java 25 + Spring Boot 3.4** no backend e **yt-dlp** para download/conversão.

---


## Pré-requisitos

Se você for rodar usando **Docker Compose** (recomendado), não precisa instalar nada além do Docker e Docker Compose:

| Ferramenta        | Versão mínima | Instalação |
|-------------------|--------------|------------|
| Docker            | 20+          | [docker.com](https://www.docker.com/get-started/) |
| Docker Compose    | 2+           | Incluso no Docker Desktop |

Todas as dependências (Java, Maven, yt-dlp, ffmpeg, etc) já estão no container.

---

### Para rodar localmente (avançado/opcional)

Se quiser rodar sem Docker, instale manualmente:

| Ferramenta | Versão mínima | Instalação |
|---|---|---|
| Java | 25 | [adoptium.net](https://adoptium.net/) |
| Maven | 3.9+ | `brew install maven` / `apt install maven` |
| yt-dlp | última | `pip install yt-dlp` |
| ffmpeg | 6+ | `brew install ffmpeg` / `apt install ffmpeg` |

```bash
java --version        # deve mostrar 25
yt-dlp --version
ffmpeg -version
```

---


## Como rodar

### Usando Docker Compose (recomendado)

```bash
# 1. Clonar o projeto
cd yt-mp3

# 2. Subir o serviço
docker compose up -d --build

# 3. Acesse em:
# http://localhost:8080
```

> O container já inclui todas as dependências (Java, yt-dlp, ffmpeg, etc).

#### Volumes e arquivos importantes

- O diretório `$HOME` do host é montado em `/host` no container (permite salvar arquivos fora do container).
- O arquivo `cookies.txt` é montado em `/app/cookies.txt` e é necessário para baixar playlists privadas ou do YouTube Music.

#### Variáveis de ambiente

- `SPRING_PROFILES_ACTIVE=docker` (define perfil de configuração Docker)
- `HOST_HOME=$HOME` (passa o diretório home do host para o container)

#### Parar o serviço

```bash
docker compose down
```

### Rodando localmente (sem Docker)

```bash
# 1. Clonar / extrair o projeto
cd yt-mp3

# 2. Compilar e iniciar o servidor
mvn spring-boot:run

# 3. Abrir no navegador
# http://localhost:8080
```

## Como configurar o arquivo cookies.txt para YouTube Music

Para baixar playlists do YouTube Music (ou playlists privadas), é necessário autenticar como usuário real. O yt-dlp utiliza o arquivo `cookies.txt` exportado do seu navegador para simular o login.

### Passo-a-passo para obter o cookies.txt

1. **Instale a extensão "Get cookies.txt"** no seu navegador (Chrome ou Firefox):
  - [Chrome Web Store](https://chrome.google.com/webstore/detail/get-cookiestxt/)
  - [Firefox Add-ons](https://addons.mozilla.org/pt-BR/firefox/addon/cookies-txt/)

2. **Acesse [music.youtube.com](https://music.youtube.com) e faça login** com sua conta Google.

3. **Exporte os cookies:**
  - Clique no ícone da extensão e exporte os cookies para o domínio `music.youtube.com`.
  - Salve o arquivo como `cookies.txt` na raiz do projeto.

4. **(Opcional) Teste o download autenticado:**
  - Baixe uma playlist privada ou do YouTube Music para garantir que a autenticação está funcionando.

#### Dicas

- Sempre que trocar de conta ou se o download falhar por "login required", repita o processo de exportação.
- O arquivo `cookies.txt` **não deve ser compartilhado** — ele dá acesso à sua conta Google.
- O volume do Docker permite que o yt-dlp atualize o cookies.txt automaticamente, mantendo a sessão ativa.

## Estrutura do projeto

```
yt-mp3/
├── pom.xml
└── src/main/
    ├── java/com/ytmp3/
    │   ├── YtMp3Application.java          ← Entry point
    │   ├── controller/
    │   │   └── ConverterController.java   ← REST endpoints
    │   ├── service/
    │   │   └── YtDlpService.java          ← Lógica yt-dlp
    │   └── dto/
    │       ├── ConversionRequest.java
    │       ├── ConversionResponse.java
    │       └── VideoInfoResponse.java
    └── resources/
        ├── application.properties
        └── static/
            └── index.html                 ← Interface Web
```

---

## Endpoints da API

### `GET /api/info?url=<youtube_url>`
Retorna metadados do vídeo (título, duração, thumbnail, canal).

**Resposta:**
```json
{
  "success": true,
  "title": "Nome da música",
  "duration": "3:45",
  "thumbnail": "https://...",
  "channel": "Nome do canal"
}
```

---


### `GET /api/playlist?url=<playlist_url>`
Retorna as faixas de uma playlist (YouTube ou YouTube Music).

**Resposta:**
```json
{
  "success": true,
  "title": "Nome da playlist",
  "channel": "Nome do canal",
  "trackCount": 2,
  "tracks": [
    {
      "title": "Música 1",
      "url": "https://music.youtube.com/watch?v=...",
      "duration": "3:45"
    },
    {
      "title": "Música 2",
      "url": "https://music.youtube.com/watch?v=...",
      "duration": "4:12"
    }
  ]
}
```

---

### `POST /api/convert`
Baixa e converte um vídeo único para MP3.

**Body:**
```json
{
  "url": "https://www.youtube.com/watch?v=...",
  "fileName": "minha-musica",
  "outputPath": "/home/usuario/Musicas"
}
```

**Resposta:**
```json
{
  "success": true,
  "message": "Conversão concluída com sucesso!",
  "filePath": "/home/usuario/Musicas/minha-musica.mp3",
  "fileSizeBytes": 8421376
}
```

---

### `POST /api/convert/batch`
Converte várias faixas de uma playlist para MP3 de uma vez.

**Body:**
```json
{
  "tracks": [
    {
      "title": "Música 1",
      "url": "https://music.youtube.com/watch?v=..."
    },
    {
      "title": "Música 2",
      "url": "https://music.youtube.com/watch?v=..."
    }
  ],
  "outputPath": "/home/usuario/Musicas"
}
```

**Resposta:**
```json
{
  "total": 2,
  "success": 2,
  "failed": 0,
  "files": [
    "/home/usuario/Musicas/Música 1.mp3",
    "/home/usuario/Musicas/Música 2.mp3"
  ]
}
```

---

## Observações

- Deixe `outputPath` em branco para salvar em `~/Downloads`.
- O `fileName` não precisa incluir `.mp3` — é adicionado automaticamente.
- Caracteres inválidos no nome do arquivo são substituídos por `_`.
- O timeout padrão para conversão é **5 minutos** (configurável em `application.properties`).
- O uso deve respeitar os **Termos de Serviço do YouTube**.
