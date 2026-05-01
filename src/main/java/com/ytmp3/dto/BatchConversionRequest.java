package com.ytmp3.dto;

import java.util.List;

public class BatchConversionRequest {
    private List<TrackInfo> tracks;
    private String outputPath;

    public BatchConversionRequest() {}

    public List<TrackInfo> getTracks()              { return tracks; }
    public void setTracks(List<TrackInfo> tracks)   { this.tracks = tracks; }

    public String getOutputPath()                       { return outputPath; }
    public void setOutputPath(String outputPath)        { this.outputPath = outputPath; }
}
