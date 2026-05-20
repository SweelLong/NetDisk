// 更新导航栏显示
function updateNavDisplay() {
    const user = getCurrentUser();
    const loginLink = document.getElementById('loginLink');
    const logoutLink = document.getElementById('logoutLink');
    const adminLink = document.getElementById('admin-link');
    
    // 检查元素是否存在
    if (!loginLink || !logoutLink || !adminLink) {
        console.warn('导航栏元素未找到，可能页面结构不同');
        return;
    }
    
    if (user) {
        // 用户已登录
        loginLink.style.display = 'none';
        logoutLink.style.display = 'list-item';
        
        // 检查用户角色，如果是管理员则显示管理后台链接
        if (user.role === 'admin' || user.isAdmin) {
            adminLink.style.display = 'list-item';
        } else {
            adminLink.style.display = 'none';
        }
        
        // 加载存储信息
        loadStorageInfo();
    } else {
        // 用户未登录
        loginLink.style.display = 'list-item';
        logoutLink.style.display = 'none';
        adminLink.style.display = 'none';
    }
}

// 加载存储信息
function loadStorageInfo() {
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
            
            // 更新存储信息显示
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
        console.error('加载存储信息失败:', error);
    });
}

// 页面加载完成后初始化
document.addEventListener('DOMContentLoaded', function() {
    // 更新导航栏显示
    updateNavDisplay();
    
    // 监听用户状态变化
    window.addEventListener('userUpdated', function(e) {
        updateNavDisplay();
    });
});