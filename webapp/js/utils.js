// API configuration
const API_BASE_URL = `${window.location.protocol}//${window.location.host}`;

// User authentication
let currentUser = null;

// Get current user from localStorage
function getCurrentUser() {
    if (!currentUser) {
        const userStr = localStorage.getItem('netdisk_user');
        if (userStr) {
            currentUser = JSON.parse(userStr);
        }
    }
    return currentUser;
}

// Set current user in localStorage
function setCurrentUser(user) {
    currentUser = user;
    localStorage.setItem('netdisk_user', JSON.stringify(user));
    
    // 触发自定义事件，通知其他组件用户信息已更新
    if (typeof window !== 'undefined' && window.dispatchEvent) {
        window.dispatchEvent(new CustomEvent('userUpdated', { detail: user }));
    }
}

// 监听localStorage变化，用于跨标签页同步用户信息
if (typeof window !== 'undefined' && window.addEventListener) {
    window.addEventListener('storage', function(e) {
        if (e.key === 'netdisk_user' && e.newValue !== e.oldValue) {
            // 当localStorage中的用户信息发生变化时，更新当前页面的用户信息
            currentUser = e.newValue ? JSON.parse(e.newValue) : null;
            
            // 触发自定义事件，通知其他组件用户信息已更新
            window.dispatchEvent(new CustomEvent('userUpdated', { detail: currentUser }));
        }
    });
    
    // 同时监听自定义的用户更新事件
    window.addEventListener('userUpdated', function(e) {
        // 可以在这里添加页面特定的更新逻辑
    });
}

// Logout user
function logout() {
    currentUser = null;
    localStorage.removeItem('netdisk_user');
    window.location.href = 'login.html';
}

// Check if user is logged in
function isLoggedIn() {
    return getCurrentUser() !== null;
}

// Redirect to login page if not logged in
function checkLogin() {
    if (!isLoggedIn()) {
        window.location.href = 'login.html';
    }
}

// Check if user is admin
function isAdmin() {
    const user = getCurrentUser();
    return user && user.role === 'admin';
}

// API request functions
function makeRequest(endpoint, method, data, headers = {}) {
    const user = getCurrentUser();
    if (user) {
        headers['userId'] = user.id;
    }

    const options = {
        method: method,
        headers: {
            'Content-Type': 'application/json',
            ...headers
        }
    };

    if (data) {
        // 根据Content-Type决定如何处理数据
        if (options.headers['Content-Type'] === 'application/json') {
            options.body = JSON.stringify(data);
        } else {
            options.body = new URLSearchParams(data).toString();
        }
    }

    return fetch(`${API_BASE_URL}${endpoint}`, options)
        .then(response => {
            return response.json().then(data => {
                // 添加HTTP状态码到响应结果中
                return { ...data, status: response.status };
            });
        })
        .catch(error => {
            console.error('API请求失败:', error);
            return { success: false, message: '网络错误' };
        });
}

// Format file size
function formatFileSize(bytes) {
    // 处理无效输入
    if (bytes === null || bytes === undefined || isNaN(bytes)) {
        return '0 B';
    }
    if (bytes === 0) return '0 B';
    const k = 1024;
    const sizes = ['B', 'KB', 'MB', 'GB', 'TB'];
    const i = Math.floor(Math.log(bytes) / Math.log(k));
    return parseFloat((bytes / Math.pow(k, i)).toFixed(2)) + ' ' + sizes[i];
}

// Format date
function formatDate(timestamp) {
    // 处理无效输入
    if (timestamp === null || timestamp === undefined || isNaN(timestamp)) {
        return '未知时间';
    }
    const date = new Date(timestamp);
    // 检查日期是否有效
    if (isNaN(date.getTime())) {
        return '无效时间';
    }
    return date.toLocaleString();
}
