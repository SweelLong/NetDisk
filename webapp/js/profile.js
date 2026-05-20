// 页面加载完成后更新存储信息
document.addEventListener('DOMContentLoaded', function() {
    // 检查用户是否已登录
    checkLogin();
    
    // 加载用户个人信息
    loadUserProfile();
    
    // 加载存储信息到Header
    loadStorageInfoToHeader();
    
    // 绑定修改密码表单事件
    bindChangePasswordForm();
    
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
        alert('请先登录');
        window.location.href = '/login.html';
        return;
    }
    
    const user = getCurrentUser();
    if (!user) {
        alert('无法获取用户信息，请重新登录');
        logout();
        return;
    }
}

// 加载用户个人信息
function loadUserProfile() {
    const user = getCurrentUser();
    if (!user || !user.id) {
        return;
    }
    
    // 首先尝试从本地获取信息
    document.getElementById('username').textContent = user.username || '-';
    document.getElementById('email').textContent = user.email || '-';
    document.getElementById('role').textContent = user.role || '-';
    document.getElementById('createdAt').textContent = user.createdAt || '-';
    
    // 从后端获取完整用户信息
    makeRequest('/api/user/profile', 'GET', null, {
        'userId': user.id
    })
    .then(response => {
        if (response.success && response.data) {
            const userData = response.data;
            document.getElementById('username').textContent = userData.username || user.username || '-';
            document.getElementById('email').textContent = userData.email || user.email || '-';
            document.getElementById('role').textContent = userData.role || user.role || '-';
            document.getElementById('createdAt').textContent = formatDate(userData.createdAt) || formatDate(user.createdAt) || '-';
            
            // 同时加载存储信息
            loadStorageInfo(userData);
        }
    })
    .catch(error => {
        console.error('加载用户信息失败:', error);
        // 如果后端获取失败，至少显示本地信息
        document.getElementById('username').textContent = user.username || '-';
        document.getElementById('email').textContent = user.email || '-';
        document.getElementById('role').textContent = user.role || '-';
        document.getElementById('createdAt').textContent = formatDate(user.createdAt) || '-';
        
        // 尝试加载存储信息
        loadStorageInfo(user);
    });
}

// 加载存储信息到页面
function loadStorageInfo(userData) {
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
            const totalQuota = storageInfo.totalQuota || (userData ? userData.quota : 0) || 0;
            
            // 更新页面中的存储信息显示
            document.getElementById('totalQuota').textContent = formatFileSize(totalQuota);
            document.getElementById('usedSpace').textContent = formatFileSize(usedSpace);
            document.getElementById('freeSpace').textContent = formatFileSize(totalQuota - usedSpace);
            
            // 计算使用百分比
            const percent = totalQuota > 0 ? (usedSpace / totalQuota) * 100 : 0;
            const percentText = totalQuota > 0 ? percent.toFixed(1) + '%' : '0%';
            
            // 更新存储条
            const storageFill = document.getElementById('storageFill');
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

// 绑定修改密码表单事件
function bindChangePasswordForm() {
    const form = document.getElementById('changePasswordForm');
    if (form) {
        form.addEventListener('submit', function(e) {
            e.preventDefault();
            changePassword();
        });
    }
}

// 修改密码
function changePassword() {
    const currentPassword = document.getElementById('currentPassword').value;
    const newPassword = document.getElementById('newPassword').value;
    const confirmPassword = document.getElementById('confirmPassword').value;
    
    if (newPassword !== confirmPassword) {
        alert('新密码和确认密码不匹配');
        return;
    }
    
    if (newPassword.length < 6) {
        alert('新密码长度至少为6位');
        return;
    }
    
    const user = getCurrentUser();
    if (!user || !user.id) {
        alert('用户未登录');
        return;
    }
    
    makeRequest('/api/auth/change-password', 'POST', {
        userId: user.id,
        currentPassword: currentPassword,
        newPassword: newPassword
    })
    .then(response => {
        if (response.success) {
            alert('密码修改成功');
            document.getElementById('changePasswordForm').reset();
        } else {
            alert(response.message || '密码修改失败');
        }
    })
    .catch(error => {
        console.error('修改密码失败:', error);
        alert('修改密码失败: ' + error.message);
    });
}

// 页面加载完成后加载商品列表
document.addEventListener('DOMContentLoaded', function() {
    loadQuotaProducts();
});

// 加载配额商品列表
function loadQuotaProducts() {
    makeRequest('/api/admin/products', 'GET')
        .then(response => {
            if (response.success) {
                const activeProducts = response.data.filter(product => product.isActive);
                renderQuotaProducts(activeProducts);
            } else {
                console.error('加载商品列表失败:', response.message);
                // 如果加载失败，使用默认商品
                const defaultProducts = [
                    { id: 1, name: '10GB套餐', quotaGB: 10, price: 9.9, description: '经济实惠套餐', isActive: true, createTime: Date.now() },
                    { id: 2, name: '50GB套餐', quotaGB: 50, price: 39.9, description: '推荐套餐', isActive: true, createTime: Date.now() },
                    { id: 3, name: '100GB套餐', quotaGB: 100, price: 69.9, description: '大容量套餐', isActive: true, createTime: Date.now() },
                    { id: 4, name: '500GB套餐', quotaGB: 500, price: 299.9, description: '超大容量套餐', isActive: true, createTime: Date.now() }
                ];
                renderQuotaProducts(defaultProducts);
            }
        })
        .catch(error => {
            console.error('加载商品列表失败:', error);
            // 如果加载失败，使用默认商品
            const defaultProducts = [
                { id: 1, name: '10GB套餐', quotaGB: 10, price: 9.9, description: '经济实惠套餐', isActive: true, createTime: Date.now() },
                { id: 2, name: '50GB套餐', quotaGB: 50, price: 39.9, description: '推荐套餐', isActive: true, createTime: Date.now() },
                { id: 3, name: '100GB套餐', quotaGB: 100, price: 69.9, description: '大容量套餐', isActive: true, createTime: Date.now() },
                { id: 4, name: '500GB套餐', quotaGB: 500, price: 299.9, description: '超大容量套餐', isActive: true, createTime: Date.now() }
            ];
            renderQuotaProducts(defaultProducts);
        });
}

// 渲染配额商品列表
function renderQuotaProducts(products) {
    const container = document.getElementById('quotaPlansContainer');
    
    if (products.length === 0) {
        container.innerHTML = '<p style="text-align: center; color: #999;">暂无可用商品</p>';
        return;
    }
    
    container.innerHTML = products.map(product => `
        <div class="quota-plan" onclick="selectPlanFromProduct(${product.quotaGB}, ${product.price}, '${product.name}', '${product.description || ''}')">
            <i class="fas fa-database" style="font-size: 24px; color: #667eea;"></i>
            <div class="size">${product.quotaGB} GB</div>
            <div class="price">¥${product.price.toFixed(2)}</div>
            <div class="name">${product.name}</div>
        </div>
    `).join('');
}

// 从商品选择方案
function selectPlanFromProduct(quota, price, name, description) {
    // 取消之前的选择
    document.querySelectorAll('.quota-plan').forEach(plan => {
        plan.classList.remove('selected');
    });
    
    // 高亮当前选择的方案
    event.currentTarget.classList.add('selected');
    
    // 显示订单信息
    document.getElementById('selectedQuota').textContent = quota;
    document.getElementById('selectedPrice').textContent = price.toFixed(2);
    document.getElementById('paymentInfo').style.display = 'block';
    
    // 保存选择的方案
    window.selectedQuota = quota;
    window.selectedPrice = price;
    window.selectedProductName = name;
}

// 确认购买
function confirmPurchase() {
    if (!window.selectedQuota || !window.selectedPrice) {
        alert('请先选择购买方案');
        return;
    }
    
    const user = getCurrentUser();
    if (!user || !user.id) {
        alert('请先登录');
        return;
    }
    
    if (!confirm(`确认购买 ${window.selectedQuota} GB 配额，价格 ¥${window.selectedPrice.toFixed(2)}？\n\n注意：这是演示系统，实际不会扣费`)) {
        return;
    }
    
    // 发起购买请求
    makeRequest('/api/order/create', 'POST', {
        userId: user.id,
        quota: window.selectedQuota,
        amount: window.selectedPrice
    })
    .then(response => {
        if (response.success) {
            alert('购买成功！配额已更新');
            
            // 刷新用户信息
            setTimeout(() => {
                location.reload();
            }, 1000);
        } else {
            alert(response.message || '购买失败');
        }
    })
    .catch(error => {
        console.error('购买失败:', error);
        alert('购买失败: ' + error.message);
    });
}
