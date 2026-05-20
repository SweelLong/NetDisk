package netdisk.model;

public class Product {
    private int id;
    private String name;
    private double quotaGB;
    private double price;
    private String description;
    private boolean isActive;
    private long createTime;

    // 构造函数
    public Product() {
    }

    public Product(int id, String name, double quotaGB, double price, String description, boolean isActive, long createTime) {
        this.id = id;
        this.name = name;
        this.quotaGB = quotaGB;
        this.price = price;
        this.description = description;
        this.isActive = isActive;
        this.createTime = createTime;
    }

    // Getter和Setter方法
    public int getId() {
        return id;
    }

    public void setId(int id) {
        this.id = id;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public double getQuotaGB() {
        return quotaGB;
    }

    public void setQuotaGB(double quotaGB) {
        this.quotaGB = quotaGB;
    }

    public double getPrice() {
        return price;
    }

    public void setPrice(double price) {
        this.price = price;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public boolean isActive() {
        return isActive;
    }

    public void setActive(boolean active) {
        isActive = active;
    }

    public boolean getIsActive() {
        return isActive;
    }

    public void setIsActive(boolean isActive) {
        this.isActive = isActive;
    }

    public long getCreateTime() {
        return createTime;
    }

    public void setCreateTime(long createTime) {
        this.createTime = createTime;
    }
}