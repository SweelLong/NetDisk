// 分享页面主脚本
document.addEventListener('DOMContentLoaded', function() {
    console.log('分享页面加载完成');
    
    // 提取分享码
    let shareCode = extractShareCode();
    
    if (!shareCode) {
        displayError('无效的分享链接');
        return;
    }
    
    console.log('分享码:', shareCode);
    
    // 获取分享信息
    fetchShareInfo(shareCode);
    
    // 绑定密码验证事件
    bindPasswordModalEvents(shareCode);
});

// 从URL中提取分享码
function extractShareCode() {
    // 1. 从路径中提取 /share/{shareCode}
    const path = window.location.pathname;
    const pathMatch = path.match(/\/share\/(\w+)/);
    if (pathMatch) {
        return pathMatch[1];
    }
    
    // 2. 从查询参数中获取
    const urlParams = new URLSearchParams(window.location.search);
    return urlParams.get('shareCode');
}

// 获取分享信息
function fetchShareInfo(shareCode) {
    const contentDiv = document.getElementById('shareContent');
    contentDiv.innerHTML = '<div class="loading"><i class="fas fa-spinner fa-spin"></i><p>正在加载分享信息...</p></div>';
    
    makeRequest(`/api/share/info/${shareCode}`, 'GET')
        .then(response => {
            console.log('分享信息响应:', response);
            console.log('response.success:', response.success);
            console.log('response.data:', response.data);
            console.log('response.status:', response.status);
            
            // 处理响应数据
            if (response.success) {
                // 成功获取分享信息（无密码）
                const data = response.data || response;
                console.log('显示文件信息:', data);
                displayShareInfo(data, shareCode);
            } else if (response.status === 401 || (response.message && response.message.includes('密码'))) {
                // 需要密码
                console.log('需要密码验证');
                openPasswordModal(shareCode);
            } else if (response.status === 404) {
                displayError('分享不存在');
            } else if (response.status === 410) {
                displayError('分享已过期');
            } else {
                displayError(response.message || '获取分享信息失败');
            }
        })
        .catch(error => {
            console.error('获取分享信息失败:', error);
            displayError('网络错误，请稍后重试');
        });
}

// 显示分享信息
function displayShareInfo(fileData, shareCode) {
    console.log('displayShareInfo 接收到的数据:', fileData);
    
    const contentDiv = document.getElementById('shareContent');
    
    // 确保fileData不为空
    if (!fileData) {
        displayError('无法获取文件信息');
        return;
    }
    
    // 格式化文件大小
    const fileSize = fileData.fileSize ? formatFileSize(fileData.fileSize) : '未知';
    
    // 格式化过期时间
    let expireTime = '永久有效';
    if (fileData.expireTime) {
        const date = new Date(fileData.expireTime);
        expireTime = date.toLocaleString('zh-CN');
    }
    
    // 文件类型图标
    const fileIcon = fileData.isFolder ? 'fa-folder' : 'fa-file';
    
    const fileName = fileData.fileName || '未知文件';
    const username = fileData.username || '未知用户';
    const downloadCount = fileData.downloadCount || 0;
    
    console.log('准备显示: fileName=' + fileName + ', fileSize=' + fileSize + ', username=' + username);
    
    contentDiv.innerHTML = `
        <div class="file-share-card">
            <div class="file-icon">
                <i class="fas ${fileIcon}"></i>
            </div>
            <h2>${fileName}</h2>
            
            <div class="file-info">
                <div class="file-info-item">
                    <i class="fas fa-file-alt"></i>
                    <span class="label">文件名：</span>
                    <span class="value">${fileName}</span>
                </div>
                <div class="file-info-item">
                    <i class="fas fa-hdd"></i>
                    <span class="label">文件大小：</span>
                    <span class="value">${fileSize}</span>
                </div>
                <div class="file-info-item">
                    <i class="fas fa-user"></i>
                    <span class="label">分享者：</span>
                    <span class="value">${username}</span>
                </div>
                <div class="file-info-item">
                    <i class="fas fa-clock"></i>
                    <span class="label">失效时间：</span>
                    <span class="value">${expireTime}</span>
                </div>
                <div class="file-info-item">
                    <i class="fas fa-download"></i>
                    <span class="label">下载次数：</span>
                    <span class="value">${downloadCount} 次</span>
                </div>
            </div>
            
            <div class="file-actions">
                <button class="download-btn" onclick="downloadFile('${shareCode}', ${fileData.isFolder})">
                    <i class="fas fa-download"></i>
                </button>
                <button class="download-btn" onclick="saveToMyDisk('${shareCode}')">
                    <i class="fas fa-save"></i>
                </button>
            </div>
        </div>
    `;
}

// 显示错误信息
function displayError(message) {
    const contentDiv = document.getElementById('shareContent');
    contentDiv.innerHTML = `
        <div class="file-share-card">
            <div class="file-icon" style="color: #e74c3c;">
                <i class="fas fa-exclamation-circle"></i>
            </div>
            <h2>无法访问分享</h2>
            <div class="error-message">
                <i class="fas fa-times-circle"></i> ${message}
            </div>
            <a href="/index.html" class="download-btn">
                <i class="fas fa-home"></i>
            </a>
        </div>
    `;
}

// 下载文件
function downloadFile(shareCode, isFolder) {
    if (isFolder) {
        // 文件夹下载，显示提示
        const btn = event.target.closest('button');
        const originalHtml = btn.innerHTML;
        btn.innerHTML = '<i class="fas fa-spinner fa-spin"></i>';
        btn.disabled = true;
        
        // 请求生成ZIP
        window.location.href = `/api/share/download/${shareCode}`;
        
        // 恢复按钮状态
        setTimeout(() => {
            btn.innerHTML = originalHtml;
            btn.disabled = false;
        }, 3000);
    } else {
        // 普通文件直接下载
        window.location.href = `/api/share/download/${shareCode}`;
    }
}

// 打开密码验证对话框
function openPasswordModal(shareCode) {
    const contentDiv = document.getElementById('shareContent');
    contentDiv.innerHTML = `
        <div class="file-share-card">
            <div class="file-icon">
                <i class="fas fa-lock"></i>
            </div>
            <h2>此分享受密码保护</h2>
            <p style="color: #6c757d; margin-bottom: 20px;">请输入密码以查看分享内容</p>
        </div>
    `;
    
    document.getElementById('passwordModal').style.display = 'block';
    document.getElementById('passwordInput').focus();
}

// 关闭密码验证对话框
function closePasswordModal() {
    document.getElementById('passwordModal').style.display = 'none';
}

// 验证密码
function verifyPassword(shareCode) {
    const password = document.getElementById('passwordInput').value;
    const errorDiv = document.getElementById('passwordError');
    
    if (!password.trim()) {
        errorDiv.innerHTML = '<i class="fas fa-exclamation-triangle"></i> 请输入密码';
        return;
    }
    
    errorDiv.innerHTML = '<span style="color: #3498db;"><i class="fas fa-spinner fa-spin"></i> 正在验证...</span>';
    
    makeRequest('/api/share/verify', 'POST', {
        shareCode: shareCode,
        password: password
    })
    .then(response => {
        console.log('密码验证响应:', response);
        
        const data = response.data || response;
        
        if (response.success && data) {
            // 验证成功
            closePasswordModal();
            displayShareInfo(data, shareCode);
        } else {
            errorDiv.innerHTML = '<i class="fas fa-times-circle"></i> ' + (response.message || '密码错误');
        }
    })
    .catch(error => {
        console.error('验证失败:', error);
        errorDiv.innerHTML = '<i class="fas fa-exclamation-circle"></i> 验证失败，请重试';
    });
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
    
    const userId = user.id;
    
    // 显示保存提示
    const saveBtn = document.querySelector('.save-btn');
    const originalHtml = saveBtn.innerHTML;
    saveBtn.innerHTML = '<i class="fas fa-spinner fa-spin"></i> 保存中...';
    saveBtn.disabled = true;
    
    // 发送请求保存文件
    makeRequest('/api/share/save', 'POST', {
        shareCode: shareCode,
        userId: userId
    })
    .then(response => {
        console.log('保存响应:', response);
        
        if (response.success) {
            saveBtn.innerHTML = '<i class="fas fa-check"></i> 保存成功';
            setTimeout(() => {
                saveBtn.innerHTML = originalHtml;
                saveBtn.disabled = false;
                
                // 提示用户并跳转到我的网盘
                if (confirm('文件已保存到您的网盘，是否前往查看？')) {
                    window.location.href = '/index.html';
                }
            }, 1000);
        } else {
            saveBtn.innerHTML = originalHtml;
            saveBtn.disabled = false;
            alert(response.message || '保存失败，请重试');
        }
    })
    .catch(error => {
        console.error('保存失败:', error);
        saveBtn.innerHTML = originalHtml;
        saveBtn.disabled = false;
        alert('保存失败，请重试');
    });
}

// 绑定密码验证事件
function bindPasswordModalEvents(shareCode) {
    // 关闭按钮
    const closeBtn = document.querySelector('#passwordModal .close');
    if (closeBtn) {
        closeBtn.onclick = closePasswordModal;
    }
    
    // 验证按钮
    const verifyBtn = document.getElementById('verifyPasswordBtn');
    if (verifyBtn) {
        verifyBtn.onclick = () => verifyPassword(shareCode);
    }
    
    // 回车键验证
    const passwordInput = document.getElementById('passwordInput');
    if (passwordInput) {
        passwordInput.onkeypress = (e) => {
            if (e.key === 'Enter') {
                verifyPassword(shareCode);
            }
        };
        
        // 为密码输入框添加事件监听器，当用户开始输入时隐藏错误信息
        passwordInput.addEventListener('input', function() {
            const errorDiv = document.getElementById('passwordError');
            if (errorDiv) {
                errorDiv.innerHTML = '';
                errorDiv.classList.remove('show');
            }
        });
    }
    
    // 点击模态框外部关闭
    window.onclick = (event) => {
        const modal = document.getElementById('passwordModal');
        if (event.target === modal) {
            closePasswordModal();
        }
    };
}


