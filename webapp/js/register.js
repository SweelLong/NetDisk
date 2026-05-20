document.addEventListener('DOMContentLoaded', function() {
    const registerForm = document.getElementById('registerForm');
    const errorMessage = document.getElementById('errorMessage');
    const usernameInput = document.getElementById('username');
    const emailInput = document.getElementById('email');
    const passwordInput = document.getElementById('password');

    // 为输入框添加事件监听器，当用户开始输入时隐藏错误信息
    usernameInput.addEventListener('input', function() {
        errorMessage.classList.remove('show');
    });

    emailInput.addEventListener('input', function() {
        errorMessage.classList.remove('show');
    });

    passwordInput.addEventListener('input', function() {
        errorMessage.classList.remove('show');
    });

    registerForm.addEventListener('submit', function(e) {
        e.preventDefault();

        const username = document.getElementById('username').value;
        const email = document.getElementById('email').value;
        const password = document.getElementById('password').value;

        if (!username || !email || !password) {
            errorMessage.textContent = '请填写所有必填字段';
            errorMessage.classList.add('show');
            return;
        }

        // Simple email validation
        const emailRegex = /^[^\s@]+@[^\s@]+\.[^\s@]+$/;
        if (!emailRegex.test(email)) {
            errorMessage.textContent = '请输入有效的邮箱地址';
            errorMessage.classList.add('show');
            return;
        }

        // Send registration request
        makeRequest('/api/auth', 'POST', {
            action: 'register',
            username: username,
            email: email,
            password: password
        }).then(response => {
            if (response.success) {
                // Automatically login after successful registration
                setCurrentUser(response.data);
                window.location.href = 'index.html';
            } else {
                errorMessage.textContent = response.message || '注册失败';
                errorMessage.classList.add('show');
            }
        });
    });
});
