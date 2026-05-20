package netdisk.model;

public class Share {
    private int id;
    private int fileId;
    private String shareCode;
    private String password;
    private long createTime;
    private Long expireTime;
    private int downloadCount;
    private boolean isFolder; // 新增字段，标记是否为文件夹
    private String zipPath; // 新增字段，用于存储文件夹的zip路径
    private boolean allowSearch; // 新增字段，允许搜索

    // Getters and Setters
    public int getId() {
        return id;
    }

    public void setId(int id) {
        this.id = id;
    }

    public int getFileId() {
        return fileId;
    }

    public void setFileId(int fileId) {
        this.fileId = fileId;
    }

    public String getShareCode() {
        return shareCode;
    }

    public void setShareCode(String shareCode) {
        this.shareCode = shareCode;
    }

    public String getPassword() {
        return password;
    }

    public void setPassword(String password) {
        this.password = password;
    }

    public long getCreateTime() {
        return createTime;
    }

    public void setCreateTime(long createTime) {
        this.createTime = createTime;
    }

    public Long getExpireTime() {
        return expireTime;
    }

    public void setExpireTime(Long expireTime) {
        this.expireTime = expireTime;
    }

    public int getDownloadCount() {
        return downloadCount;
    }

    public void setDownloadCount(int downloadCount) {
        this.downloadCount = downloadCount;
    }

    public boolean isFolder() {
        return isFolder;
    }

    public void setFolder(boolean folder) {
        isFolder = folder;
    }
    
    public String getZipPath() {
        return zipPath;
    }
    
    public void setZipPath(String zipPath) {
        this.zipPath = zipPath;
    }
    
    public boolean isAllowSearch() {
        return allowSearch;
    }
    
    public void setAllowSearch(boolean allowSearch) {
        this.allowSearch = allowSearch;
    }
}