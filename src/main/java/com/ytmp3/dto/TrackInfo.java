package com.ytmp3.dto;

public class TrackInfo {
    private String url;
    private String title;
    private String duration;
    private String thumbnail;
    private int index;

    public TrackInfo() {}

    public TrackInfo(int index, String url, String title, String duration, String thumbnail) {
        this.index     = index;
        this.url       = url;
        this.title     = title;
        this.duration  = duration;
        this.thumbnail = thumbnail;
    }

    public String getUrl()           { return url; }
    public void setUrl(String url)   { this.url = url; }

    public String getTitle()                { return title; }
    public void setTitle(String title)      { this.title = title; }

    public String getDuration()                  { return duration; }
    public void setDuration(String duration)     { this.duration = duration; }

    public String getThumbnail()                  { return thumbnail; }
    public void setThumbnail(String thumbnail)    { this.thumbnail = thumbnail; }

    public int getIndex()              { return index; }
    public void setIndex(int index)    { this.index = index; }
}
