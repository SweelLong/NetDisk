package netdisk.model;

public class Group {
    private int id;
    private String name;
    private long quota;
    private long createdAt;
    private boolean isAdmin; // 用于控制该分组用户是否能进入管理员后台
    private boolean defaultGroup; // 用于标识该分组是否为默认分组
    private int uploadSpeedLimit; // 上传限速 (MB/s)，0表示不限速
    private int downloadSpeedLimit; // 下载限速 (MB/s)，0表示不限速

    // Getters and Setters
    public int getId() { return id; }
    public void setId(int id) { this.id = id; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public long getQuota() { return quota; }
    public void setQuota(long quota) { this.quota = quota; }
    public long getCreatedAt() { return createdAt; }
    public void setCreatedAt(long createdAt) { this.createdAt = createdAt; }
    public boolean isAdmin() { return isAdmin; }
    public void setAdmin(boolean admin) { isAdmin = admin; }
    public boolean isDefaultGroup() { return defaultGroup; }
    public void setDefaultGroup(boolean defaultGroup) { this.defaultGroup = defaultGroup; }
    public int getUploadSpeedLimit() { return uploadSpeedLimit; }
    public void setUploadSpeedLimit(int uploadSpeedLimit) { this.uploadSpeedLimit = uploadSpeedLimit; }
    public int getDownloadSpeedLimit() { return downloadSpeedLimit; }
    public void setDownloadSpeedLimit(int downloadSpeedLimit) { this.downloadSpeedLimit = downloadSpeedLimit; }
}