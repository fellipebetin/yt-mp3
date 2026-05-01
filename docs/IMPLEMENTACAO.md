# Plano de Implementacao — Contexto para Continuidade

Este documento descreve o estado atual do projeto, decisoes tomadas e
instrucoes para que outro agente de IA possa continuar o desenvolvimento
sem perda de contexto.

---

## O Que e o Projeto

Conversor de YouTube e YouTube Music para MP3 com interface web, construido
com Java 21 + Spring Boot 3.4 no backend e yt-dlp + ffmpeg para download e
conversao de audio. Todo o ambiente roda via Docker Compose.

**Repositorio local:** pasta `YTmp3_v2` no Mac do usuario.
**Container Docker:** `yt-mp3-converter`.
**Porta:** `8080`.

---

## Estado Atual (Concluido)

- [x] Backend Spring Boot com endpoints REST
- [x] Interface web dark/minimalista servida pelo Spring Boot
- [x] Download e conversao de video unico para MP3
- [x] Busca de metadados sem download (titulo, duracao, thumbnail, canal)
- [x] Suporte a playlists do YouTube e YouTube Music
- [x] Listagem de faixas da playlist com checkboxes para selecao individual
- [x] Botoes de selecionar todas / nenhuma faixa
- [x] Conversao em batch das faixas selecionadas
- [x] Skip automatico de arquivos ja existentes no destino
- [x] Metadados ID3 embutidos no MP3 (titulo, artista, album, ano)
- [x] Capa do album embutida no MP3 via ffmpeg
- [x] Qualidade maxima de audio (VBR ~320kbps)
- [x] Docker Compose com multi-stage build (sem dependencias no host)
- [x] Volume montando `$HOME:/host` para salvar em qualquer caminho do Mac
- [x] Traducao automatica de caminhos do host para o container
- [x] Perfil Spring `docker` com configuracoes especificas do container
- [x] Healthcheck via Spring Actuator
- [x] Filtragem de linhas WARNING/ERROR do yt-dlp no parsing de metadados
- [x] Barra de progresso indeterminada para batch (nao ha progresso real por faixa)

---

## Arquitetura Atual

```
Browser
  │
  │  HTTP (porta 8080)
  ▼
Spring Boot (ConverterController)
  │
  ▼
YtDlpService
  ├── getVideoInfo()      →  yt-dlp --skip-download --print
  ├── getPlaylistInfo()   →  yt-dlp --flat-playlist --print
  ├── convertToMp3()      →  yt-dlp --extract-audio + ffmpeg
  └── convertBatch()      →  loop de convertToMp3() por faixa
```

### DTOs

| Classe | Direcao | Uso |
|---|---|---|
| `VideoInfoResponse` | saida | metadados de video unico |
| `PlaylistInfoResponse` | saida | titulo + lista de faixas |
| `TrackInfo` | entrada/saida | representa uma faixa da playlist |
| `ConversionRequest` | entrada | url + fileName + outputPath |
| `ConversionResponse` | saida | success + filePath + fileSizeBytes |
| `BatchConversionRequest` | entrada | lista de TrackInfo + outputPath |
| `BatchConversionResponse` | saida | total + succeeded + skipped + failed + results |

### Endpoints

| Metodo | Path | Descricao |
|---|---|---|
| GET | `/api/info` | metadados de video unico |
| GET | `/api/playlist` | faixas de uma playlist |
| POST | `/api/convert` | converte video unico para MP3 |
| POST | `/api/convert/batch` | converte faixas selecionadas para MP3 |
| GET | `/actuator/health` | healthcheck do Docker |

---

## Convencoes do Codigo

### Nomenclatura
- Classes em PascalCase, metodos e variaveis em camelCase
- DTOs com sufixo `Request` (entrada) ou `Response` (saida)
- Metodos do service prefixados pelo tipo: `get*` para leitura, `convert*` para conversao

### Tratamento de Erros
- Todos os metodos do service retornam DTOs com campo `success: boolean`
- Excecoes sao capturadas no service e retornadas como mensagem no DTO
- O controller retorna `400 Bad Request` quando `success == false`
- Logs com prefixo `[convert]` no `YtDlpService` para facilitar debug

### Caminhos de Arquivo
- `resolveOutputPath()` centraliza toda a logica de resolucao de caminhos
- Remove barras finais com `replaceAll("/+$", "")`
- Traduz caminhos do Mac (`$HOST_HOME/...`) para o container (`/host/...`)
- Default: `/host/Downloads` no Docker, `~/Downloads` fora do Docker

### Parsing do yt-dlp
- Campos separados por `|||` no `--print`
- Linhas `WARNING:` e `ERROR:` sempre filtradas antes de parsear
- URLs retornadas como apenas ID pelo `--flat-playlist` sao prefixadas com
  `https://www.youtube.com/watch?v=`

---

## Problemas Conhecidos e Limitacoes

### Sem progresso real no batch
O endpoint `/api/convert/batch` e sincrono — processa todas as faixas em
sequencia e so responde ao terminar. A barra de progresso na interface e
uma animacao falsa (avanca ate 88% e para). Para resolver seria necessario
implementar SSE (Server-Sent Events) ou WebSocket para emitir eventos por
faixa processada.

### Sem paralelismo no batch
As faixas sao convertidas uma por uma em sequencia. Para playlists grandes
(50+ faixas) o tempo de espera e longo. Solucao futura: usar
`ExecutorService` com pool controlado (ex: 3 downloads simultaneos).

### yt-dlp pode ficar desatualizado
O binario do yt-dlp e baixado no momento do `docker-compose build`. O YouTube
muda sua API frequentemente e versoes antigas do yt-dlp podem parar de
funcionar. Para manter atualizado: `docker-compose build --no-cache`.

### Sem autenticacao
A interface e publica para qualquer um na mesma rede. Nao ha login ou
controle de acesso.

---

## Proximos Passos Sugeridos (Roadmap)

### 1. Progresso real no batch (alta prioridade)
Implementar SSE para emitir eventos de progresso por faixa:

```java
// No controller
@GetMapping(value = "/api/convert/batch/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
public SseEmitter convertBatchStream(@RequestBody BatchConversionRequest request) { ... }
```

Na interface, substituir o `fetch` por `EventSource` e atualizar o status
de cada faixa na lista conforme os eventos chegam.

### 2. Checkbox "Substituir arquivos existentes"
Adicionar campo `overwrite: boolean` no `BatchConversionRequest` e
`ConversionRequest`. No service, quando `overwrite == true`, pular o
`Files.exists()` check e deixar o yt-dlp sobrescrever.

### 3. Downloads paralelos no batch
Usar `ExecutorService` com pool fixo no `convertBatch()`:

```java
ExecutorService pool = Executors.newFixedThreadPool(3);
List<Future<TrackResult>> futures = tracks.stream()
    .map(track -> pool.submit(() -> convertSingleTrack(track, outDir)))
    .toList();
```

### 4. Suporte a URL de video dentro de playlist
URLs do tipo `youtube.com/watch?v=X&list=Y` sao tratadas atualmente como
video unico. Poderia-se oferecer ao usuario a escolha: baixar so o video
ou carregar toda a playlist.

### 5. Historico de conversoes
Usar H2 (banco em memoria) ou SQLite para persistir historico:

```java
@Entity
public class ConversionHistory {
    private String url;
    private String title;
    private String filePath;
    private LocalDateTime convertedAt;
    private long fileSizeBytes;
}
```

### 6. Outros formatos de saída
Adicionar campo `format` no request (`mp3`, `flac`, `aac`, `ogg`) e
passar `--audio-format <format>` para o yt-dlp dinamicamente.

---

## Como Rodar Localmente (para o agente de IA)

```bash
# Pre-requisitos no host: apenas Docker Desktop instalado

# Clonar / abrir o projeto
cd YTmp3_v2

# Build e start (primeira vez ou apos mudancas no codigo Java)
docker-compose down
docker rmi ytmp3_v2-yt-mp3
docker-compose build --no-cache
docker-compose up -d

# Apos mudar apenas o index.html (sem recompilar Java)
docker-compose down
docker-compose up --build

# Ver logs
docker logs yt-mp3-converter -f

# Testar endpoints
curl http://localhost:8080/actuator/health
curl "http://localhost:8080/api/info?url=https://www.youtube.com/watch?v=dQw4w9WgXcQ"
```

---

## Instrucoes para o Agente Continuar

1. Leia `SPECS.md` para entender a API e estrutura de dados completa
2. Leia `PLANO.md` para entender o historico de decisoes e problemas ja resolvidos
3. O arquivo principal de logica e `src/main/java/com/ytmp3/service/YtDlpService.java`
4. A interface fica em `src/main/resources/static/index.html` (arquivo unico, sem framework)
5. Qualquer mudanca no codigo Java requer rebuild do Docker (`--no-cache` se houver duvida)
6. Mudancas apenas no `index.html` tambem requerem rebuild pois ele e servido do JAR
7. Arquivos `.properties` devem conter apenas caracteres ASCII (sem acentos nos comentarios)
8. O usuario usa Mac com Docker Desktop; o container e Linux Alpine
9. O volume `$HOME:/host` garante acesso a qualquer pasta do usuario Mac dentro do container
10. Sempre testar via `curl` antes de afirmar que algo funciona na interface
