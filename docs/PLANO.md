# Plano do Projeto — YT → MP3 Converter

## Visão Geral

Conversor de YouTube e YouTube Music para MP3, com interface web moderna,
suporte a playlists e metadados ID3 completos. Todo o ambiente roda via
Docker Compose, sem necessidade de instalar dependências no sistema host.

---

## Histórico de Decisões

### Linguagem e Framework
- **Java 21** (LTS) + **Spring Boot 3.4** no backend
- Java 25 foi descartado pois o ASM embutido no Spring Boot 3.4 não suporta
  o bytecode da versão 69 (class file major version 69)

### Interface
- **Web (HTML/CSS/JS)** servida pelo próprio Spring Boot como recurso estático
- Estética dark/minimalista inspirada em players de música
- Fontes: Syne (títulos) + DM Mono (corpo)

### Conversão de Áudio
- **yt-dlp** como motor de download e conversão
- **ffmpeg** para conversão para MP3 e embedding de metadados/capa
- Qualidade máxima (`--audio-quality 0`)
- Metadados ID3 embutidos automaticamente (`--add-metadata`)
- Capa do álbum embutida no arquivo MP3 (`--embed-thumbnail`)

### Infraestrutura
- **Docker Compose** com multi-stage build:
  - Stage 1 (builder): Maven 3.9 + Eclipse Temurin 21 compila o JAR
  - Stage 2 (runtime): Alpine Linux com ffmpeg e yt-dlp instalados
- Volume monta o home do usuário host (`$HOME:/host`) para permitir
  salvar em qualquer caminho do Mac/Linux sem configuração adicional
- Tradução automática de caminhos: `/Users/fellipe/Musicas` → `/host/Musicas`

---

## Problemas Encontrados e Soluções

| Problema | Causa | Solução |
|---|---|---|
| `Unsupported class file major version 69` | Java 25 não suportado pelo Spring Boot 3.4 | Downgrade para Java 21 |
| WARNING do yt-dlp aparecia no título | Output completo sendo parseado sem filtro | Filtrar linhas `WARNING:` e `ERROR:` antes de parsear |
| Arquivo não salvo ao passar caminho manual | `--no-overwrites` retornava exit 0 sem baixar | Remover flag; Java já faz o skip com `Files.exists()` |
| `$HOME` não expandido no volume do Docker | Docker Compose não expandia a variável corretamente | Usar `$HOME` explicitamente no `docker-compose.yml` |
| `MalformedInputException` no Maven | Caracteres não-ASCII (acentos, `←`) em `.properties` | Remover todos os caracteres não-ASCII dos arquivos `.properties` |
| Docker usando cache da imagem antiga | Build em 0.0s reutilizando imagem anterior | `docker rmi <imagem>` antes de `--no-cache` |
| Barra de progresso voltando (batch) | Animação oscilante entre 15%–85% | Substituir por barra que só avança, desacelerando perto do fim |

---

## Roadmap Futuro

### Curto Prazo
- [ ] Progresso real por faixa no batch (SSE ou WebSocket)
- [ ] Checkbox "Substituir arquivos existentes"
- [ ] Suporte a URL de vídeo com `&list=` (vídeo dentro de playlist)

### Médio Prazo
- [ ] Fila de downloads com processamento paralelo controlado
- [ ] Histórico de conversões (SQLite ou H2)
- [ ] Suporte a outros formatos de saída: FLAC, AAC, OGG

### Longo Prazo
- [ ] Autenticação básica para uso em rede local
- [ ] Agendamento de downloads
- [ ] Notificação ao concluir (desktop notification via browser)
