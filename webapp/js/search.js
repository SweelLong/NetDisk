document.addEventListener('DOMContentLoaded', function() {
    // 更新导航栏显示
    updateNavDisplay();
    
    // 绑定搜索按钮事件
    document.getElementById('searchBtn').addEventListener('click', performSearch);
    
    // 绑定显示全部按钮事件
    document.getElementById('showAllBtn').addEventListener('click', showAllPublicShares);
    
    // 绑定回车键搜索
    document.getElementById('searchInput').addEventListener('keypress', function(e) {
        if (e.key === 'Enter') {
            performSearch();
        }
    });
    
    // 页面加载时显示所有公开资源
    showAllPublicShares();
    
    // 监听用户状态变化
    window.addEventListener('userUpdated', function(e) {
        updateNavDisplay();
    });
});

// 更新导航栏显示
function updateNavDisplay() {
    const user = getCurrentUser();
    const loginLink = document.getElementById('loginLink');
    const logoutLink = document.getElementById('logoutLink');
    const adminLink = document.getElementById('admin-link');
    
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
            
            // 更新存储信息显示 (only if elements exist)
            const usedSpaceElement = document.getElementById('usedSpaceDisplay');
            const totalQuotaElement = document.getElementById('totalQuotaDisplay');
            const storageFill = document.getElementById('indexStorageFill');
            
            if (usedSpaceElement) {
                usedSpaceElement.textContent = formatFileSize(usedSpace);
            }
            if (totalQuotaElement) {
                totalQuotaElement.textContent = formatFileSize(totalQuota);
            }
            
            // 计算使用百分比
            const percent = totalQuota > 0 ? (usedSpace / totalQuota) * 100 : 0;
            const percentText = totalQuota > 0 ? percent.toFixed(1) + '%' : '0%';
            
            // 更新存储条 (only if element exists)
            if (storageFill) {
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
        }
    })
    .catch(error => {
        console.error('加载存储信息失败:', error);
    });
}

// 显示所有公开资源
function showAllPublicShares() {
    // 显示加载状态
    document.getElementById('searchResults').innerHTML = `
        <div class="loading">
            <i class="fas fa-spinner fa-spin"></i>
            <p>加载中...</p>
        </div>
    `;
    
    // 发送请求获取所有公开分享
    makeRequest('/api/share/public', 'GET')
        .then(response => {
            console.log('获取公开资源响应:', response);
            
            if (response.success && response.data && response.data.data) {
                displaySearchResults(response.data.data);
            } else {
                document.getElementById('searchResults').innerHTML = `
                    <div class="no-results">
                        <i class="fas fa-exclamation-triangle"></i>
                        <h3>加载失败</h3>
                        <p>请稍后重试</p>
                    </div>
                `;
            }
        })
        .catch(error => {
            console.error('加载公开资源失败:', error);
            document.getElementById('searchResults').innerHTML = `
                <div class="no-results">
                    <i class="fas fa-exclamation-triangle"></i>
                    <h3>加载失败</h3>
                    <p>请稍后重试</p>
                </div>
            `;
        });
}

// 执行搜索
function performSearch() {
    const keyword = document.getElementById('searchInput').value.trim();
    
    if (!keyword) {
        alert('请输入搜索关键词');
        return;
    }
    
    // 显示加载状态
    document.getElementById('searchResults').innerHTML = `
        <div class="loading">
            <i class="fas fa-spinner fa-spin"></i>
            <p>搜索中...</p>
        </div>
    `;
    
    // 发送搜索请求
    makeRequest('/api/share/search?keyword=' + encodeURIComponent(keyword), 'GET')
        .then(response => {
            console.log('搜索响应:', response);
            
            if (response.success && response.data && response.data.data) {
                displaySearchResults(response.data.data);
            } else {
                document.getElementById('searchResults').innerHTML = `
                    <div class="no-results">
                        <i class="fas fa-search"></i>
                        <h3>未找到相关资源</h3>
                        <p>尝试使用其他关键词搜索</p>
                    </div>
                `;
            }
        })
        .catch(error => {
            console.error('搜索失败:', error);
            document.getElementById('searchResults').innerHTML = `
                <div class="no-results">
                    <i class="fas fa-exclamation-triangle"></i>
                    <h3>搜索失败</h3>
                    <p>请稍后重试</p>
                </div>
            `;
        });
}

// 显示搜索结果
function displaySearchResults(results) {
    const container = document.getElementById('searchResults');
    
    // 检查results是否为数组
    if (!Array.isArray(results) || results.length === 0) {
        container.innerHTML = `
            <div class="no-results">
                <i class="fas fa-search"></i>
                <h3>未找到相关资源</h3>
                <p>尝试使用其他关键词搜索</p>
            </div>
        `;
        return;
    }
    
    let html = '';
    results.forEach(item => {
        const fileSize = formatFileSize(item.fileSize);
        const uploadTime = new Date(item.uploadTime).toLocaleString('zh-CN');
        
        html += `
            <div class="result-item">
                <div class="result-header">
                    <h3 class="result-title">
                        <i class="fas fa-file"></i>
                        ${item.fileName}
                    </h3>
                </div>
                
                <div class="result-meta">
                    <span><i class="fas fa-hdd"></i> ${fileSize}</span>
                    <span><i class="fas fa-user"></i> ${item.username}</span>
                    <span><i class="fas fa-clock"></i> ${uploadTime}</span>
                    <span><i class="fas fa-download"></i> ${item.downloadCount} 次下载</span>
                </div>
                
                <div class="result-actions">
                    <button class="btn btn-primary btn-circle" title="下载" onclick="downloadShare('${item.shareCode}')">
                        <i class="fas fa-download"></i>
                    </button>
                    <button class="btn btn-success btn-circle" title="保存到我的网盘" onclick="saveToMyDisk('${item.shareCode}')">
                        <i class="fas fa-save"></i>
                    </button>
                </div>
            </div>
        `;
    });
    
    container.innerHTML = html;
}

// 下载分享文件
function downloadShare(shareCode) {
    window.location.href = `/api/share/download/${shareCode}`;
}

// 保存到我的网盘
function saveToMyDisk(shareCode) {
    // 检查用户是否已登录
    const user = getCurrentUser();
    if (!user) {
        alert('请先登录后再保存文件');
        window.location.href = '/login.html';
        return;
    }
    
    // 发送请求保存文件
    makeRequest('/api/share/save', 'POST', {
        shareCode: shareCode,
        userId: user.id
    })
    .then(response => {
        console.log('保存响应:', response);
        
        if (response.success) {
            alert('文件已保存到您的网盘');
            
            // 询问用户是否前往查看
            if (confirm('文件已保存到您的网盘，是否前往查看？')) {
                window.location.href = '/index.html';
            }
        } else {
            alert(response.message || '保存失败，请重试');
        }
    })
    .catch(error => {
        console.error('保存失败:', error);
        alert('保存失败，请重试');
    });
}
