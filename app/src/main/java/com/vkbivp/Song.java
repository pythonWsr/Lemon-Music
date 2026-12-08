package com.vkbivp;

public class Song {
    private String name;
    private String fileName;        // assets 中的文件名
    private String customFilePath;  // 自定义歌曲 / 下载后在线歌曲的本地路径
    private String onlineSongId;    // 在线歌曲 ID
    private boolean downloaded;
    private String coverUrl;        // 在线专辑封面图地址

    // 内置歌曲构造器
    public Song(String name, String fileName) {
        this.name = name;
        this.fileName = fileName;
        this.customFilePath = null;
        this.onlineSongId = null;
        this.downloaded = false;
        this.coverUrl = null;
    }

    // 自定义歌曲（本地文件）构造器
    public Song(String name, String customFilePath, boolean isCustom) {
        this.name = name;
        this.customFilePath = customFilePath;
        this.fileName = null;
        this.onlineSongId = null;
        this.downloaded = false;
        this.coverUrl = null;
    }

    // 在线歌曲构造器 (isOnline, dummy)
    public Song(String name, String onlineSongId, boolean isOnline, boolean dummy) {
        this.name = name;
        this.onlineSongId = onlineSongId;
        this.fileName = null;
        this.customFilePath = null;
        this.downloaded = false;
        this.coverUrl = null;
    }
    
    // 在 Song.java 中
public String getUniqueKey() {
    if (fileName != null) return "builtin_" + fileName;
    if (customFilePath != null) return "custom_" + customFilePath;
    if (onlineSongId != null) return "online_" + onlineSongId;
    return "unknown_" + name;
}

@Override
public boolean equals(Object o) {
    if (this == o) return true;
    if (!(o instanceof Song)) return false;
    Song other = (Song) o;
    return getUniqueKey().equals(other.getUniqueKey());
}

@Override
public int hashCode() {
    return getUniqueKey().hashCode();
}

    public String getName() { return name; }
    public String getFileName() { return fileName; }
    public String getCustomFilePath() { return customFilePath; }
    public String getOnlineSongId() { return onlineSongId; }
    public boolean isDownloaded() { return downloaded; }
    public void setDownloaded(boolean downloaded) { this.downloaded = downloaded; }
    public String getCoverUrl() { return coverUrl; }
    public void setCoverUrl(String coverUrl) { this.coverUrl = coverUrl; }
    // ★ 新增：允许设置自定义文件路径（下载后使用）
    public void setCustomFilePath(String customFilePath) { this.customFilePath = customFilePath; }
}