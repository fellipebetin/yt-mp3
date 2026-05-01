package com.ytmp3.dto;

import java.util.List;

public class BatchConversionResponse {
    private int total;
    private int succeeded;
    private int skipped;
    private int failed;
    private List<TrackResult> results;

    public BatchConversionResponse() {}

    public int getTotal()                   { return total; }
    public void setTotal(int total)         { this.total = total; }

    public int getSucceeded()               { return succeeded; }
    public void setSucceeded(int succeeded) { this.succeeded = succeeded; }

    public int getSkipped()                 { return skipped; }
    public void setSkipped(int skipped)     { this.skipped = skipped; }

    public int getFailed()                  { return failed; }
    public void setFailed(int failed)       { this.failed = failed; }

    public List<TrackResult> getResults()               { return results; }
    public void setResults(List<TrackResult> results)   { this.results = results; }

    // ── Inner class ────────────────────────────────────────────────────────────
    public static class TrackResult {
        private String title;
        private String status;   // "ok" | "skipped" | "error"
        private String filePath;
        private String message;

        public TrackResult() {}

        public TrackResult(String title, String status, String filePath, String message) {
            this.title    = title;
            this.status   = status;
            this.filePath = filePath;
            this.message  = message;
        }

        public String getTitle()                { return title; }
        public void setTitle(String title)      { this.title = title; }

        public String getStatus()               { return status; }
        public void setStatus(String status)    { this.status = status; }

        public String getFilePath()                 { return filePath; }
        public void setFilePath(String filePath)    { this.filePath = filePath; }

        public String getMessage()                  { return message; }
        public void setMessage(String message)      { this.message = message; }
    }
}
