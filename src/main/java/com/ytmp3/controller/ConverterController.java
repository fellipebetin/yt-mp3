package com.ytmp3.controller;

import com.ytmp3.dto.*;
import com.ytmp3.service.YtDlpService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api")
@CrossOrigin(origins = "*")
public class ConverterController {

    private final YtDlpService ytDlpService;

    public ConverterController(YtDlpService ytDlpService) {
        this.ytDlpService = ytDlpService;
    }

    /** GET /api/info?url=...  →  metadados de vídeo único */
    @GetMapping("/info")
    public ResponseEntity<VideoInfoResponse> getVideoInfo(@RequestParam String url) {
        VideoInfoResponse info = ytDlpService.getVideoInfo(url);
        return info.isSuccess() ? ResponseEntity.ok(info) : ResponseEntity.badRequest().body(info);
    }

    /** GET /api/playlist?url=...  →  lista todas as faixas da playlist */
    @GetMapping("/playlist")
    public ResponseEntity<PlaylistInfoResponse> getPlaylistInfo(@RequestParam String url) {
        PlaylistInfoResponse info = ytDlpService.getPlaylistInfo(url);
        return info.isSuccess() ? ResponseEntity.ok(info) : ResponseEntity.badRequest().body(info);
    }

    /** POST /api/convert  →  converte um vídeo único para MP3 */
    @PostMapping("/convert")
    public ResponseEntity<ConversionResponse> convert(@RequestBody ConversionRequest request) {
        if (request.getUrl() == null || request.getUrl().isBlank()) {
            return ResponseEntity.badRequest().body(new ConversionResponse(false, "URL é obrigatória."));
        }
        ConversionResponse response = ytDlpService.convertToMp3(
            request.getUrl(), request.getFileName(), request.getOutputPath()
        );
        return response.isSuccess() ? ResponseEntity.ok(response) : ResponseEntity.badRequest().body(response);
    }

    /** POST /api/convert/batch  →  converte faixas selecionadas da playlist */
    @PostMapping("/convert/batch")
    public ResponseEntity<BatchConversionResponse> convertBatch(@RequestBody BatchConversionRequest request) {
        if (request.getTracks() == null || request.getTracks().isEmpty()) {
            BatchConversionResponse err = new BatchConversionResponse();
            err.setTotal(0); err.setFailed(0);
            return ResponseEntity.badRequest().body(err);
        }
        BatchConversionResponse response = ytDlpService.convertBatch(
            request.getTracks(), request.getOutputPath()
        );
        return ResponseEntity.ok(response);
    }
}
