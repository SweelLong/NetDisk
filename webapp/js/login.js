document.addEventListener('DOMContentLoaded', function() {
    const loginForm = document.getElementById('loginForm');
    const errorMessage = document.getElementById('errorMessage');
    const usernameInput = document.getElementById('username');
    const passwordInput = document.getElementById('password');

    // 为输入框添加事件监听器，当用户开始输入时隐藏错误信息
    usernameInput.addEventListener('input', function() {
        errorMessage.classList.remove('show');
    });

    passwordInput.addEventListener('input', function() {
        errorMessage.classList.remove('show');
    });

    loginForm.addEventListener('submit', function(e) {
        e.preventDefault();

        const username = document.getElementById('username').value;
        const password = document.getElementById('password').value;

        if (!username || !password) {
            errorMessage.textContent = '请输入用户名和密码';
            errorMessage.classList.add('show');
            return;
        }

        // Send login request
        makeRequest('/api/auth', 'POST', {
            action: 'login',
            username: username,
            password: password
        }).then(response => {
            if (response.success) {
                setCurrentUser(response.data);
                window.location.href = 'file-manager.html';
            } else {
                errorMessage.textContent = response.message || '登录失败';
                errorMessage.classList.add('show');
            }
        });
    });
});
