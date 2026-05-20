document.addEventListener('DOMContentLoaded', function() {
    // 检查管理员权限
    const user = getCurrentUser();
    if (!user || user.role !== 'admin') {
        alert('需要管理员权限');
        window.location.href = '/index.html';
        return;
    }

    // 加载初始数据
    loadUsers();
});

// 切换标签页
function switchTab(tabName) {
    // 隐藏所有标签内容
    document.querySelectorAll('.tab-content').forEach(content => {
        content.classList.remove('active');
    });
    
    // 移除所有标签的active类
    document.querySelectorAll('.tab').forEach(tab => {
        tab.classList.remove('active');
    });
    
    // 显示选中的标签内容
    document.getElementById(tabName + '-tab').classList.add('active');
    
    // 添加active类到选中的标签
    event.target.closest('.tab').classList.add('active');
    
    // 加载对应数据
    if (tabName === 'users') {
        loadUsers();
    } else if (tabName === 'shares') {
        loadShares();
    } else if (tabName === 'roles') {
        loadRoles();
    } else if (tabName === 'products') {
        loadProducts();
    } else if (tabName === 'orders') {
        loadOrders();
    }
}

// 加载用户列表
function loadUsers() {
    makeRequest('/api/admin/users', 'GET')
        .then(response => {
            if (response.success) {
                renderUsers(response.data);
                updateStats(response.data);
            } else {
                alert('加载用户失败: ' + response.message);
            }
        });
}

// 渲染用户列表
function renderUsers(users) {
    const tbody = document.getElementById('usersTableBody');
    
    if (users.length === 0) {
        tbody.innerHTML = '<tr><td colspan="8" style="text-align: center;">暂无用户</td></tr>';
        return;
    }
    
    tbody.innerHTML = users.map(user => `
        <tr>
            <td>${user.id}</td>
            <td>${user.username}</td>
            <td>${user.email}</td>
            <td><span style="color: ${user.role === 'admin' ? '#e74c3c' : '#3498db'}">${user.role}</span></td>
            <td>${formatFileSize(user.quota)}</td>
            <td>${formatFileSize(user.usedSpace)}</td>
            <td>${formatDate(user.createdAt)}</td>
            <td>
                <button class="action-btn btn-edit" onclick="openEditUserModal(${user.id})">
                    <i class="fas fa-edit"></i> 编辑
                </button>
                <button class="action-btn btn-view" onclick="viewPassword(${user.id})">
                    <i class="fas fa-key"></i> 查看密码
                </button>
                ${user.role !== 'admin' ? `
                <button class="action-btn btn-delete" onclick="deleteUser(${user.id})">
                    <i class="fas fa-trash"></i> 删除
                </button>
                ` : ''}
            </td>
        </tr>
    `).join('');
}

// 更新统计信息
function updateStats(users) {
    document.getElementById('totalUsers').textContent = users.length;
    
    let totalQuota = 0;
    let totalUsed = 0;
    
    users.forEach(user => {
        totalQuota += user.quota;
        totalUsed += user.usedSpace;
    });
    
    document.getElementById('totalStorage').textContent = (totalQuota / (1024 * 1024 * 1024)).toFixed(2) + ' GB';
    document.getElementById('usedStorage').textContent = (totalUsed / (1024 * 1024 * 1024)).toFixed(2) + ' GB';
}

// 打开编辑用户模态框
function openEditUserModal(userId) {
    makeRequest('/api/admin/users', 'GET')
        .then(response => {
            if (response.success) {
                const user = response.data.find(u => u.id === userId);
                if (user) {
                    document.getElementById('editUserId').value = user.id;
                    document.getElementById('editUsername').value = user.username;
                    document.getElementById('editEmail').value = user.email;
                    // 注意：后端会在返回用户信息时计算真实配额，所以这里的quota已经是真实配额
            document.getElementById('editCurrentQuota').textContent = formatFileSize(user.quota);
                    
                    // 加载角色列表
                    loadRolesForSelect(user.groupId);
                    
                    document.getElementById('editUserModal').style.display = 'block';
                }
            }
        });
}

// 关闭编辑用户模态框
function closeEditUserModal() {
    document.getElementById('editUserModal').style.display = 'none';
}

// 加载角色列表到下拉框
function loadRolesForSelect(currentRoleId) {
    makeRequest('/api/admin/groups', 'GET')
        .then(response => {
            if (response.success) {
                const select = document.getElementById('editGroupId');
                select.innerHTML = '';
                response.data.forEach(role => {
                    const option = document.createElement('option');
                    option.value = role.id;
                    option.textContent = `${role.name} (${formatFileSize(role.quota)})${role.admin ? ' [管理员权限]' : ''}`;
                    if (role.id === currentRoleId) {
                        option.selected = true;
                    }
                    select.appendChild(option);
                });
                
                // 绑定角色变更事件，显示配额变化提示
                select.addEventListener('change', function() {
                    const selectedRole = response.data.find(r => r.id === parseInt(this.value));
                    if (selectedRole) {
                        document.getElementById('editNewRoleQuota').textContent = formatFileSize(selectedRole.quota);
                        document.getElementById('roleChangeHint').style.display = 'block';
                    }
                });
            }
        });
}

// 提交编辑用户表单
document.getElementById('editUserForm').addEventListener('submit', function(e) {
    e.preventDefault();
    
    const userId = document.getElementById('editUserId').value;
    const username = document.getElementById('editUsername').value;
    const email = document.getElementById('editEmail').value;
    const groupId = document.getElementById('editGroupId').value;
    
    makeRequest('/api/admin/users', 'POST', {
        action: 'update',
        userId: userId,
        username: username,
        email: email,
        groupId: groupId
    }).then(response => {
        if (response.success) {
            alert('用户信息更新成功\n配额已根据新角色自动调整');
            closeEditUserModal();
            loadUsers();
        } else {
            alert('更新失败: ' + response.message);
        }
    });
});

// 查看密码
function viewPassword(userId) {
    makeRequest('/api/admin/users', 'POST', {
        action: 'getPassword',
        userId: userId.toString()
    }).then(response => {
        if (response.success) {
            alert('用户密码: ' + response.data.password);
        } else {
            alert('获取密码失败: ' + response.message);
        }
    });
}

// 删除用户
function deleteUser(userId) {
    if (!confirm('确定要删除此用户吗？此操作不可恢复！')) {
        return;
    }
    
    makeRequest('/api/admin/users', 'POST', {
        action: 'delete',
        userId: userId.toString()
    }).then(response => {
        if (response.success) {
            alert('用户删除成功');
            loadUsers();
        } else {
            alert('删除失败: ' + response.message);
        }
    });
}

// 加载分享列表
function loadShares() {
    makeRequest('/api/admin/shares', 'GET')
        .then(response => {
            if (response.success) {
                renderShares(response.data);
            } else {
                alert('加载分享失败: ' + response.message);
            }
        });
}

// 渲染分享列表
function renderShares(shares) {
    const tbody = document.getElementById('sharesTableBody');
    
    if (shares.length === 0) {
        tbody.innerHTML = '<tr><td colspan="8" style="text-align: center;">暂无分享</td></tr>';
        return;
    }
    
    tbody.innerHTML = shares.map(share => `
        <tr>
            <td>${share.id}</td>
            <td>${share.fileName}</td>
            <td>${share.username}</td>
            <td>${share.shareCode}</td>
            <td>${share.downloadCount}</td>
            <td>${formatDate(share.createTime)}</td>
            <td>${share.expireTime ? formatDate(share.expireTime) : '永久'}</td>
            <td>
                <button class="action-btn btn-view" onclick="copyShareLink('${share.shareCode}')">
                    <i class="fas fa-copy"></i> 复制链接
                </button>
                <button class="action-btn btn-delete" onclick="deleteShare(${share.id})">
                    <i class="fas fa-trash"></i> 删除
                </button>
            </td>
        </tr>
    `).join('');
}

// 复制分享链接
function copyShareLink(shareCode) {
    const link = window.location.origin + '/share/' + shareCode;
    navigator.clipboard.writeText(link).then(() => {
        alert('分享链接已复制到剪贴板');
    }).catch(() => {
        alert('复制失败，请手动复制: ' + link);
    });
}

// 删除分享
function deleteShare(shareId) {
    if (!confirm('确定要删除此分享吗？')) {
        return;
    }
    
    makeRequest('/api/admin/shares', 'DELETE', {
        shareId: shareId
    }).then(response => {
        if (response.success) {
            alert('分享删除成功');
            loadShares();
        } else {
            alert('删除失败: ' + response.message);
        }
    });
}

// 角色管理
function loadRoles() {
    makeRequest('/api/admin/groups', 'GET')
        .then(response => {
            if (response.success) {
                renderRoles(response.data);
            } else {
                alert('加载角色失败: ' + response.message);
            }
        });
}

function renderRoles(roles) {
    const tbody = document.getElementById('rolesTableBody');
    
    if (roles.length === 0) {
        tbody.innerHTML = '<tr><td colspan="7" style="text-align: center;">暂无角色</td></tr>';
        return;
    }
    
    // 获取用户列表以统计每个角色的用户数
    makeRequest('/api/admin/users', 'GET').then(usersResponse => {
        const users = usersResponse.success ? usersResponse.data : [];
        
        tbody.innerHTML = roles.map(role => {
            // 统计该角色的用户数
            const userCount = users.filter(u => u.groupId === role.id).length;
            
            // 检查 is_admin 字段（注意字段名可能是 admin 或 isAdmin）
            const hasAdminPermission = role.admin === true || role.admin === 1 || role.isAdmin === true;
            
            const uploadSpeed = role.uploadSpeedLimit || 0;
            const downloadSpeed = role.downloadSpeedLimit || 0;
            
            return `
                <tr>
                    <td>${role.id}</td>
                    <td>${role.name}</td>
                    <td>${formatFileSize(role.quota)}</td>
                    <td>${uploadSpeed === 0 ? '<span style="color: #27ae60;">不限速</span>' : uploadSpeed + ' MB/s'}</td>
                    <td>${downloadSpeed === 0 ? '<span style="color: #27ae60;">不限速</span>' : downloadSpeed + ' MB/s'}</td>
                    <td>${hasAdminPermission ? '<span style="color: #e74c3c; font-weight: bold;">✓ 是</span>' : '<span style="color: #999;">否</span>'}</td>
                    <td>${userCount}</td>
                    <td>${formatDate(role.createdAt)}</td>
                    <td>
                        <button class="action-btn btn-edit" onclick="openEditRoleModal(${role.id})">
                            <i class="fas fa-edit"></i> 编辑
                        </button>
                        ${userCount === 0 ? `
                        <button class="action-btn btn-delete" onclick="deleteRole(${role.id})">
                            <i class="fas fa-trash"></i> 删除
                        </button>
                        ` : '<span style="color: #999; font-size: 12px;">有用户使用</span>'}
                    </td>
                </tr>
            `;
        }).join('');
    });
}

function openAddRoleModal() {
    document.getElementById('roleModalTitle').textContent = '添加角色';
    document.getElementById('roleId').value = '';
    document.getElementById('roleName').value = '';
    document.getElementById('roleQuota').value = '5';
    document.getElementById('roleUploadSpeed').value = '5';
    document.getElementById('roleDownloadSpeed').value = '1';
    document.getElementById('roleIsAdmin').checked = false;
    document.getElementById('roleModal').style.display = 'block';
}

function openEditRoleModal(roleId) {
    makeRequest('/api/admin/groups', 'GET')
        .then(response => {
            if (response.success) {
                const role = response.data.find(r => r.id === roleId);
                if (role) {
                    document.getElementById('roleModalTitle').textContent = '编辑角色';
                    document.getElementById('roleId').value = role.id;
                    document.getElementById('roleName').value = role.name;
                    document.getElementById('roleQuota').value = (role.quota / (1024 * 1024 * 1024)).toFixed(2);
                    document.getElementById('roleUploadSpeed').value = role.uploadSpeedLimit || 0;
                    document.getElementById('roleDownloadSpeed').value = role.downloadSpeedLimit || 0;
                    // 确保正确设置管理员权限复选框状态
                    // 由于后端使用Gson序列化，getter方法isAdmin()会生成admin字段
                    const isAdmin = role.admin === true || role.admin === 1 || role.admin === 'true';
                    document.getElementById('roleIsAdmin').checked = isAdmin;
                    document.getElementById('roleModal').style.display = 'block';
                    
                    // 确保在模态框显示后再次检查复选框状态
                    setTimeout(() => {
                        document.getElementById('roleIsAdmin').checked = isAdmin;
                    }, 50);
                }
            }
        });
}

function closeRoleModal() {
    document.getElementById('roleModal').style.display = 'none';
}

// 绑定角色表单提交
const roleForm = document.getElementById('roleForm');
if (roleForm) {
    roleForm.addEventListener('submit', function(e) {
        e.preventDefault();
        
        const roleId = document.getElementById('roleId').value;
        const name = document.getElementById('roleName').value;
        const quota = parseFloat(document.getElementById('roleQuota').value) * 1024 * 1024 * 1024;
        const uploadSpeed = parseInt(document.getElementById('roleUploadSpeed').value);
        const downloadSpeed = parseInt(document.getElementById('roleDownloadSpeed').value);
        const isAdmin = document.getElementById('roleIsAdmin').checked;
        
        const action = roleId ? 'updateGroup' : 'addGroup';
        const data = {
            action: action,
            name: name,
            quota: quota.toString(),
            uploadSpeedLimit: uploadSpeed.toString(),
            downloadSpeedLimit: downloadSpeed.toString(),
            isAdmin: isAdmin.toString()
        };
        
        if (roleId) {
            data.id = roleId;
        }
        
        makeRequest('/api/admin/groups', 'POST', data)
            .then(response => {
                if (response.success) {
                    alert(roleId ? '角色更新成功' : '角色添加成功');
                    closeRoleModal();
                    loadRoles();
                } else {
                    alert('操作失败: ' + response.message);
                }
            });
    });
}

function deleteRole(roleId) {
    if (!confirm('确定要删除此角色吗？')) {
        return;
    }
    
    makeRequest('/api/admin/groups', 'POST', {
        action: 'deleteGroup',
        id: roleId.toString()
    }).then(response => {
        if (response.success) {
            alert('角色删除成功');
            loadRoles();
        } else {
            alert('删除失败: ' + response.message);
        }
    });
}

// 订单管理
function loadOrders() {
    makeRequest('/api/admin/orders', 'GET')
        .then(response => {
            if (response.success) {
                renderOrders(response.data);
                updateOrderStats(response.data);
            } else {
                alert('加载订单失败: ' + response.message);
            }
        });
}

function renderOrders(orders) {
    const tbody = document.getElementById('ordersTableBody');
    
    if (orders.length === 0) {
        tbody.innerHTML = '<tr><td colspan="6" style="text-align: center;">暂无订单</td></tr>';
        return;
    }
    
    tbody.innerHTML = orders.map(order => `
        <tr>
            <td>${order.id}</td>
            <td>${order.username}</td>
            <td>${order.quotaGB} GB</td>
            <td style="color: #e74c3c; font-weight: bold;">¥${order.amount}</td>
            <td><span style="color: #27ae60;">已完成</span></td>
            <td>${formatDate(order.createTime)}</td>
        </tr>
    `).join('');
}

function updateOrderStats(orders) {
    document.getElementById('totalOrders').textContent = orders.length;
    
    let totalRevenue = 0;
    let todayOrders = 0;
    const today = new Date().setHours(0, 0, 0, 0);
    
    orders.forEach(order => {
        totalRevenue += order.amount;
        if (new Date(order.createTime).setHours(0, 0, 0, 0) === today) {
            todayOrders++;
        }
    });
    
    document.getElementById('totalRevenue').textContent = '¥' + totalRevenue.toFixed(2);
    document.getElementById('todayOrders').textContent = todayOrders;
}

// 商品管理
function loadProducts() {
    makeRequest('/api/admin/products', 'GET')
        .then(response => {
            if (response.success) {
                renderProducts(response.data);
            } else {
                alert('加载商品失败: ' + response.message);
            }
        });
}

function renderProducts(products) {
    const tbody = document.getElementById('productsTableBody');
    
    if (products.length === 0) {
        tbody.innerHTML = '<tr><td colspan="8" style="text-align: center;">暂无商品</td></tr>';
        return;
    }
    
    tbody.innerHTML = products.map(product => `
        <tr>
            <td>${product.id}</td>
            <td>${product.name}</td>
            <td>${product.quotaGB} GB</td>
            <td style="color: #e74c3c; font-weight: bold;">¥${product.price}</td>
            <td>${product.isActive ? '<span style="color: #27ae60;">启用</span>' : '<span style="color: #999;">禁用</span>'}</td>
            <td>${product.description || '-'}</td>
            <td>${formatDate(product.createTime)}</td>
            <td>
                <button class="action-btn btn-edit" onclick="openEditProductModal(${product.id})">
                    <i class="fas fa-edit"></i> 编辑
                </button>
                <button class="action-btn btn-delete" onclick="toggleProductStatus(${product.id}, ${!product.isActive})">
                    <i class="fas fa-${product.isActive ? 'times' : 'check'}"></i> ${product.isActive ? '禁用' : '启用'}
                </button>
            </td>
        </tr>
    `).join('');
}

function openAddProductModal() {
    document.getElementById('productModalTitle').textContent = '添加商品';
    document.getElementById('productId').value = '';
    document.getElementById('productName').value = '';
    document.getElementById('productQuota').value = '10';
    document.getElementById('productPrice').value = '9.9';
    document.getElementById('productDescription').value = '';
    document.getElementById('productActive').checked = true;
    document.getElementById('productModal').style.display = 'block';
}

function openEditProductModal(productId) {
    makeRequest('/api/admin/products', 'GET', { productId: productId })
        .then(response => {
            if (response.success && response.data) {
                const product = response.data;
                document.getElementById('productModalTitle').textContent = '编辑商品';
                document.getElementById('productId').value = product.id;
                document.getElementById('productName').value = product.name;
                document.getElementById('productQuota').value = product.quotaGB;
                document.getElementById('productPrice').value = product.price;
                document.getElementById('productDescription').value = product.description || '';
                document.getElementById('productActive').checked = product.isActive;
                document.getElementById('productModal').style.display = 'block';
            } else {
                alert('获取商品信息失败: ' + response.message);
            }
        });
}

function closeProductModal() {
    document.getElementById('productModal').style.display = 'none';
}

// 添加商品模态框
const productModal = document.createElement('div');
productModal.id = 'productModal';
productModal.className = 'modal';
productModal.innerHTML = `
    <div class="modal-content">
        <div class="modal-header">
            <h2 id="productModalTitle">添加商品</h2>
            <span class="close" onclick="closeProductModal()">&times;</span>
        </div>
        <form id="productForm">
            <input type="hidden" id="productId">
            <div class="form-group">
                <label>商品名称</label>
                <input type="text" id="productName" required>
            </div>
            <div class="form-group">
                <label>配额 (GB)</label>
                <input type="number" id="productQuota" step="0.1" min="0.1" required>
            </div>
            <div class="form-group">
                <label>价格 (元)</label>
                <input type="number" id="productPrice" step="0.01" min="0.01" required>
            </div>
            <div class="form-group">
                <label>描述</label>
                <textarea id="productDescription" rows="3" style="width: 100%; padding: 8px; border: 1px solid #ddd; border-radius: 4px;"></textarea>
            </div>
            <div class="form-group">
                <label>
                    <input type="checkbox" id="productActive">
                    启用商品
                </label>
            </div>
            <div class="form-actions">
                <button type="button" class="btn-secondary" onclick="closeProductModal()">取消</button>
                <button type="submit" class="btn-primary">保存</button>
            </div>
        </form>
    </div>
`;

// 添加模态框到页面
document.body.appendChild(productModal);

// 绑定商品表单提交
document.getElementById('productForm').addEventListener('submit', function(e) {
    e.preventDefault();
    
    const productId = document.getElementById('productId').value;
    const name = document.getElementById('productName').value;
    const quota = parseFloat(document.getElementById('productQuota').value);
    const price = parseFloat(document.getElementById('productPrice').value);
    const description = document.getElementById('productDescription').value;
    const isActive = document.getElementById('productActive').checked;
    
    const action = productId ? 'updateProduct' : 'addProduct';
    const data = {
        action: action,
        name: name,
        quotaGB: quota.toString(),
        price: price.toString(),
        description: description,
        isActive: isActive.toString()
    };
    
    if (productId) {
        data.productId = productId;
    }
    
    makeRequest('/api/admin/products', 'POST', data)
        .then(response => {
            if (response.success) {
                alert(productId ? '商品更新成功' : '商品添加成功');
                closeProductModal();
                loadProducts();
            } else {
                alert('操作失败: ' + response.message);
            }
        });
});

function toggleProductStatus(productId, newStatus) {
    const action = newStatus ? 'enableProduct' : 'disableProduct';
    
    makeRequest('/api/admin/products', 'POST', {
        action: action,
        productId: productId.toString()
    }).then(response => {
        if (response.success) {
            alert(newStatus ? '商品已启用' : '商品已禁用');
            loadProducts();
        } else {
            alert('操作失败: ' + response.message);
        }
    });
}

// 点击模态框外部关闭
window.onclick = function(event) {
    if (event.target.classList.contains('modal')) {
        event.target.style.display = 'none';
    }
};
