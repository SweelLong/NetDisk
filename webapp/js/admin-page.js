// 页面加载完成后更新存储信息
document.addEventListener('DOMContentLoaded', function() {
    // 加载存储信息到Header
    loadStorageInfoToHeader();
});

// 加载存储信息到Header
function loadStorageInfoToHeader() {
    const user = getCurrentUser();
    if (!user || !user.id) {
        return;
    }
    
    // 从后端获取存储信息
    makeRequest('/api/user/storage-info', 'GET', null, {
        'userId': user.id
    })
    .then(response => {
        if (response.success && response.data) {
            const storageInfo = response.data;
            const usedSpace = storageInfo.usedSpace || 0;
            const totalQuota = storageInfo.totalQuota || user.quota || 0;
            
            // 更新Header中的存储信息显示
            document.getElementById('usedSpaceDisplay').textContent = formatFileSize(usedSpace);
            document.getElementById('totalQuotaDisplay').textContent = formatFileSize(totalQuota);
            
            // 计算使用百分比
            const percent = totalQuota > 0 ? (usedSpace / totalQuota) * 100 : 0;
            const percentText = totalQuota > 0 ? percent.toFixed(1) + '%' : '0%';
            
            // 更新存储条
            const storageFill = document.getElementById('indexStorageFill');
            storageFill.style.width = Math.min(percent, 100) + '%';
            storageFill.textContent = percentText;
            
            // 根据使用百分比调整颜色
            if (percent > 90) {
                storageFill.style.background = 'linear-gradient(90deg, #ff4757 0%, #ff3742 100%)'; // 红色
            } else if (percent > 70) {
                storageFill.style.background = 'linear-gradient(90deg, #ffa502 0%, #ff9f00 100%)'; // 橙色
            } else {
                storageFill.style.background = 'linear-gradient(90deg, #4CAF50 0%, #8BC34A 100%)'; // 绿色
            }
        }
    })
    .catch(error => {
        console.error('加载Header存储信息失败:', error);
    });
}
