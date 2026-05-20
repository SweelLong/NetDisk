document.addEventListener('DOMContentLoaded', function() {
    // 更新导航栏显示
    updateNavDisplay();
    
    // 加载文件列表（仅对已登录用户）
    loadFilesForTransfer();
    
    // 绑定按钮事件
    document.getElementById('initiateTransferBtn').addEventListener('click', initiateTransfer);
    document.getElementById('receiveTransferBtn').addEventListener('click', receiveTransfer);
    
    // 监听用户状态变化
    window.addEventListener('userUpdated', function(e) {
        updateNavDisplay();
        loadFilesForTransfer();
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

// 加载文件列表用于传输
function loadFilesForTransfer() {
    const user = getCurrentUser();
    const fileSelect = document.getElementById('syncTransferFileSelect');
    
    if (!user) {
        fileSelect.innerHTML = '<option value="">请先登录</option>';
        fileSelect.disabled = true;
        return;
    }
    
    fileSelect.innerHTML = '<option value="">请选择文件</option>';
    fileSelect.disabled = false;
    
    // 加载用户文件列表
    makeRequest('/api/files', 'GET', null, {
        'userId': user.id
    }).then(response => {
        if (response.success) {
            const files = response.data;
            files.forEach(file => {
                if (!file.isDirectory) { // 只显示文件，不显示文件夹
                    const option = document.createElement('option');
                    option.value = file.id;
                    option.textContent = file.fileName;
                    fileSelect.appendChild(option);
                }
            });
        } else {
            console.error('加载文件失败:', response.message);
        }
    }).catch(error => {
        console.error('加载文件失败:', error);
    });
}

// 发起传输
function initiateTransfer() {
    const fileId = document.getElementById('syncTransferFileSelect').value;
    const user = getCurrentUser();
    
    if (!fileId) {
        showTransferResult('请选择要传输的文件', 'error');
        return;
    }
    
    if (!user) {
        showTransferResult('用户未登录', 'error');
        return;
    }
    
    const userId = user.id;
    
    // 显示加载状态
    document.getElementById('syncTransferLoading').style.display = 'block';
    document.getElementById('syncTransferResult').style.display = 'none';
    document.getElementById('transferCodeDisplay').style.display = 'none';
    
    // 发起传输请求
    makeRequest('/api/sync-transfer/initiate', 'POST', {
        userId: userId,
        fileId: fileId
    })
    .then(response => {
        document.getElementById('syncTransferLoading').style.display = 'none';
        
        if (response.success) {
            // 后端返回的数据在data字段中
            const transferCode = response.data ? response.data.transferCode : response.transferCode;
            const fileName = response.data ? response.data.fileName : response.fileName;
            
            document.getElementById('transferCodeDisplay').textContent = transferCode;
            document.getElementById('transferCodeDisplay').style.display = 'block';
            
            showTransferResult(`传输已发起，文件：${fileName}，传输码：${transferCode}，请分享给接收者`, 'success');
        } else {
            showTransferResult(response.message || '发起传输失败', 'error');
        }
    })
    .catch(error => {
        document.getElementById('syncTransferLoading').style.display = 'none';
        showTransferResult('发起传输失败: ' + error.message, 'error');
    });
}

// 接收传输
function receiveTransfer() {
    const transferCode = document.getElementById('inputTransferCode').value.trim();
    const user = getCurrentUser();
    
    if (!transferCode) {
        showReceiveResult('请输入传输码', 'error');
        return;
    }
    
    if (!user) {
        showReceiveResult('请先登录', 'error');
        return;
    }
    
    const userId = user.id;
    
    // 显示加载状态
    document.getElementById('receiveLoading').style.display = 'block';
    document.getElementById('receiveResult').style.display = 'none';
    
    // 发起接收请求
    makeRequest('/api/sync-transfer/receive', 'POST', {
        transferCode: transferCode,
        userId: userId
    })
    .then(response => {
        document.getElementById('receiveLoading').style.display = 'none';
        
        if (response.success) {
            showReceiveResult('文件接收成功！', 'success');
            document.getElementById('inputTransferCode').value = '';
        } else {
            showReceiveResult(response.message || '接收文件失败', 'error');
        }
    })
    .catch(error => {
        document.getElementById('receiveLoading').style.display = 'none';
        showReceiveResult('接收文件失败: ' + error.message, 'error');
    });
}

// 显示传输结果
function showTransferResult(message, type) {
    const resultEl = document.getElementById('syncTransferResult');
    resultEl.innerHTML = `
        <div class="${type === 'success' ? 'success-message show' : 'error-message show'}">
            <i class="fas ${type === 'success' ? 'fa-check-circle' : 'fa-exclamation-circle'}"></i>
            ${message}
        </div>
    `;
    resultEl.style.display = 'block';
}

// 显示接收结果
function showReceiveResult(message, type) {
    const resultEl = document.getElementById('receiveResult');
    resultEl.innerHTML = `
        <div class="${type === 'success' ? 'success-message show' : 'error-message show'}">
            <i class="fas ${type === 'success' ? 'fa-check-circle' : 'fa-exclamation-circle'}"></i>
            ${message}
        </div>
    `;
    resultEl.style.display = 'block';
}
