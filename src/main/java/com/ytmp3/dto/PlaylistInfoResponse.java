package com.ytmp3.dto;

import java.util.List;

public class PlaylistInfoResponse {
    private boolean success;
    private String message;
    private String playlistTitle;
    private int totalTracks;
    private List<TrackInfo> tracks;

    public PlaylistInfoResponse() {}

    public boolean isSuccess()                      { return success; }
    public void setSuccess(boolean success)         { this.success = success; }

    public String getMessage()                      { return message; }
    public void setMessage(String message)          { this.message = message; }

    public String getPlaylistTitle()                        { return playlistTitle; }
    public void setPlaylistTitle(String playlistTitle)      { this.playlistTitle = playlistTitle; }

    public int getTotalTracks()                     { return totalTracks; }
    public void setTotalTracks(int totalTracks)     { this.totalTracks = totalTracks; }

    public List<TrackInfo> getTracks()                  { return tracks; }
    public void setTracks(List<TrackInfo> tracks)       { this.tracks = tracks; }
}
