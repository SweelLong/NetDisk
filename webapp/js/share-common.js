// 分享功能通用模块

// 密码验证相关变量
let currentVerifyShareCode = null;
// 当前显示的路径
let currentPath = '';
// 当前分享的根路径
let rootPath = '';
// 当前分享的代码
let currentShareCode = '';
// 当前分享的文件信息
let currentShareFile = null;

// 获取分享文件信息
function fetchShareInfo(shareCode, resultElement) {
    const contentDiv = document.getElementById('shareContent');
    
    // 显示加载状态
    if (resultElement) {
        resultElement.innerHTML = '<span style="color: #3498db;">正在检查分享码...</span>';
    } else {
        contentDiv.innerHTML = '<div class="loading">正在加载分享信息...</div>';
    }
    
    // 使用makeRequest函数获取分享信息
    makeRequest(`/api/share/info/${shareCode}`, 'GET')
        .then(result => {
            console.log('Share info response:', result);
            console.log('result.success:', result.success);
            console.log('result.data:', result.data);
            
            // 处理响应数据（可能有data嵌套）
            const responseData = result.data || result;
            
            if (result.success && responseData) {
                // 分享不需要密码，直接显示文件信息
                if (resultElement) {
                    resultElement.innerHTML = '';
                }
                displayShareInfo(responseData, shareCode);
            } else if (result.status === 404 || result.status === 410) {
                // 分享不存在或已过期
                const errorMessage = result.message || '分享不存在或已过期';
                if (resultElement) {
                    resultElement.innerHTML = `<div class="error-message show">${errorMessage}</div>`;
                } else {
                    displayError(errorMessage);
                }
            } else if (!result.success && result.message) {
                // 分享需要密码，显示密码验证对话框
                console.log('需要密码验证');
                if (resultElement) {
                    resultElement.innerHTML = '';
                }
                openPasswordModal(shareCode);
            } else {
                // 其他错误
                const errorMessage = result.message || '获取分享信息失败';
                if (resultElement) {
                    resultElement.innerHTML = `<div class="error-message show">${errorMessage}</div>`;
                } else {
                    displayError(errorMessage);
                }
            }
        })
        .catch(error => {
            console.error('获取分享信息失败:', error);
            const errorMessage = '获取分享信息失败，请稍后重试';
                            if (resultElement) {
                                resultElement.innerHTML = `<div class="error-message show">${errorMessage}</div>`;
                            } else {
                                displayError(errorMessage);
                            }        });
}

// 显示分享文件信息
function displayShareInfo(file, shareCode) {
    // 保存当前分享信息
    currentShareFile = file;
    currentShareCode = shareCode;
    rootPath = file.fileName || '分享文件夹';
    currentPath = '';
    
    const contentDiv = document.getElementById('shareContent');
    
    // 构建下载链接
    const downloadUrl = `/api/share/download/${shareCode}`;
    
    // 格式化过期时间
    let expireTimeText = "永久有效";
    if (file.expireTime) {
        // 转换为本地时间显示
        const expireDate = new Date(file.expireTime);
        expireTimeText = expireDate.toLocaleString('zh-CN');
    }
    
    // 检查是否需要显示"查看其他分享"按钮
    const showResetButton = window.location.pathname === '/share';
    
    // 基本信息部分
    const basicInfo = `
        <div class="file-share-card">
            <h2>分享文件</h2>
            <div class="file-info">
                <div class="form-group">
                    <label>文件名：</label>
                    <p class="full-filename" title="${file.fileName || '未知文件名'}">${file.fileName || '未知文件名'}</p>
                </div>
                <div class="form-group">
                    <label>文件大小：</label>
                    <p>${file.fileSize ? formatFileSize(file.fileSize) : '未知大小'}</p>
                </div>
                <div class="form-group">
                    <label>分享者：</label>
                    <p>${file.username || '未知用户'}</p>
                </div>
                <div class="form-group">
                    <label>失效时间：</label>
                    <p>${expireTimeText}</p>
                </div>
            </div>
            <div class="form-group">
                <button class="download-btn" onclick="downloadFileFromPath('${shareCode}', '', '${file.fileName || '未知文件名'}', ${file.isFolder})">立即下载</button>
                ${showResetButton ? '<button class="upload-btn" onclick="resetSharePage()">查看其他分享</button>' : ''}
                <button id="batch-download-btn" class="download-btn" style="display: none; margin-left: 10px;" onclick="downloadSelectedFiles()">批量下载所选</button>
            </div>
        </div>
    `;
    
    // 如果是文件夹，添加文件列表区域
    if (file.isFolder) {
        contentDiv.innerHTML = `
            ${basicInfo}
            <div class="folder-content">
                <div id="breadcrumb" class="breadcrumb"></div>
                <div id="file-list" class="file-list"></div>
            </div>
        `;
        
        // 加载文件夹内容
        loadFolderContent(shareCode, '');
    } else {
        // 单个文件保持原有显示
        contentDiv.innerHTML = basicInfo;
    }
}

// 显示错误信息
function displayError(message) {
    const contentDiv = document.getElementById('shareContent');
    contentDiv.innerHTML = `<div class="error-message show" style="text-align: center; padding: 20px;">${message}</div>`;
}

// 下载文件函数
function downloadFile(downloadUrl) {
    // 使用window.location直接访问下载接口，浏览器会处理文件下载
    window.location.href = downloadUrl;
}

// 获取文件夹内容
function fetchShareFolderContent(shareCode, folderPath) {
    const encodedPath = encodeURIComponent(folderPath);
    return makeRequest(`/api/share/folder/${shareCode}/${encodedPath}`, 'GET');
}

// 更新面包屑导航
function updateBreadcrumb() {
    const breadcrumb = document.getElementById('breadcrumb');
    if (!breadcrumb) return;
    
    breadcrumb.innerHTML = '';
    
    // 根路径
    const rootItem = document.createElement('a');
    rootItem.href = 'javascript:void(0)';
    rootItem.textContent = rootPath;
    rootItem.onclick = () => loadFolderContent(currentShareCode, '');
    breadcrumb.appendChild(rootItem);
    
    // 如果有子路径
    if (currentPath) {
        const pathParts = currentPath.split('/');
        let currentSubPath = '';
        
        for (let i = 0; i < pathParts.length; i++) {
            if (pathParts[i]) {
                currentSubPath = i === 0 ? pathParts[i] : currentSubPath + '/' + pathParts[i];
                
                const separator = document.createElement('span');
                separator.textContent = ' / ';
                breadcrumb.appendChild(separator);
                
                const pathItem = document.createElement('a');
                pathItem.href = 'javascript:void(0)';
                pathItem.textContent = pathParts[i];
                // 创建闭包保存当前路径值
                (function(path) {
                    pathItem.onclick = () => loadFolderContent(currentShareCode, path);
                })(currentSubPath);
                breadcrumb.appendChild(pathItem);
            }
        }
    }
}

// 加载文件夹内容
function loadFolderContent(shareCode, folderPath) {
    const fileListContainer = document.getElementById('file-list');
    if (!fileListContainer) return;
    
    fileListContainer.innerHTML = '<div class="loading">正在加载文件夹内容...</div>';
    
    fetchShareFolderContent(shareCode, folderPath)
        .then(result => {
            if (result.success) {
                currentPath = folderPath;
                updateBreadcrumb();
                
                // 显示文件列表
                renderFileList(fileListContainer, result.data);
            } else {
                fileListContainer.innerHTML = `<div class="error-message show">${result.message || '加载失败'}</div>`;
            }
        })
        .catch(error => {
            console.error('加载文件夹内容失败:', error);
            fileListContainer.innerHTML = '<div class="error-message show">加载文件夹内容失败，请重试</div>';
        });
}

// 渲染文件列表
function renderFileList(container, files) {
    container.innerHTML = '';
    
    if (!files || files.length === 0) {
        const emptyMessage = document.createElement('div');
        emptyMessage.className = 'empty-message';
        emptyMessage.textContent = '文件夹为空';
        container.appendChild(emptyMessage);
        return;
    }
    
    // 先显示文件夹，再显示文件
    const folders = files.filter(file => file.isFolder);
    const normalFiles = files.filter(file => !file.isFolder);
    const allFiles = [...folders, ...normalFiles];
    
    // 创建表格结构
    const table = document.createElement('table');
    table.className = 'file-table';
    
    // 创建表头
    const thead = document.createElement('thead');
    thead.innerHTML = `
        <tr>
            <th><input type="checkbox" id="select-all"></th>
            <th>名称</th>
            <th>大小</th>
            <th>修改日期</th>
            <th>操作</th>
        </tr>
    `;
    table.appendChild(thead);
    
    // 创建表体
    const tbody = document.createElement('tbody');
    
    allFiles.forEach(file => {
        const tr = document.createElement('tr');
        tr.className = file.isFolder ? 'folder-row' : 'file-row';
        
        // 选择框
        const checkboxCell = document.createElement('td');
        const checkbox = document.createElement('input');
        checkbox.type = 'checkbox';
        checkbox.className = 'file-select';
        checkbox.value = file.path;
        checkboxCell.appendChild(checkbox);
        tr.appendChild(checkboxCell);
        
        // 名称和图标
        const nameCell = document.createElement('td');
        const iconImg = document.createElement('img');
        iconImg.src = file.isFolder ? '/icons/folder.png' : '/icons/file.png';
        iconImg.alt = file.isFolder ? '文件夹' : '文件';
        iconImg.className = 'list-icon';
        
        const nameSpan = document.createElement('span');
        nameSpan.textContent = file.name;
        
        if (file.isFolder) {
            nameSpan.className = 'folder-name';
            nameSpan.style.cursor = 'pointer';
            nameSpan.style.textDecoration = 'underline';
            nameSpan.onclick = () => {
                const newPath = currentPath ? `${currentPath}/${file.name}` : file.name;
                loadFolderContent(currentShareCode, newPath);
            };
        }
        
        nameCell.appendChild(iconImg);
        // 为文件名添加title属性显示完整名称，同时确保内容不会被截断
        nameSpan.title = file.name;
        nameCell.appendChild(nameSpan);
        tr.appendChild(nameCell);
        
        // 文件大小
        const sizeCell = document.createElement('td');
        sizeCell.textContent = file.isFolder ? '-' : formatFileSize(file.size);
        tr.appendChild(sizeCell);
        
        // 修改日期
        const dateCell = document.createElement('td');
        const date = file.isFolder ? file.createTime : file.uploadTime;
        dateCell.textContent = new Date(date).toLocaleString();
        tr.appendChild(dateCell);
        
        // 操作按钮
        const actionCell = document.createElement('td');
        const downloadBtn = document.createElement('button');
        downloadBtn.className = 'download-btn';
        downloadBtn.textContent = '下载';
        downloadBtn.onclick = () => downloadFileFromPath(currentShareCode, file.path, file.name, file.isFolder);
        actionCell.appendChild(downloadBtn);
        tr.appendChild(actionCell);
        
        tbody.appendChild(tr);
    });
    
    table.appendChild(tbody);
    container.appendChild(table);
    
    // 显示批量下载按钮
    const batchDownloadBtn = document.getElementById('batch-download-btn');
    if (batchDownloadBtn) {
        batchDownloadBtn.style.display = 'inline-block';
    }
    
    // 添加全选功能
    const selectAllCheckbox = document.getElementById('select-all');
    if (selectAllCheckbox) {
        selectAllCheckbox.onchange = function() {
            const checkboxes = document.querySelectorAll('.file-select');
            checkboxes.forEach(checkbox => {
                checkbox.checked = this.checked;
            });
        };
    }
    
    // 监听选择框变化
    const checkboxes = document.querySelectorAll('.file-select');
    checkboxes.forEach(checkbox => {
        checkbox.onchange = function() {
            updateSelectAllCheckbox();
        };
    });
}

// 更新全选复选框状态
function updateSelectAllCheckbox() {
    const checkboxes = document.querySelectorAll('.file-select');
    const checkedBoxes = document.querySelectorAll('.file-select:checked');
    const selectAllCheckbox = document.getElementById('select-all');
    
    if (selectAllCheckbox) {
        selectAllCheckbox.checked = checkboxes.length > 0 && checkboxes.length === checkedBoxes.length;
        selectAllCheckbox.indeterminate = checkedBoxes.length > 0 && checkedBoxes.length < checkboxes.length;
    }
}

// 从指定路径下载文件
function downloadFileFromPath(shareCode, filePath, fileName, isFolder) {
    // 区分文件夹和文件的下载逻辑
    if (isFolder) {
        // 文件夹下载使用专门的端点，确保路径正确处理
        const relativePath = filePath ? filePath : '';
        const downloadUrl = `/api/share/download-folder/${shareCode}?path=${encodeURIComponent(relativePath)}`;
        window.location.href = downloadUrl;
    } else {
        // 文件下载直接跳转到uploads路由，不再经过API层
        // 构建直接指向uploads目录的URL
        // 注意：这需要从文件信息中获取userId，但在当前上下文中我们没有这个信息
        // 所以需要通过ShareController来处理重定向
        const downloadUrl = `/api/share/download/${shareCode}?path=${encodeURIComponent(filePath)}`;
        window.location.href = downloadUrl;
    }
}

// 批量下载所选文件
function downloadSelectedFiles() {
    const selectedCheckboxes = document.querySelectorAll('.file-select:checked');
    if (selectedCheckboxes.length === 0) {
        alert('请先选择要下载的文件');
        return;
    }
    
    // 收集选中的文件路径
    const filePaths = Array.from(selectedCheckboxes).map(checkbox => checkbox.value);
    
    // 使用POST请求进行批量下载
    const form = document.createElement('form');
    form.method = 'POST';
    form.action = '/api/share/download-batch';
    form.style.display = 'none';
    
    // 添加分享码
    const shareCodeInput = document.createElement('input');
    shareCodeInput.type = 'hidden';
    shareCodeInput.name = 'shareCode';
    shareCodeInput.value = currentShareCode;
    form.appendChild(shareCodeInput);
    
    // 添加文件路径数组
    const pathsInput = document.createElement('input');
    pathsInput.type = 'hidden';
    pathsInput.name = 'filePaths';
    pathsInput.value = JSON.stringify(filePaths);
    form.appendChild(pathsInput);
    
    // 添加到文档并提交
    document.body.appendChild(form);
    form.submit();
    document.body.removeChild(form);
}

// 打开密码验证对话框
function openPasswordModal(shareCode) {
    currentVerifyShareCode = shareCode;
    document.getElementById('passwordInput').value = '';
    document.getElementById('passwordError').innerHTML = '';
    document.getElementById('passwordModal').style.display = 'block';
}

// 关闭密码验证对话框
function closePasswordModal() {
    document.getElementById('passwordModal').style.display = 'none';
}

// 验证分享密码
function verifySharePassword() {
    const password = document.getElementById('passwordInput').value;
    const errorDiv = document.getElementById('passwordError');
    
    if (!password.trim()) {
        errorDiv.innerHTML = '请输入密码';
        return;
    }
    
    errorDiv.innerHTML = '<span style="color: #3498db;">正在验证...</span>';
    
    makeRequest('/api/share/verify', 'POST', {
        shareCode: currentVerifyShareCode,
        password: password
    })
    .then(response => {
        console.log('Password verify response:', response);
        
        // 处理响应数据（可能有data嵌套）
        const responseData = response.data || response;
        
        if (response.success && responseData) {
            // 密码验证成功，获取文件信息并关闭密码对话框
            closePasswordModal();
            // 直接使用验证结果中的文件信息
            displayShareInfo(responseData, currentVerifyShareCode);
        } else if (response.status === 401 || response.message === '密码错误') {
            errorDiv.innerHTML = '密码错误，请重新输入';
        } else {
            errorDiv.innerHTML = response.message || '验证失败，请重试';
        }
    })
    .catch(error => {
        console.error('验证密码失败:', error);
        errorDiv.innerHTML = '验证密码失败，请重试';
    });
}

// 绑定密码验证模态框事件
function bindPasswordModalEvents() {
    console.log('Binding password modal events...');
    
    // 关闭按钮事件
    const closeBtn = document.querySelector('#passwordModal .close');
    if (closeBtn) {
        console.log('Found close button:', closeBtn);
        closeBtn.addEventListener('click', function() {
            console.log('Close button clicked');
            closePasswordModal();
        });
    } else {
        console.error('Close button not found');
    }
    
    // 验证按钮事件
    const verifyBtn = document.getElementById('verifyPasswordBtn');
    if (verifyBtn) {
        console.log('Found verify button:', verifyBtn);
        verifyBtn.addEventListener('click', function() {
            console.log('Verify button clicked');
            verifySharePassword();
        });
    } else {
        console.error('Verify button not found');
    }
    
    // 点击模态框外部关闭对话框
    window.addEventListener('click', function(event) {
        const passwordModal = document.getElementById('passwordModal');
        if (event.target === passwordModal) {
            console.log('Clicked outside modal, closing...');
            closePasswordModal();
        }
    });
    
    // 回车键事件
    const passwordInput = document.getElementById('passwordInput');
    if (passwordInput) {
        console.log('Found password input:', passwordInput);
        passwordInput.addEventListener('keypress', function(event) {
            if (event.key === 'Enter') {
                console.log('Enter key pressed in password input');
                verifySharePassword();
            }
        });
    } else {
        console.error('Password input not found');
    }
}
