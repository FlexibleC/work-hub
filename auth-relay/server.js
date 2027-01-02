const http = require('http');

const PORT = process.env.PORT || 8080;

const FIREBASE_CONFIG = {
  apiKey: 'AIzaSyAFlaQcSWJ7UNXfeomMQ3Oja6cbqYRUYPI',
  authDomain: 'galvanized-agility-73zd3.firebaseapp.com',
  projectId: 'galvanized-agility-73zd3',
  appId: '1:1009756038728:web:548832bb61f65e61491a7d',
};

const HTML = `<!DOCTYPE html>
<html lang="vi">
<head>
  <meta charset="UTF-8" />
  <meta name="viewport" content="width=device-width, initial-scale=1.0" />
  <title>WorkHub — Đăng nhập Google Cloud</title>
  <style>
    * { box-sizing: border-box; }
    body {
      font-family: system-ui, -apple-system, 'Segoe UI', Roboto, sans-serif;
      background: #f4f6fa;
      color: #0f172a;
      display: grid;
      place-items: center;
      min-height: 100vh;
      margin: 0;
      padding: 20px;
    }
    .card {
      background: #fff;
      border-radius: 18px;
      padding: 28px 24px;
      max-width: 420px;
      width: 100%;
      box-shadow: 0 10px 30px rgba(15, 23, 42, 0.08);
      text-align: center;
    }
    .logo {
      width: 52px;
      height: 52px;
      border-radius: 14px;
      background: linear-gradient(135deg, #2563eb, #10b981);
      color: #fff;
      font-weight: 800;
      font-size: 24px;
      display: grid;
      place-items: center;
      margin: 0 auto 14px;
    }
    h2 { margin: 0 0 8px; font-size: 20px; }
    p { color: #475569; font-size: 14px; line-height: 1.5; margin: 0 0 18px; }
    .btn {
      display: inline-block;
      width: 100%;
      background: #2563eb;
      color: #fff;
      border: none;
      border-radius: 12px;
      padding: 14px 16px;
      font-size: 15px;
      font-weight: 600;
      cursor: pointer;
      text-decoration: none;
    }
    .btn-success { background: #10b981; margin-top: 12px; }
    .btn:disabled { opacity: 0.6; }
    .ok { color: #059669; font-weight: 600; }
    .err { color: #dc2626; font-size: 13px; margin-top: 12px; word-break: break-word; }
  </style>
</head>
<body>
  <div class="card">
    <div class="logo">W</div>
    <h2>WorkHub • Google Cloud</h2>
    <p id="status">Nhấn nút bên dưới để đăng nhập tài khoản Google và đồng bộ dữ liệu thời gian thực.</p>
    <button id="loginBtn" class="btn">Đăng nhập bằng tài khoản Google</button>
    <a id="openAppBtn" class="btn btn-success" style="display:none" href="#">Mở lại ứng dụng WorkHub</a>
    <div id="err" class="err"></div>
  </div>

  <script type="module">
    import { initializeApp } from 'https://www.gstatic.com/firebasejs/10.14.1/firebase-app.js';
    import { getAuth, GoogleAuthProvider, signInWithPopup } from 'https://www.gstatic.com/firebasejs/10.14.1/firebase-auth.js';

    const app = initializeApp(${JSON.stringify(FIREBASE_CONFIG)});
    const auth = getAuth(app);
    const provider = new GoogleAuthProvider();
    provider.setCustomParameters({ prompt: 'select_account' });

    const params = new URLSearchParams(window.location.search);
    const platform = params.get('platform') || 'android';
    const port = params.get('port') || '';

    const statusEl = document.getElementById('status');
    const loginBtn = document.getElementById('loginBtn');
    const openAppBtn = document.getElementById('openAppBtn');
    const errEl = document.getElementById('err');

    loginBtn.addEventListener('click', async () => {
      errEl.textContent = '';
      loginBtn.disabled = true;
      statusEl.textContent = 'Đang mở cửa sổ chọn tài khoản Google...';

      try {
        const result = await signInWithPopup(auth, provider);
        const user = result.user;
        const idToken = await user.getIdToken(true);
        const refreshToken = user.refreshToken || '';
        const uid = user.uid;
        const email = user.email || '';

        if (platform === 'windows' && port) {
          const qs = new URLSearchParams({ uid, email, idToken, refreshToken }).toString();
          const cbUrl = 'http://127.0.0.1:' + encodeURIComponent(port) + '/callback?' + qs;
          openAppBtn.href = cbUrl;
          openAppBtn.textContent = 'Hoàn tất đăng nhập trên Windows WorkHub';
          openAppBtn.style.display = 'inline-block';
          loginBtn.style.display = 'none';
          statusEl.innerHTML = '<span class="ok">Đăng nhập thành công (' + email + ')!</span><br/>Đang chuyển phiên đăng nhập về ứng dụng WorkHub trên Windows...';
          window.location.href = cbUrl;
        } else {
          const frag = new URLSearchParams({ uid, email, idToken, refreshToken }).toString();
          const deepLink = 'workhub://auth-callback#' + frag;
          openAppBtn.href = deepLink;
          openAppBtn.style.display = 'inline-block';
          loginBtn.style.display = 'none';
          statusEl.innerHTML = '<span class="ok">Đăng nhập thành công (' + email + ')!</span><br/>Đang tự động quay lại ứng dụng WorkHub... (Nếu chưa tự chuyển, hãy chạm nút màu xanh bên dưới).';
          window.location.href = deepLink;
        }
      } catch (e) {
        loginBtn.disabled = false;
        statusEl.textContent = 'Không thể hoàn tất đăng nhập Google.';
        errEl.textContent = (e && e.code ? '[' + e.code + '] ' : '') + (e && e.message ? e.message : String(e));
      }
    });
  </script>
</body>
</html>`;

const server = http.createServer((req, res) => {
  const path = (req.url || '/').split('?')[0];
  if (path === '/healthz') {
    res.writeHead(200, { 'Content-Type': 'text/plain' });
    res.end('ok');
    return;
  }
  res.writeHead(200, { 'Content-Type': 'text/html; charset=utf-8' });
  res.end(HTML);
});

server.listen(PORT, () => {
  console.log('WorkHub Auth Relay listening on port', PORT);
});
