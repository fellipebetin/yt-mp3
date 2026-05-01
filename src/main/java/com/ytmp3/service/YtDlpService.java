package com.ytmp3.service;

import com.ytmp3.dto.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.regex.Pattern;

@Service
public class YtDlpService {

    private static final Logger log = LoggerFactory.getLogger(YtDlpService.class);
    private static final String COOKIES_FILE = "/app/cookies.txt";

    @Value("${app.default-output-path:#{systemProperties['user.home'] + '/Downloads'}}")
    private String defaultOutputPath;

    @Value("${app.host-home:}")
    private String hostHome;

    // ── Sanitizacao de URL ────────────────────────────────────────────────────

    /**
     * Valida e limpa a URL removendo parametros de tracking (si=, start_radio=, feature=, etc.)
     * Converte youtu.be/ID para youtube.com/watch?v=ID
     * Retorna null se a URL for invalida.
     */
    public String sanitizeUrl(String raw) {
        if (raw == null || raw.isBlank()) return null;
        String url = raw.trim();

        Pattern p = Pattern.compile(
                "^(https?://)?(music\\.)?(www\\.)?(youtube\\.com|youtu\\.be)\\S*$"
        );
        if (!p.matcher(url).matches()) return null;

        try {
            // Garante que tem scheme para o parsing funcionar
            if (!url.startsWith("http")) url = "https://" + url;

            String scheme = url.startsWith("https") ? "https" : "http";
            String rest   = url.substring(scheme.length() + 3); // remove "https://"
            int pathStart = rest.indexOf('/');
            String host   = pathStart >= 0 ? rest.substring(0, pathStart) : rest;
            String pathAndQuery = pathStart >= 0 ? rest.substring(pathStart) : "/";

            int qMark = pathAndQuery.indexOf('?');
            String path  = qMark >= 0 ? pathAndQuery.substring(0, qMark) : pathAndQuery;
            String query = qMark >= 0 ? pathAndQuery.substring(qMark + 1) : "";

            // youtu.be/VIDEO_ID → youtube.com/watch?v=VIDEO_ID
            if (host.equals("youtu.be")) {
                String videoId = path.replaceFirst("^/", "");
                if (videoId.isBlank()) return null;
                return "https://www.youtube.com/watch?v=" + videoId;
            }

            // Para youtube.com: mantém apenas v= e list=, descarta tudo mais
            Map<String, String> kept = new LinkedHashMap<>();
            for (String param : query.split("&")) {
                if (param.startsWith("v="))    kept.put("v",    param.substring(2));
                if (param.startsWith("list=")) kept.put("list", param.substring(5));
            }

            StringBuilder clean = new StringBuilder(scheme + "://" + host + path);
            if (!kept.isEmpty()) {
                clean.append('?');
                kept.forEach((k, v) -> {
                    if (clean.charAt(clean.length() - 1) != '?') clean.append('&');
                    clean.append(k).append('=').append(v);
                });
            }
            return clean.toString();

        } catch (Exception e) {
            log.warn("[url] erro ao sanitizar URL '{}': {}", raw, e.getMessage());
            return null;
        }
    }

    // ── Deteccao de tipo de URL ───────────────────────────────────────────────

    public boolean isPlaylistUrl(String url) {
        if (url == null) return false;
        String clean = sanitizeUrl(url);
        if (clean == null) return false;
        return clean.contains("list=") && !clean.contains("watch?v=");
    }

    // ── Video unico ───────────────────────────────────────────────────────────

    public VideoInfoResponse getVideoInfo(String url) {
        VideoInfoResponse response = new VideoInfoResponse();
        String clean = sanitizeUrl(url);
        if (clean == null) {
            response.setSuccess(false);
            response.setMessage("URL invalida. Insira um link valido do YouTube ou YouTube Music.");
            return response;
        }
        log.info("[info] URL sanitizada: {}", clean);
        try {
            List<String> command = List.of(
                    "yt-dlp",
                    "--js-runtimes", "node",
                    "--cookies", COOKIES_FILE,
                    "--print", "%(title)s|||%(duration_string)s|||%(thumbnail)s|||%(channel)s",
                    "--no-playlist",
                    "--skip-download",
                    clean
            );

            String output = runCommand(command);
            String dataLine = filterOutput(output);

            if (dataLine.isBlank()) {
                response.setSuccess(false);
                response.setMessage("Nao foi possivel obter informacoes do video. Verifique a URL.");
                return response;
            }

            String[] parts = dataLine.split("\\|\\|\\|");
            response.setSuccess(true);
            response.setTitle(parts.length > 0 ? parts[0].trim() : "Titulo desconhecido");
            response.setDuration(parts.length > 1 ? parts[1].trim() : "?");
            response.setThumbnail(parts.length > 2 ? parts[2].trim() : "");
            response.setChannel(parts.length > 3 ? parts[3].trim() : "");

        } catch (IOException e) {
            response.setSuccess(false);
            response.setMessage("Erro ao iniciar yt-dlp: " + e.getMessage());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            response.setSuccess(false);
            response.setMessage("Operacao interrompida.");
        }
        return response;
    }

    public ConversionResponse convertToMp3(String url, String fileName, String outputPath) {
        ConversionResponse response = new ConversionResponse();
        String clean = sanitizeUrl(url);
        if (clean == null) {
            response.setSuccess(false);
            response.setMessage("URL invalida.");
            return response;
        }
        log.info("[convert] URL sanitizada: {}", clean);
        try {
            String sanitizedName = sanitizeFileName(fileName);
            if (sanitizedName.isBlank()) sanitizedName = "audio";

            Path outDir = resolveOutputPath(outputPath);
            log.info("[convert] outDir: {}", outDir.toAbsolutePath());
            Files.createDirectories(outDir);

            Path targetFile = outDir.resolve(sanitizedName + ".mp3");
            log.info("[convert] targetFile: {}", targetFile.toAbsolutePath());

            if (Files.exists(targetFile)) {
                log.info("[convert] arquivo ja existe, ignorando");
                response.setSuccess(true);
                response.setMessage("Arquivo ja existe, download ignorado.");
                response.setFilePath(targetFile.toAbsolutePath().toString());
                response.setFileSizeBytes(Files.size(targetFile));
                return response;
            }

            List<String> command = List.of(
                    "yt-dlp",
                    "--js-runtimes", "node",
                    "--cookies", COOKIES_FILE,
                    "--extract-audio",
                    "--audio-format", "mp3",
                    "--audio-quality", "0",
                    "--no-playlist",
                    "--add-metadata",
                    "--embed-thumbnail",
                    "--convert-thumbnails", "jpg",
                    "--output", targetFile.toString(),
                    clean
            );

            log.info("[convert] comando: {}", String.join(" ", command));
            String output = runCommand(command);
            log.info("[convert] output:\n{}", output);
            log.info("[convert] arquivo existe apos conversao: {}", Files.exists(targetFile));

            if (!Files.exists(targetFile)) {
                try (var stream = Files.list(outDir)) {
                    stream.forEach(f -> log.info("[convert] encontrado no dir: {}", f.getFileName()));
                }
                Path found = findMp3(outDir, sanitizedName);
                if (found != null) {
                    Files.move(found, targetFile, StandardCopyOption.REPLACE_EXISTING);
                } else {
                    response.setSuccess(false);
                    response.setMessage("Falha: " + extractLastLine(output));
                    return response;
                }
            }

            response.setSuccess(true);
            response.setMessage("Conversao concluida com sucesso!");
            response.setFilePath(targetFile.toAbsolutePath().toString());
            response.setFileSizeBytes(Files.size(targetFile));

        } catch (IOException e) {
            log.error("[convert] IOException: ", e);
            response.setSuccess(false);
            response.setMessage("Erro de I/O: " + e.getMessage());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            response.setSuccess(false);
            response.setMessage("Operacao interrompida.");
        }
        return response;
    }

    // ── Playlist ──────────────────────────────────────────────────────────────

    public PlaylistInfoResponse getPlaylistInfo(String url) {
        PlaylistInfoResponse response = new PlaylistInfoResponse();
        String clean = sanitizeUrl(url);
        if (clean == null) {
            response.setSuccess(false);
            response.setMessage("URL invalida.");
            return response;
        }
        log.info("[playlist] URL sanitizada: {}", clean);
        try {
            List<String> titleCmd = List.of(
                    "yt-dlp",
                    "--js-runtimes", "node",
                    "--cookies", COOKIES_FILE,
                    "--flat-playlist",
                    "--print", "%(playlist_title)s",
                    "--playlist-items", "1",
                    "--skip-download",
                    clean
            );
            String playlistTitle = filterOutput(runCommand(titleCmd));
            if (playlistTitle.isBlank()) playlistTitle = "Playlist";

            List<String> tracksCmd = List.of(
                    "yt-dlp",
                    "--js-runtimes", "node",
                    "--cookies", COOKIES_FILE,
                    "--flat-playlist",
                    "--print", "%(url)s|||%(title)s|||%(duration_string)s|||%(thumbnails.-1.url)s",
                    "--skip-download",
                    clean
            );
            String output = runCommand(tracksCmd);

            List<TrackInfo> tracks = new ArrayList<>();
            int index = 1;
            for (String line : output.lines().toList()) {
                if (line.startsWith("WARNING:") || line.startsWith("ERROR:") || line.isBlank()) continue;
                String[] parts = line.split("\\|\\|\\|");
                if (parts.length < 2) continue;

                String trackUrl = parts[0].trim();
                if (!trackUrl.startsWith("http")) {
                    trackUrl = "https://www.youtube.com/watch?v=" + trackUrl;
                }

                tracks.add(new TrackInfo(
                        index++, trackUrl,
                        parts.length > 1 ? parts[1].trim() : "Faixa " + index,
                        parts.length > 2 ? parts[2].trim() : "?",
                        parts.length > 3 ? parts[3].trim() : ""
                ));
            }

            if (tracks.isEmpty()) {
                response.setSuccess(false);
                response.setMessage("Nenhuma faixa encontrada. Verifique se a playlist e publica.");
                return response;
            }

            response.setSuccess(true);
            response.setPlaylistTitle(playlistTitle);
            response.setTotalTracks(tracks.size());
            response.setTracks(tracks);

        } catch (IOException e) {
            response.setSuccess(false);
            response.setMessage("Erro ao ler playlist: " + e.getMessage());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            response.setSuccess(false);
            response.setMessage("Operacao interrompida.");
        }
        return response;
    }

    public BatchConversionResponse convertBatch(List<TrackInfo> tracks, String outputPath) {
        BatchConversionResponse response = new BatchConversionResponse();
        List<BatchConversionResponse.TrackResult> results = new ArrayList<>();
        int succeeded = 0, skipped = 0, failed = 0;

        Path outDir = resolveOutputPath(outputPath);
        try {
            Files.createDirectories(outDir);
        } catch (IOException e) {
            response.setTotal(tracks.size());
            response.setFailed(tracks.size());
            response.setResults(List.of(new BatchConversionResponse.TrackResult(
                    "-", "error", null, "Nao foi possivel criar o diretorio: " + e.getMessage()
            )));
            return response;
        }


        for (TrackInfo track : tracks) {
            String sanitizedName = sanitizeFileName(track.getTitle());
            if (sanitizedName.isBlank()) sanitizedName = "faixa_" + track.getIndex();
            Path targetFile = outDir.resolve(sanitizedName + ".mp3");

            log.info("[batch] Iniciando conversão: {} -> {}", track.getTitle(), targetFile);

            if (Files.exists(targetFile)) {
                log.info("[batch] Arquivo já existe, ignorando: {}", targetFile);
                results.add(new BatchConversionResponse.TrackResult(
                        track.getTitle(), "skipped",
                        targetFile.toAbsolutePath().toString(), "Arquivo ja existe, ignorado."
                ));
                skipped++;
                continue;
            }

            try {
                List<String> command = List.of(
                    "yt-dlp",
                    "--js-runtimes", "node",
                    "--cookies", COOKIES_FILE,
                    "--extract-audio",
                    "--audio-format", "mp3",
                    "--audio-quality", "0",
                    "--no-playlist",
                    "--add-metadata",
                    "--embed-thumbnail",
                    "--convert-thumbnails", "jpg",
                    "--output", targetFile.toString(),
                    track.getUrl()
                );

                log.info("[batch] Comando yt-dlp: {}", String.join(" ", command));
                String output = runCommand(command);
                log.info("[batch] Saída yt-dlp para '{}':\n{}", track.getTitle(), output);

                if (Files.exists(targetFile)) {
                    log.info("[batch] Conversão bem-sucedida: {}", targetFile);
                    results.add(new BatchConversionResponse.TrackResult(
                            track.getTitle(), "ok", targetFile.toAbsolutePath().toString(), null
                    ));
                    succeeded++;
                } else {
                    Path found = findMp3(outDir, sanitizedName);
                    if (found != null) {
                        Files.move(found, targetFile, StandardCopyOption.REPLACE_EXISTING);
                        log.info("[batch] Arquivo movido após busca: {}", targetFile);
                        results.add(new BatchConversionResponse.TrackResult(
                                track.getTitle(), "ok", targetFile.toAbsolutePath().toString(), null
                        ));
                        succeeded++;
                    } else {
                        log.error("[batch] Falha: arquivo não gerado para '{}'. Saída yt-dlp: {}", track.getTitle(), output);
                        results.add(new BatchConversionResponse.TrackResult(
                                track.getTitle(), "error", null, "Arquivo nao gerado. Saída yt-dlp: " + extractLastLine(output)
                        ));
                        failed++;
                    }
                }
            } catch (IOException | InterruptedException e) {
                if (e instanceof InterruptedException) Thread.currentThread().interrupt();
                log.error("[batch] Erro ao converter '{}': {}", track.getTitle(), e.getMessage(), e);
                results.add(new BatchConversionResponse.TrackResult(
                        track.getTitle(), "error", null, e.getMessage()
                ));
                failed++;
            }
        }

        response.setTotal(tracks.size());
        response.setSucceeded(succeeded);
        response.setSkipped(skipped);
        response.setFailed(failed);
        response.setResults(results);
        return response;
    }

    // ── Helpers ───────────────────────────────────────────────────────────────

    private String filterOutput(String output) {
        return output.lines()
                .filter(l -> !l.startsWith("WARNING:") && !l.startsWith("ERROR:") && !l.isBlank())
                .findFirst().orElse("");
    }

    private String sanitizeFileName(String name) {
        if (name == null) return "audio";
        return name.trim().replaceAll("[\\\\/:*?\"<>|]", "_").replaceAll("\\s+", "_");
    }

    private Path resolveOutputPath(String outputPath) {
        if (outputPath == null || outputPath.isBlank()) return Path.of(defaultOutputPath);
        String clean = outputPath.trim().replaceAll("/+$", "");
        if (clean.isBlank()) return Path.of(defaultOutputPath);
        if (hostHome != null && !hostHome.isBlank() && clean.startsWith(hostHome)) {
            clean = "/host" + clean.substring(hostHome.length());
            log.info("[path] caminho traduzido para container: {}", clean);
        }
        return Path.of(clean);
    }

    private String runCommand(List<String> command) throws IOException, InterruptedException {
        ProcessBuilder pb = new ProcessBuilder(command);
        pb.redirectErrorStream(true);
        Process process = pb.start();
        String output = readOutput(process.getInputStream());
        process.waitFor();
        return output;
    }

    private String readOutput(InputStream is) throws IOException {
        StringBuilder sb = new StringBuilder();
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(is))) {
            String line;
            while ((line = reader.readLine()) != null) sb.append(line).append("\n");
        }
        return sb.toString();
    }

    private String extractLastLine(String output) {
        if (output == null || output.isBlank()) return "Erro desconhecido.";
        String[] lines = output.split("\n");
        for (int i = lines.length - 1; i >= 0; i--) {
            if (!lines[i].trim().isBlank()) return lines[i].trim();
        }
        return "Erro desconhecido.";
    }

    private Path findMp3(Path dir, String baseName) throws IOException {
        try (var stream = Files.list(dir)) {
            return stream
                    .filter(f -> f.getFileName().toString().startsWith(baseName)
                            && f.toString().endsWith(".mp3"))
                    .findFirst().orElse(null);
        }
    }
}