// Global variables
let currentPath = '/';
let isFileListLoading = false; // 添加加载状态标识

// 页面加载完成后初始化
document.addEventListener('DOMContentLoaded', function() {
    checkLogin();
    loadUserInfo();
    loadFileList();
    setupEventListeners();
    
    // 更新导航栏显示
    updateNavDisplay();
});

// 更新导航栏显示
function updateNavDisplay() {
    const user = getCurrentUser();
    const loginLink = document.getElementById('loginLink');
    const logoutLink = document.getElementById('logoutLink');
    const adminLink = document.getElementById('admin-link');
    
    if (user) {
        // 用户已登录
        if (loginLink) loginLink.style.display = 'none';
        if (logoutLink) logoutLink.style.display = 'list-item';
        
        // 检查用户角色，如果是管理员则显示管理后台链接
        if (user.role === 'admin' || user.isAdmin) {
            if (adminLink) adminLink.style.display = 'list-item';
        } else {
            if (adminLink) adminLink.style.display = 'none';
        }
    } else {
        // 用户未登录
        if (loginLink) loginLink.style.display = 'list-item';
        if (logoutLink) logoutLink.style.display = 'none';
        if (adminLink) adminLink.style.display = 'none';
    }
}

// 检查用户登录状态
function checkLogin() {
    if (!isLoggedIn()) {
        window.location.href = 'login.html';
        return;
    }
    currentUser = getCurrentUser();
    if (!currentUser) {
        alert('无法获取用户信息，请重新登录');
        logout();
        return;
    }
}

// 设置事件监听器
function setupEventListeners() {
    // 确保元素存在后再添加事件监听器
    const uploadBtn = document.getElementById('uploadBtn');
    const fileInput = document.getElementById('fileInput');
    const folderInput = document.getElementById('folderInput');
    const createFolderBtn = document.getElementById('createFolderBtn');
    
    if (uploadBtn) uploadBtn.addEventListener('click', handleFileUpload);
    if (fileInput) fileInput.addEventListener('change', handleFileSelection);
    if (folderInput) folderInput.addEventListener('change', handleFolderSelection);
    if (createFolderBtn) createFolderBtn.addEventListener('click', showCreateFolderModal);
    
    // 分享相关
    const shareModal = document.getElementById('shareModal');
    if (shareModal) {
        shareModal.addEventListener('click', function(e) {
            if (e.target === this) {
                closeModal('shareModal');
            }
        });
        
        const shareCloseBtn = shareModal.querySelector('.close');
        if (shareCloseBtn) {
            shareCloseBtn.addEventListener('click', function() {
                closeModal('shareModal');
            });
        }
        
        const confirmShareBtn = document.getElementById('confirmShareBtn');
        if (confirmShareBtn) {
            confirmShareBtn.addEventListener('click', handleShareFile);
        }
    }
    
    // 新建文件夹相关
    const createFolderModal = document.getElementById('createFolderModal');
    if (createFolderModal) {
        createFolderModal.addEventListener('click', function(e) {
            if (e.target === this) {
                closeModal('createFolderModal');
            }
        });
        
        const createFolderClose = createFolderModal.querySelector('.close');
        if (createFolderClose) {
            createFolderClose.addEventListener('click', function() {
                closeModal('createFolderModal');
            });
        }
        
        const confirmCreateFolderBtn = document.getElementById('confirmCreateFolderBtn');
        if (confirmCreateFolderBtn) {
            confirmCreateFolderBtn.addEventListener('click', createFolder);
        }
    }
    
    // 重命名相关
    const renameModal = document.getElementById('renameModal');
    if (renameModal) {
        renameModal.addEventListener('click', function(e) {
            if (e.target === this) {
                closeModal('renameModal');
            }
        });
        
        const renameClose = renameModal.querySelector('.close');
        if (renameClose) {
            renameClose.addEventListener('click', function() {
                closeModal('renameModal');
            });
        }
        
        const confirmRenameBtn = document.getElementById('confirmRenameBtn');
        if (confirmRenameBtn) {
            confirmRenameBtn.addEventListener('click', handleRenameFile);
        }
    }
    
    // 移动文件相关
    const moveFileModal = document.getElementById('moveFileModal');
    if (moveFileModal) {
        moveFileModal.addEventListener('click', function(e) {
            if (e.target === this) {
                closeModal('moveFileModal');
            }
        });
        
        const moveFileClose = moveFileModal.querySelector('.close');
        if (moveFileClose) {
            moveFileClose.addEventListener('click', function() {
                closeModal('moveFileModal');
            });
        }
        
        const confirmMoveFileBtn = document.getElementById('confirmMoveFileBtn');
        if (confirmMoveFileBtn) {
            confirmMoveFileBtn.addEventListener('click', handleMoveFile);
        }
    }
    
    // 失效时间选项
    const expireOption = document.getElementById('expireOption');
    if (expireOption) {
        expireOption.addEventListener('change', function() {
            const customGroup = document.getElementById('customExpireGroup');
            const customInput = document.getElementById('customExpireTime');
            
            if (this.value === 'custom') {
                if (customGroup) customGroup.style.display = 'block';
                
                if (customInput) {
                    // 设置最小时间为当前时间
                    const now = new Date();
                    const year = now.getFullYear();
                    const month = String(now.getMonth() + 1).padStart(2, '0');
                    const day = String(now.getDate()).padStart(2, '0');
                    const hours = String(now.getHours()).padStart(2, '0');
                    const minutes = String(now.getMinutes()).padStart(2, '0');
                    customInput.min = `${year}-${month}-${day}T${hours}:${minutes}`;
                }
            } else {
                if (customGroup) customGroup.style.display = 'none';
            }
        });
    }
}

// 处理文件选择
function handleFileSelection(event) {
    const files = Array.from(event.target.files);
    if (files.length > 0) {
        const fileNames = files.map(file => file.name).join(', ');
        document.getElementById('selectedFiles').textContent = `已选择: ${fileNames}`;
    }
}

// 处理文件夹选择
function handleFolderSelection(event) {
    const files = Array.from(event.target.files);
    if (files.length > 0) {
        const folderNames = [...new Set(files.map(file => file.webkitRelativePath.split('/')[0]))].join(', ');
        document.getElementById('selectedFiles').textContent = `已选择文件夹: ${folderNames}`;
    }
}

// 上传文件
function handleFileUpload() {
    const fileInput = document.getElementById('fileInput');
    const folderInput = document.getElementById('folderInput');
    const files = fileInput.files;
    const folders = folderInput.files;
    
    if (files.length === 0 && folders.length === 0) {
        alert('请先选择文件或文件夹');
        return;
    }
    
    // 如果选择了文件夹，优先上传文件夹
    if (folders.length > 0) {
        uploadFolder(folders);
    } else {
        uploadFiles(files);
    }
}

// 上传文件
function uploadFiles(files) {
    // 显示上传进度（只显示一次）
    showUploadProgress();
    
    // 使用Promise.all来处理所有上传请求
    const uploadPromises = [];
    
    for (let i = 0; i < files.length; i++) {
        const file = files[i];
        const formData = new FormData();
        formData.append('file', file);
        formData.append('fileName', file.name);
        formData.append('fileSize', file.size);
        formData.append('parentPath', currentPath);
        
        // 创建上传Promise
        const uploadPromise = fetch('/api/files/upload', {
            method: 'POST',
            body: formData,
            headers: {
                'userId': currentUser.id
            }
        })
        .then(response => response.json())
        .then(data => {
            if (data.success === true) {
                console.log('文件上传成功:', file.name);
            } else {
                console.error('文件上传失败:', file.name, data.message || data.data);
                alert(`文件 ${file.name} 上传失败: ${data.message || data.data || '未知错误'}`);
            }
        })
        .catch(error => {
            console.error('上传错误:', file.name, error);
            alert(`文件 ${file.name} 上传出错: ${error.message}`);
        });
        
        uploadPromises.push(uploadPromise);
    }
    
    // 等待所有上传完成，然后隐藏进度条并刷新文件列表
    Promise.all(uploadPromises)
        .then(() => {
            hideUploadProgress(); // 隐藏上传进度
            loadFileList(); // 刷新文件列表
            // 显示成功消息
            alert(`成功上传了 ${files.length} 个文件`);
        })
        .catch(error => {
            console.error('批量上传错误:', error);
            hideUploadProgress(); // 即使出错也要隐藏进度条
        });
}

// 上传文件夹
function uploadFolder(files) {
    const formData = new FormData();
    
    // 添加所有文件到FormData
    for (let i = 0; i < files.length; i++) {
        const file = files[i];
        // 创建一个新的File对象，使用webkitRelativePath作为文件名
        const newFile = new File([file], file.webkitRelativePath, { type: file.type });
        formData.append('files', newFile);  // 发送文件，使用相对路径作为文件名
    }
    formData.append('parentPath', currentPath);
    
    // 显示上传进度
    showUploadProgress();
    
    fetch('/api/files/upload/folder', {
        method: 'POST',
        body: formData,
        headers: {
            'userId': currentUser.id
        }
    })
    .then(response => response.json())
    .then(data => {
        if (data.success === true) {
            console.log('文件夹上传成功');
            alert('文件夹上传成功');
        } else {
            console.error('文件夹上传失败:', data.message || data.data);
            alert('上传失败: ' + (data.message || data.data || '未知错误'));
        }
    })
    .catch(error => {
        console.error('上传错误:', error);
        alert('上传出错: ' + error.message);
    })
    .finally(() => {
        hideUploadProgress(); // 无论成功还是失败，都要隐藏进度条
        loadFileList(); // 刷新文件列表
    });
}

// 显示上传进度条
function showUploadProgress() {
    document.getElementById('uploadProgress').style.display = 'block';
    document.getElementById('uploadPercent').textContent = '0%';
    document.getElementById('uploadStatus').textContent = '正在上传...';
    document.getElementById('uploadBar').style.width = '0%';
}

// 隐藏上传进度条
function hideUploadProgress() {
    document.getElementById('uploadProgress').style.display = 'none';
}

// 加载文件列表
function loadFileList() {
    console.log('开始加载文件列表，当前路径:', currentPath, '当前用户:', currentUser);
    
    if (!currentUser || !currentUser.id) {
        console.error('用户未登录或用户信息不完整');
        alert('请先登录');
        window.location.href = 'login.html';
        return;
    }
    
    // 设置加载状态，防止重复请求
    if (isFileListLoading) {
        console.log('文件列表正在加载中，请稍候...');
        return;
    }
    
    isFileListLoading = true;
    
    // 显示加载提示
    const fileList = document.getElementById('fileList');
    if (fileList) {
        fileList.innerHTML = '<tr><td colspan="4" style="text-align: center; padding: 20px;">正在加载文件列表...</td></tr>';
    }
    
    const apiUrl = `/api/files?path=${encodeURIComponent(currentPath)}`;
    console.log('请求API:', apiUrl);
    
    fetch(apiUrl, {
        method: 'GET',
        headers: {
            'userId': currentUser.id
        }
    })
        .then(response => {
            console.log('API响应状态:', response.status);
            if (!response.ok) {
                throw new Error(`HTTP error! status: ${response.status}`);
            }
            return response.json();
        })
        .then(data => {
            console.log('API响应数据:', data);
            if (data && data.success) {
                console.log('API返回文件数量:', data.data ? data.data.length : 0);
                renderFileList(data.data || []);
                updateCurrentPathDisplay();
            } else {
                console.error('获取文件列表失败:', data ? data.message : '未知错误');
                if (fileList) {
                    fileList.innerHTML = '<tr><td colspan="4" style="text-align: center; padding: 20px; color: #e74c3c;">获取文件列表失败</td></tr>';
                }
                alert('获取文件列表失败: ' + (data ? data.message : '未知错误'));
            }
        })
        .catch(error => {
            console.error('加载文件列表错误:', error);
            if (fileList) {
                fileList.innerHTML = '<tr><td colspan="4" style="text-align: center; padding: 20px; color: #e74c3c;">加载文件列表出错: ' + error.message + '</td></tr>';
            }
            alert('加载文件列表出错: ' + error.message);
        })
        .finally(() => {
            // 重置加载状态
            isFileListLoading = false;
            console.log('文件列表加载完成');
        });
}

// 渲染文件列表
function renderFileList(files) {
    const fileList = document.getElementById('fileList');
    fileList.innerHTML = '';
    
    console.log('开始渲染文件列表，文件数量:', files ? files.length : 0);
    
    if (!files || files.length === 0) {
        fileList.innerHTML = '<tr><td colspan="4">当前目录为空</td></tr>';
        return;
    }
    
    files.forEach(file => {
        try {
            console.log('处理文件:', file);
            
            const row = document.createElement('tr');
            
            // 文件图标 - 添加安全检查
            let icon = 'fa-file';
            if (file.isDirectory) {
                icon = 'fa-folder';
            } else {
                const fileType = file.fileType ? file.fileType.toLowerCase() : '';
                if (['jpg', 'jpeg', 'png', 'gif', 'bmp', 'webp'].includes(fileType)) {
                    icon = 'fa-file-image';
                } else if (['mp4', 'avi', 'mkv', 'mov', 'wmv'].includes(fileType)) {
                    icon = 'fa-file-video';
                } else if (['mp3', 'wav', 'flac', 'aac'].includes(fileType)) {
                    icon = 'fa-file-audio';
                } else if (['pdf'].includes(fileType)) {
                    icon = 'fa-file-pdf';
                } else if (['doc', 'docx'].includes(fileType)) {
                    icon = 'fa-file-word';
                } else if (['xls', 'xlsx'].includes(fileType)) {
                    icon = 'fa-file-excel';
                } else if (['ppt', 'pptx'].includes(fileType)) {
                    icon = 'fa-file-powerpoint';
                } else if (['txt', 'md', 'rtf'].includes(fileType)) {
                    icon = 'fa-file-alt';
                }
            }
            
            // 创建表格行的HTML内容 - 使用安全的数据访问
            const fileName = file.fileName || '未知文件';
            const fileSize = file.isDirectory ? '-' : formatFileSize(file.fileSize || 0);
            const uploadTime = formatDate(file.uploadTime || 0);
            
            row.innerHTML = `
                <td>
                    <i class="fas ${icon}"></i>
                    <span class="file-name">${fileName}</span>
                </td>
                <td>${fileSize}</td>
                <td>${uploadTime}</td>
                <td class="action-buttons"></td>
            `;
            
            // 创建操作按钮容器
            const actionCell = row.querySelector('.action-buttons');
            if (!actionCell) {
                console.error('无法找到action-buttons元素');
                return;
            }
            
            // 根据文件类型添加不同的操作按钮
            if (file.isDirectory) {
                // 文件夹操作按钮
                const openBtn = document.createElement('button');
                openBtn.className = 'btn btn-primary btn-circle';
                openBtn.innerHTML = '<i class="fas fa-folder-open"></i>';
                openBtn.title = '打开';
                openBtn.onclick = () => openDirectory(file.id, fileName, file.filePath || '');
                
                // 添加文件夹下载按钮
                const downloadBtn = document.createElement('a');
                downloadBtn.className = 'btn btn-primary btn-circle';
                downloadBtn.href = `/api/files/download-folder?path=${encodeURIComponent(file.filePath)}&userId=${currentUser.id}`;
                downloadBtn.download = '';
                downloadBtn.innerHTML = '<i class="fas fa-download"></i>';
                downloadBtn.title = '下载';
                actionCell.appendChild(downloadBtn);
                
                // 添加分享按钮，允许文件夹分享
                if (file.isShared) {
                    const sharedBtn = document.createElement('button');
                    sharedBtn.className = 'btn btn-info btn-circle';
                    sharedBtn.innerHTML = '<i class="fas fa-link"></i>';
                    sharedBtn.title = '已分享';
                    sharedBtn.onclick = () => showShareResult(file.id);
                    actionCell.appendChild(sharedBtn);
                } else {
                    const shareBtn = document.createElement('button');
                    shareBtn.className = 'btn btn-success btn-circle';
                    shareBtn.innerHTML = '<i class="fas fa-share-alt"></i>';
                    shareBtn.title = '分享';
                    shareBtn.onclick = () => showShareModal(file.id);
                    actionCell.appendChild(shareBtn);
                }
                
                const renameBtn = document.createElement('button');
                renameBtn.className = 'btn btn-warning btn-circle';
                renameBtn.innerHTML = '<i class="fas fa-edit"></i>';
                renameBtn.title = '重命名';
                renameBtn.onclick = () => showRenameModal(file.id, fileName, true);
                
                const deleteBtn = document.createElement('button');
                deleteBtn.className = 'btn btn-danger btn-circle';
                deleteBtn.innerHTML = '<i class="fas fa-trash"></i>';
                deleteBtn.title = '删除';
                deleteBtn.onclick = () => deleteFile(file.id, fileName, true);
                
                actionCell.appendChild(openBtn);
                actionCell.appendChild(renameBtn);
                actionCell.appendChild(deleteBtn);
            } else {
                // 文件操作按钮 - 只显示图标
                if (file.downloadUrl) {
                    const downloadBtn = document.createElement('a');
                    downloadBtn.className = 'btn btn-primary btn-circle';
                    downloadBtn.href = file.downloadUrl;
                    downloadBtn.download = '';
                    downloadBtn.innerHTML = '<i class="fas fa-download"></i>';
                    downloadBtn.title = '下载';
                    actionCell.appendChild(downloadBtn);
                }
                
                if (file.isShared) {
                    const sharedBtn = document.createElement('button');
                    sharedBtn.className = 'btn btn-info btn-circle';
                    sharedBtn.innerHTML = '<i class="fas fa-link"></i>';
                    sharedBtn.title = '已分享';
                    sharedBtn.onclick = () => showShareResult(file.id);
                    actionCell.appendChild(sharedBtn);
                } else {
                    const shareBtn = document.createElement('button');
                    shareBtn.className = 'btn btn-success btn-circle';
                    shareBtn.innerHTML = '<i class="fas fa-share-alt"></i>';
                    shareBtn.title = '分享';
                    shareBtn.onclick = () => showShareModal(file.id);
                    actionCell.appendChild(shareBtn);
                }
                
                const renameBtn = document.createElement('button');
                renameBtn.className = 'btn btn-warning btn-circle';
                renameBtn.innerHTML = '<i class="fas fa-edit"></i>';
                renameBtn.title = '重命名';
                renameBtn.onclick = () => showRenameModal(file.id, fileName, false);
                actionCell.appendChild(renameBtn);
                
                const moveBtn = document.createElement('button');
                moveBtn.className = 'btn btn-secondary btn-circle';
                moveBtn.innerHTML = '<i class="fas fa-exchange-alt"></i>';
                moveBtn.title = '移动';
                moveBtn.onclick = () => showMoveFileModal(file.id);
                actionCell.appendChild(moveBtn);
                
                const deleteBtn = document.createElement('button');
                deleteBtn.className = 'btn btn-danger btn-circle';
                deleteBtn.innerHTML = '<i class="fas fa-trash"></i>';
                deleteBtn.title = '删除';
                deleteBtn.onclick = () => deleteFile(file.id, fileName, false);
                actionCell.appendChild(deleteBtn);
            }
            
            fileList.appendChild(row);
        } catch (error) {
            console.error('渲染文件项时出错:', error, '文件数据:', file);
        }
    });
    
    console.log('文件列表渲染完成');
}

// 更新当前路径显示
function updateCurrentPathDisplay() {
    document.getElementById('currentDirectory').textContent = currentPath;
}

// 打开目录
function openDirectory(fileId, fileName, filePath) {
    currentPath = filePath;
    loadFileList();
}

// 返回上一级
function goBack() {
    if (currentPath === '/' || currentPath === '') {
        return; // 已经在根目录
    }
    
    // 获取上级目录路径
    const pathParts = currentPath.split('/');
    pathParts.pop(); // 移除当前目录名
    const parentPath = pathParts.join('/') || '/';
    
    currentPath = parentPath;
    loadFileList();
}

// 显示创建文件夹模态框
function showCreateFolderModal() {
    document.getElementById('createFolderModal').style.display = 'block';
    document.getElementById('folderNameInput').value = '';
}

// 创建文件夹
function createFolder() {
    const folderName = document.getElementById('folderNameInput').value.trim();
    
    if (!folderName) {
        alert('请输入文件夹名称');
        return;
    }
    
    const requestData = {
        folderName: folderName,
        parentPath: currentPath
    };
    
    fetch('/api/files/createFolder', {
        method: 'POST',
        headers: {
            'Content-Type': 'application/json',
            'userId': currentUser.id
        },
        body: JSON.stringify(requestData)
    })
    .then(response => response.json())
    .then(data => {
        if (data.success) {
            console.log('文件夹创建成功');
            closeModal('createFolderModal');
            loadFileList(); // 刷新文件列表
        } else {
            console.error('创建文件夹失败:', data.message);
            alert('创建文件夹失败: ' + data.message);
        }
    })
    .catch(error => {
        console.error('创建文件夹错误:', error);
        alert('创建文件夹出错: ' + error.message);
    });
}

// 显示分享模态框
function showShareModal(fileId) {
    document.getElementById('shareModal').style.display = 'block';
    
    // 设置文件ID到模态框属性中
    document.getElementById('shareModal').setAttribute('data-file-id', fileId);
    
    // 重置表单
    document.getElementById('sharePassword').value = '';
    document.getElementById('expireOption').value = '0';
    document.getElementById('customExpireTime').value = '';
    document.getElementById('allowSearch').checked = true;
    document.getElementById('customExpireGroup').style.display = 'none';
    document.getElementById('shareForm').style.display = 'block';
    document.getElementById('shareResult').style.display = 'none';
}

// 处理分享文件
function handleShareFile() {
    const fileId = document.getElementById('shareModal').getAttribute('data-file-id');
    const password = document.getElementById('sharePassword').value;
    const expireOption = document.getElementById('expireOption').value;
    const allowSearch = document.getElementById('allowSearch').checked;
    
    let expireTime = null;
    if (expireOption === '1') {
        expireTime = Date.now() + 24 * 60 * 60 * 1000; // 1天
    } else if (expireOption === '7') {
        expireTime = Date.now() + 7 * 24 * 60 * 60 * 1000; // 7天
    } else if (expireOption === '30') {
        expireTime = Date.now() + 30 * 24 * 60 * 60 * 1000; // 30天
    } else if (expireOption === 'custom') {
        const customTime = document.getElementById('customExpireTime').value;
        if (customTime) {
            expireTime = new Date(customTime).getTime();
        }
    }
    
    const requestData = {
        fileId: parseInt(fileId),
        password: password || null,
        expireTime: expireTime,
        allowSearch: allowSearch
    };
    
    fetch('/api/share/create', {
        method: 'POST',
        headers: {
            'Content-Type': 'application/json',
            'userId': currentUser.id
        },
        body: JSON.stringify(requestData)
    })
    .then(response => response.json())
    .then(data => {
        if (data.success) {
            showShareResult(parseInt(fileId), data.shareCode);
        } else {
            console.error('分享失败:', data.message);
            alert('分享失败: ' + data.message);
        }
    })
    .catch(error => {
        console.error('分享错误:', error);
        alert('分享出错: ' + error.message);
    });
}

// 显示分享结果
function showShareResult(fileId, shareCode) {
    // 显示分享模态框
    document.getElementById('shareModal').style.display = 'block';
    
    // 设置文件ID到模态框属性中
    document.getElementById('shareModal').setAttribute('data-file-id', fileId);
    
    // 调用API检查文件是否有分享
    fetch(`/api/share/check?fileId=${fileId}`, {
        method: 'GET',
        headers: {
            'userId': currentUser.id
        }
    })
    .then(response => response.json())
    .then(data => {
        if (data.success && data.data.hasShare && data.data.shareData) {
            // 如果文件已有分享，使用现有分享信息
            const shareData = data.data.shareData;
            const shareUrl = `${window.location.origin}/share/${shareData.shareCode}`;
            
            document.getElementById('shareForm').style.display = 'none';
            
            // 格式化过期时间
            let expireTimeText = '永久有效';
            if (shareData.expireTime) {
                const expireDate = new Date(shareData.expireTime);
                expireTimeText = `过期时间: ${expireDate.toLocaleString('zh-CN')}`;
            }
            
            const hasPassword = shareData.hasPassword ? '是' : '否';
            const allowSearchText = shareData.allowSearch ? '是' : '否';
            
            const shareResultDiv = document.getElementById('shareResult');
            shareResultDiv.innerHTML = `
                <p>文件已分享！</p>
                <div class="share-info">
                    <p><strong>分享链接:</strong> <a href="${shareUrl}" target="_blank">${shareUrl}</a></p>
                    <p><strong>分享码:</strong> <span class="share-code">${shareData.shareCode}</span></p>
                    <p><strong>访问密码:</strong> ${hasPassword}</p>
                    <p><strong>过期时间:</strong> ${expireTimeText}</p>
                    <p><strong>允许搜索:</strong> ${allowSearchText}</p>
                    <p><strong>创建时间:</strong> ${new Date(shareData.createTime).toLocaleString('zh-CN')}</p>
                    <div class="share-actions">
                        <button class="btn btn-primary" id="copyShareLinkBtn">复制链接</button>
                        <button class="btn btn-danger" id="cancelShareBtn">取消分享</button>
                    </div>
                </div>
            `;
            
            // 为复制链接按钮添加事件监听器
            const copyBtn = document.getElementById('copyShareLinkBtn');
            if (copyBtn) {
                copyBtn.onclick = () => copyToClipboard(shareUrl);
            }
            
            // 为取消分享按钮添加事件监听器
            const cancelBtn = document.getElementById('cancelShareBtn');
            if (cancelBtn) {
                cancelBtn.onclick = () => cancelShare(fileId);
            }
            
            shareResultDiv.style.display = 'block';
        } else {
            // 如果没有分享，则显示分享创建表单
            // 重置表单
            document.getElementById('sharePassword').value = '';
            document.getElementById('expireOption').value = '0';
            document.getElementById('customExpireTime').value = '';
            document.getElementById('allowSearch').checked = true;
            document.getElementById('customExpireGroup').style.display = 'none';
            document.getElementById('shareForm').style.display = 'block';
            document.getElementById('shareResult').style.display = 'none';
        }
    })
    .catch(error => {
        console.error('获取分享信息失败:', error);
        alert('获取分享信息失败: ' + error.message);
    });
}

// 复制到剪贴板
function copyToClipboard(text) {
    navigator.clipboard.writeText(text).then(function() {
        // 显示一个短暂的提示，而不是弹出alert
        showCopyNotification('链接已复制到剪贴板');
    }, function(err) {
        console.error('复制失败:', err);
        // 备用复制方案
        const textArea = document.createElement('textarea');
        textArea.value = text;
        document.body.appendChild(textArea);
        textArea.select();
        document.execCommand('copy');
        document.body.removeChild(textArea);
        showCopyNotification('链接已复制到剪贴板（备用方案）');
    });
}

// 显示复制通知
function showCopyNotification(message) {
    // 检查是否已有通知，如果有则移除
    const existingNotification = document.getElementById('copyNotification');
    if (existingNotification) {
        existingNotification.remove();
    }
    
    // 创建通知元素
    const notification = document.createElement('div');
    notification.id = 'copyNotification';
    notification.textContent = message;
    notification.style.position = 'fixed';
    notification.style.top = '20px';
    notification.style.right = '20px';
    notification.style.padding = '10px 20px';
    notification.style.backgroundColor = '#28a745';
    notification.style.color = 'white';
    notification.style.borderRadius = '4px';
    notification.style.zIndex = '10000';
    notification.style.boxShadow = '0 2px 10px rgba(0,0,0,0.2)';
    notification.style.opacity = '0';
    notification.style.transition = 'opacity 0.3s';
    
    document.body.appendChild(notification);
    
    // 动画显示
    setTimeout(() => {
        notification.style.opacity = '1';
    }, 10);
    
    // 3秒后自动隐藏
    setTimeout(() => {
        notification.style.opacity = '0';
        setTimeout(() => {
            if (notification.parentNode) {
                notification.parentNode.removeChild(notification);
            }
        }, 300);
    }, 3000);
}

// 取消分享
function cancelShare(fileId) {
    if (!confirm('确定要取消此分享吗？取消后分享链接将失效。')) {
        return;
    }
    
    fetch('/api/share/delete', {
        method: 'POST',
        headers: {
            'Content-Type': 'application/json',
            'userId': currentUser.id
        },
        body: JSON.stringify({ fileId: fileId })
    })
    .then(response => response.json())
    .then(data => {
        if (data.success) {
            alert('分享已取消');
            // 关闭分享模态框并重新加载文件列表以更新按钮状态
            closeModal('shareModal');
            loadFileList();
        } else {
            alert('取消分享失败: ' + (data.message || '未知错误'));
        }
    })
    .catch(error => {
        console.error('取消分享失败:', error);
        alert('取消分享失败: ' + error.message);
    });
}

// 关闭模态框
function closeModal(modalId) {
    document.getElementById(modalId).style.display = 'none';
}

// 显示重命名模态框
function showRenameModal(fileId, fileName, isDirectory) {
    document.getElementById('renameModal').style.display = 'block';
    document.getElementById('newFileNameInput').value = fileName;
    document.getElementById('renameModal').setAttribute('data-file-id', fileId);
    document.getElementById('renameModal').setAttribute('data-is-directory', isDirectory);
}

// 处理重命名
function handleRenameFile() {
    const modal = document.getElementById('renameModal');
    const fileId = parseInt(modal.getAttribute('data-file-id'));
    const isDirectory = modal.getAttribute('data-is-directory') === 'true';
    const newFileName = document.getElementById('newFileNameInput').value.trim();
    
    if (!newFileName) {
        alert('请输入新文件名');
        return;
    }
    
    const requestData = {
        fileId: fileId,
        newName: newFileName
    };
    
    fetch('/api/files/rename', {
        method: 'POST',
        headers: {
            'Content-Type': 'application/json',
            'userId': currentUser.id
        },
        body: JSON.stringify(requestData)
    })
    .then(response => response.json())
    .then(data => {
                        if (data.success === true) {
                            console.log('重命名成功');
                            closeModal('renameModal');
                            loadFileList(); // 刷新文件列表
                        } else {
                            console.error('重命名失败:', data.message || data.data);
                            alert('重命名失败: ' + (data.message || data.data || '未知错误'));
                        }    })
    .catch(error => {
        console.error('重命名错误:', error);
        alert('重命名出错: ' + error.message);
    });
}

// 显示移动文件模态框
function showMoveFileModal(fileId) {
    document.getElementById('moveFileModal').style.display = 'block';
    document.getElementById('moveFileModal').setAttribute('data-file-id', fileId);
    
    // 加载可移动的目标文件夹
    loadTargetFolders(fileId);
}

// 加载目标文件夹
function loadTargetFolders(fileId) {
    // 获取当前目录下的所有文件夹
    fetch(`/api/files?path=${encodeURIComponent(currentPath)}`, {
        method: 'GET',
        headers: {
            'userId': currentUser.id
        }
    })
        .then(response => response.json())
        .then(data => {
            if (data.success) {
                const folders = data.data.filter(f => f.isDirectory);
                const select = document.getElementById('targetFolderSelect');
                select.innerHTML = '<option value="">根目录</option>';
                
                folders.forEach(folder => {
                    // 避免将文件移动到自身
                    if (folder.id !== fileId) {
                        const option = document.createElement('option');
                        option.value = folder.id;
                        option.textContent = folder.fileName;
                        select.appendChild(option);
                    }
                });
            }
        })
        .catch(error => {
            console.error('加载目标文件夹错误:', error);
        });
}

// 处理移动文件
function handleMoveFile() {
    const fileId = parseInt(document.getElementById('moveFileModal').getAttribute('data-file-id'));
    const targetFolderId = document.getElementById('targetFolderSelect').value;
    
    const requestData = {
        fileId: fileId,
        targetFolderId: targetFolderId ? parseInt(targetFolderId) : null
    };
    
    fetch('/api/files/move', {
        method: 'POST',
        headers: {
            'Content-Type': 'application/json',
            'userId': currentUser.id
        },
        body: JSON.stringify(requestData)
    })
    .then(response => response.json())
    .then(data => {
                        if (data.success === true) {
                            console.log('移动文件成功');
                            closeModal('moveFileModal');
                            loadFileList(); // 刷新文件列表
                        } else {
                            console.error('移动文件失败:', data.message || data.data);
                            alert('移动文件失败: ' + (data.message || data.data || '未知错误'));
                        }    })
    .catch(error => {
        console.error('移动文件错误:', error);
        alert('移动文件出错: ' + error.message);
    });
}

// 删除文件
function deleteFile(fileId, fileName, isDirectory) {
    if (!confirm(`确定要删除${isDirectory ? '文件夹' : '文件'} "${fileName}" 吗？`)) {
        return;
    }
    
    fetch(`/api/files?id=${fileId}&userId=${currentUser.id}`, {
        method: 'DELETE',
        headers: {
            'userId': currentUser.id
        }
    })
    .then(response => response.json())
    .then(data => {
                    if (data.success === true) {
                        console.log(`${isDirectory ? '文件夹' : '文件'}删除成功`);
                        loadFileList(); // 刷新文件列表
                    } else {
                        console.error('删除失败:', data.message || data.data);
                        alert('删除失败: ' + (data.message || data.data || '未知错误'));
                    }    })
    .catch(error => {
        console.error('删除错误:', error);
        alert('删除出错: ' + error.message);
    });
}

// 加载用户信息（包括存储配额）
function loadUserInfo() {
    if (!currentUser) return;
    
    // 获取用户信息，包括存储配额
    fetch('/api/user/storage-info', {
        method: 'GET',
        headers: {
            'userId': currentUser.id
        }
    })
        .then(response => response.json())
        .then(data => {
            if (data.success) {
                const storageInfo = data.data;
                document.getElementById('usedSpaceDisplay').textContent = formatFileSize(storageInfo.usedSpace);
                
                // 使用QuotaUtil工具类计算实际配额
                const realQuota = storageInfo.totalQuota;
                document.getElementById('totalQuotaDisplay').textContent = formatFileSize(realQuota);
                
                // 更新存储使用进度条
                const usagePercent = realQuota > 0 ? (storageInfo.usedSpace / realQuota) * 100 : 0;
                document.getElementById('indexStorageFill').style.width = `${Math.min(usagePercent, 100)}%`;
                document.getElementById('indexStorageFill').textContent = `${Math.min(Math.round(usagePercent), 100)}%`;
            }
        })
        .catch(error => {
            console.error('加载用户信息错误:', error);
        });
}