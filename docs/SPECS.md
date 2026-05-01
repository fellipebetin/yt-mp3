# Especificações Técnicas — YT → MP3 Converter

## Stack

| Camada | Tecnologia | Versão |
|---|---|---|
| Linguagem | Java | 21 (LTS) |
| Framework | Spring Boot | 3.4.1 |
| Build | Maven | 3.9 |
| Download/Conversão | yt-dlp | latest |
| Processamento de áudio | ffmpeg | 6+ |
| Container | Docker + Docker Compose | — |
| Base image (build) | maven:3.9-eclipse-temurin-21 | — |
| Base image (runtime) | eclipse-temurin:21-jre-alpine | — |

---

## Estrutura do Projeto

```
yt-mp3/
├── Dockerfile
├── docker-compose.yml
├── pom.xml
├── README.md
├── PLANO.md
├── SPECS.md
└── src/main/
    ├── java/com/ytmp3/
    │   ├── YtMp3Application.java
    │   ├── controller/
    │   │   └── ConverterController.java
    │   ├── dto/
    │   │   ├── BatchConversionRequest.java
    │   │   ├── BatchConversionResponse.java
    │   │   ├── ConversionRequest.java
    │   │   ├── ConversionResponse.java
    │   │   ├── PlaylistInfoResponse.java
    │   │   ├── TrackInfo.java
    │   │   └── VideoInfoResponse.java
    │   └── service/
    │       └── YtDlpService.java
    └── resources/
        ├── application.properties
        ├── application-docker.properties
        └── static/
            └── index.html
```

---

## API REST

### `GET /api/info`
Retorna metadados de um vídeo único sem fazer download.

**Parâmetros**
| Nome | Tipo | Obrigatório | Descrição |
|---|---|---|---|
| `url` | string | sim | URL do YouTube ou YouTube Music |

**Resposta `200 OK`**
```json
{
  "success": true,
  "title": "Nome do vídeo",
  "duration": "3:45",
  "thumbnail": "https://i.ytimg.com/...",
  "channel": "Nome do canal"
}
```

---

### `GET /api/playlist`
Retorna todas as faixas de uma playlist sem fazer download.

**Parâmetros**
| Nome | Tipo | Obrigatório | Descrição |
|---|---|---|---|
| `url` | string | sim | URL de playlist do YouTube ou YouTube Music |

**Resposta `200 OK`**
```json
{
  "success": true,
  "playlistTitle": "Nome da Playlist",
  "totalTracks": 28,
  "tracks": [
    {
      "index": 1,
      "url": "https://www.youtube.com/watch?v=...",
      "title": "Nome da faixa",
      "duration": "3:45",
      "thumbnail": "https://..."
    }
  ]
}
```

---

### `POST /api/convert`
Converte um vídeo único para MP3.

**Body**
```json
{
  "url": "https://www.youtube.com/watch?v=...",
  "fileName": "nome-do-arquivo",
  "outputPath": "/Users/usuario/Musicas"
}
```

**Resposta `200 OK`**
```json
{
  "success": true,
  "message": "Conversao concluida com sucesso!",
  "filePath": "/Users/usuario/Musicas/nome-do-arquivo.mp3",
  "fileSizeBytes": 7045676
}
```

---

### `POST /api/convert/batch`
Converte faixas selecionadas de uma playlist para MP3.

**Body**
```json
{
  "outputPath": "/Users/usuario/Musicas",
  "tracks": [
    {
      "index": 1,
      "url": "https://www.youtube.com/watch?v=...",
      "title": "Nome da faixa",
      "duration": "3:45",
      "thumbnail": "https://..."
    }
  ]
}
```

**Resposta `200 OK`**
```json
{
  "total": 5,
  "succeeded": 4,
  "skipped": 1,
  "failed": 0,
  "results": [
    {
      "title": "Nome da faixa",
      "status": "ok",
      "filePath": "/Users/usuario/Musicas/Nome_da_faixa.mp3",
      "message": null
    },
    {
      "title": "Outra faixa",
      "status": "skipped",
      "filePath": "/Users/usuario/Musicas/Outra_faixa.mp3",
      "message": "Arquivo ja existe, ignorado."
    }
  ]
}
```

**Status possíveis por faixa**
| Status | Descrição |
|---|---|
| `ok` | Convertido e salvo com sucesso |
| `skipped` | Arquivo já existia no destino, ignorado |
| `error` | Falha no download ou conversão |

---

### `GET /actuator/health`
Healthcheck do Spring Boot Actuator. Usado pelo Docker Compose.

**Resposta `200 OK`**
```json
{ "status": "UP" }
```

---

## Flags do yt-dlp

### Busca de metadados
```
--print %(title)s|||%(duration_string)s|||%(thumbnail)s|||%(channel)s
--no-playlist
--skip-download
```

### Busca de playlist (flat)
```
--flat-playlist
--print %(url)s|||%(title)s|||%(duration_string)s|||%(thumbnails.-1.url)s
--skip-download
```

### Conversão para MP3
```
--extract-audio
--audio-format mp3
--audio-quality 0          # qualidade maxima (VBR ~320kbps)
--no-playlist
--add-metadata             # preenche ID3: titulo, artista, album, ano
--embed-thumbnail          # embute capa do album no MP3
--convert-thumbnails jpg   # converte thumbnail para JPEG antes de embutir
--output <caminho>
```

---

## Configuração

### `application.properties` (padrão)
```properties
spring.application.name=yt-mp3-converter
server.port=8080
spring.mvc.async.request-timeout=300000
management.endpoints.web.exposure.include=health
management.endpoint.health.show-details=never
```

### `application-docker.properties` (perfil Docker)
```properties
app.default-output-path=/host/Downloads
app.host-home=${HOST_HOME:}
```

---

## Docker

### Volumes
| Host | Container | Finalidade |
|---|---|---|
| `$HOME` | `/host` | Permite salvar em qualquer caminho do usuário host |

### Variáveis de Ambiente
| Variável | Valor | Descrição |
|---|---|---|
| `SPRING_PROFILES_ACTIVE` | `docker` | Ativa o perfil Docker do Spring |
| `HOST_HOME` | `$HOME` | Home do usuário host para tradução de caminhos |

### Tradução de Caminhos
Quando o perfil Docker está ativo, o `YtDlpService` traduz automaticamente
caminhos do host para o equivalente dentro do container:

```
/Users/fellipe/Musicas  →  /host/Musicas
/Users/fellipe/Downloads  →  /host/Downloads
```

### Comandos úteis
```bash
# Primeira execução
docker-compose up --build

# Execuções seguintes
docker-compose up -d

# Parar
docker-compose down

# Rebuild completo (apos mudancas no codigo)
docker-compose down
docker rmi ytmp3_v2-yt-mp3
docker-compose build --no-cache
docker-compose up -d

# Ver logs em tempo real
docker logs yt-mp3-converter -f
```

---

## Comportamentos

### Skip de arquivos existentes
Antes de chamar o yt-dlp, o Java verifica se o arquivo de destino já existe
via `Files.exists(targetFile)`. Se existir, retorna `skipped` imediatamente
sem fazer nenhuma requisição de rede.

### Sanitização de nomes de arquivo
Caracteres inválidos (`\ / : * ? " < > |`) são substituídos por `_`.
Espaços também são substituídos por `_`.

### Detecção de playlist
A URL é considerada playlist quando contém `list=` e **não** contém `watch?v=`.
URLs do tipo `youtube.com/watch?v=X&list=Y` são tratadas como vídeo único.

### Filtragem de output do yt-dlp
Linhas que começam com `WARNING:` ou `ERROR:` são ignoradas no parsing
de metadados para evitar que mensagens internas apareçam nos campos de título.
