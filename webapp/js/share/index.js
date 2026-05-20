// 确保页面加载完成后执行
document.addEventListener('DOMContentLoaded', function() {
    console.log('Share index page loaded, API_BASE_URL:', API_BASE_URL);
    
    // 绑定密码验证相关事件
    bindPasswordModalEvents();
});

// 检查分享码
function checkShareCode() {
    const shareCodeInput = document.getElementById('shareCodeInput');
    const shareResult = document.getElementById('shareResult');
    const shareCode = shareCodeInput.value.trim();
    
    if (!shareCode) {
        shareResult.innerHTML = '<div class="error-message show">请输入分享码</div>';
        return;
    }
    
    // 输入分享码后直接跳转到/share/{shareCode}路由
    window.location.href = `/share/${shareCode}`;
}

// 重置分享页面
function resetSharePage() {
    window.location.reload();
}