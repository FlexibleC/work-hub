import http from 'http';
import { shell } from 'electron';
import { DailyLog, DriveSyncStatus, WorkspaceData } from '../shared/types';
import { LocalStorage, CloudAuthSession } from './storage';
import { mergeDailyLogs, mergeWorkspaces } from './syncEngine';

const PROJECT_ID = 'galvanized-agility-73zd3';
const DATABASE_ID = 'workhub-db';
const API_KEY = 'AIzaSyAFlaQcSWJ7UNXfeomMQ3Oja6cbqYRUYPI';
const AUTH_DOMAIN = 'galvanized-agility-73zd3.firebaseapp.com';
const APP_ID = '1:1009756038728:web:548832bb61f65e61491a7d';
const FIRESTORE_BASE = `https://firestore.googleapis.com/v1/projects/${PROJECT_ID}/databases/${DATABASE_ID}/documents`;

export class FirebaseCloudSync {
  private syncing = false;
  private lastSyncedAt?: string;
  private lastError?: string;

  constructor(private readonly storage: LocalStorage) {}

  getStatus(): DriveSyncStatus {
    const session = this.storage.readCloudSession();
    return {
      connected: Boolean(session?.idToken),
      accountEmail: session?.email,
      lastSyncedAt: this.lastSyncedAt,
      syncing: this.syncing,
      error: this.lastError,
      folderName: `${PROJECT_ID}/${DATABASE_ID}`,
    };
  }

  signOut(): DriveSyncStatus {
    this.storage.clearCloudSession();
    this.lastError = undefined;
    return this.getStatus();
  }

  async signInWithGoogle(): Promise<DriveSyncStatus> {
    const session = await this.waitForBrowserSignIn();
    this.storage.writeCloudSession(session);
    this.lastError = undefined;
    return this.getStatus();
  }

  private waitForBrowserSignIn(): Promise<CloudAuthSession> {
    return new Promise((resolve, reject) => {
      const server = http.createServer((req, res) => {
        const urlPath = (req.url ?? '/').split('?')[0];
        res.setHeader('Access-Control-Allow-Origin', '*');
        res.setHeader('Access-Control-Allow-Methods', 'POST, OPTIONS');
        res.setHeader('Access-Control-Allow-Headers', 'Content-Type');

        if (req.method === 'OPTIONS') {
          res.writeHead(204);
          res.end();
          return;
        }

        if (req.method === 'POST' && urlPath === '/done') {
          let body = '';
          req.on('data', (chunk) => (body += chunk));
          req.on('end', () => {
            try {
              const payload = JSON.parse(body) as {
                uid: string;
                email?: string;
                idToken: string;
                refreshToken: string;
              };
              res.writeHead(200, { 'Content-Type': 'application/json' });
              res.end('{"ok":true}');
              server.close();
              resolve({
                uid: payload.uid,
                email: payload.email,
                idToken: payload.idToken,
                refreshToken: payload.refreshToken,
                expiryDate: Date.now() + 55 * 60_000,
              });
            } catch (err) {
              res.writeHead(400);
              res.end('Bad Request');
              server.close();
              reject(err);
            }
          });
          return;
        }

        res.writeHead(404);
        res.end('Not found');
      });

      server.listen(0, '127.0.0.1', () => {
        const address = server.address();
        const port = typeof address === 'object' && address ? address.port : 0;
        shell.openExternal(
          `https://workhub-auth-1009756038728.asia-southeast1.run.app/?platform=windows&port=${port}`
        );
      });

      setTimeout(() => {
        server.close();
        reject(new Error('Hết thời gian chờ đăng nhập Google Cloud (3 phút).'));
      }, 180_000);
    });
  }

  private buildLoginHtml(): string {
    return `<!DOCTYPE html>
<html lang="vi">
<head>
  <meta charset="UTF-8" />
  <title>WorkHub — Đăng nhập Google Cloud</title>
  <style>
    body { font-family: 'Segoe UI', system-ui, sans-serif; background: #f4f6fa; color: #0f172a; display: grid; place-items: center; min-height: 100vh; margin: 0; }
    .card { background: #fff; border-radius: 16px; padding: 32px; max-width: 420px; width: 92%; box-shadow: 0 8px 28px rgba(15,23,42,0.08); text-align: center; }
    button { margin-top: 16px; width: 100%; background: #2563eb; color: #fff; border: none; border-radius: 10px; padding: 13px 16px; font-size: 15px; font-weight: 600; cursor: pointer; }
    .ok { color: #10b981; font-weight: 700; }
    .err { color: #ef4444; font-size: 13px; margin-top: 10px; }
  </style>
</head>
<body>
  <div class="card">
    <h2>WorkHub • Google Cloud</h2>
    <p id="status">Đang kiểm tra phiên đăng nhập Google...</p>
    <button id="loginBtn" style="display:none">Đăng nhập bằng tài khoản Google</button>
    <div id="err" class="err"></div>
  </div>
  <script type="module">
    import { initializeApp } from 'https://www.gstatic.com/firebasejs/10.14.1/firebase-app.js';
    import { getAuth, GoogleAuthProvider, signInWithRedirect, getRedirectResult, onAuthStateChanged } from 'https://www.gstatic.com/firebasejs/10.14.1/firebase-auth.js';

    const app = initializeApp({
      apiKey: '${API_KEY}',
      authDomain: '${AUTH_DOMAIN}',
      projectId: '${PROJECT_ID}',
      appId: '${APP_ID}'
    });
    const auth = getAuth(app);
    const provider = new GoogleAuthProvider();
    const statusEl = document.getElementById('status');
    const btn = document.getElementById('loginBtn');
    const errEl = document.getElementById('err');

    async function finishSignIn(user) {
      statusEl.textContent = 'Đang đồng bộ phiên về ứng dụng WorkHub...';
      const idToken = await user.getIdToken(true);
      await fetch('/done', {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({
          uid: user.uid,
          email: user.email || '',
          idToken,
          refreshToken: user.refreshToken || ''
        })
      });
      statusEl.innerHTML = '<span class="ok">Đăng nhập thành công (' + (user.email || '') + ')!</span><br/><br/>Bạn có thể đóng tab này và quay lại ứng dụng WorkHub.';
      btn.style.display = 'none';
    }

    btn.onclick = () => {
      errEl.textContent = '';
      statusEl.textContent = 'Đang chuyển sang trang đăng nhập Google...';
      signInWithRedirect(auth, provider);
    };

    try {
      const res = await getRedirectResult(auth);
      if (res && res.user) {
        await finishSignIn(res.user);
      } else {
        onAuthStateChanged(auth, async (user) => {
          if (user) {
            await finishSignIn(user);
          } else {
            statusEl.textContent = 'Nhấn nút bên dưới để đăng nhập Google và đồng bộ thời gian thực với Google Cloud Firestore.';
            btn.style.display = 'block';
          }
        });
      }
    } catch (e) {
      errEl.textContent = e.message || String(e);
      btn.style.display = 'block';
    }
  </script>
</body>
</html>`;
  }

  private async getValidSession(): Promise<CloudAuthSession> {
    const current = this.storage.readCloudSession();
    if (!current) throw new Error('Chưa đăng nhập Google Cloud.');
    if (Date.now() < current.expiryDate) return current;

    const res = await fetch(`https://securetoken.googleapis.com/v1/token?key=${API_KEY}`, {
      method: 'POST',
      headers: { 'Content-Type': 'application/x-www-form-urlencoded' },
      body: new URLSearchParams({
        grant_type: 'refresh_token',
        refresh_token: current.refreshToken,
      }),
    });
    if (!res.ok) {
      throw new Error('Phiên Google Cloud đã hết hạn. Vui lòng đăng nhập lại.');
    }
    const json = (await res.json()) as {
      id_token: string;
      refresh_token: string;
      expires_in: string;
    };
    const updated: CloudAuthSession = {
      ...current,
      idToken: json.id_token,
      refreshToken: json.refresh_token,
      expiryDate: Date.now() + (Number(json.expires_in || 3600) - 120) * 1000,
    };
    this.storage.writeCloudSession(updated);
    return updated;
  }

  async syncNow(): Promise<{ workspace: WorkspaceData; status: DriveSyncStatus }> {
    if (this.syncing) {
      return { workspace: this.storage.readWorkspace(), status: this.getStatus() };
    }
    this.syncing = true;
    this.lastError = undefined;

    try {
      const session = await this.getValidSession();
      const { uid, idToken } = session;

      // 1. Sync workspace doc
      const wsUrl = `${FIRESTORE_BASE}/users/${uid}/workspaces/main`;
      const localWs = this.storage.readWorkspace();
      const remoteWs = await this.fetchWorkspaceDoc(wsUrl, idToken);
      const mergedWs = remoteWs ? mergeWorkspaces(localWs, remoteWs) : localWs;
      this.storage.writeWorkspace(mergedWs);
      await this.writeWorkspaceDoc(wsUrl, idToken, uid, mergedWs);

      // 2. Sync daily logs collection
      const logsUrl = `${FIRESTORE_BASE}/users/${uid}/daily_logs?pageSize=200`;
      const remoteLogs = await this.fetchDailyLogDocs(logsUrl, idToken);
      const remoteByDate = new Map<string, DailyLog>(remoteLogs.map((l) => [l.date, l]));
      const allDates = new Set<string>([
        ...this.storage.listDailyLogDates(),
        ...remoteByDate.keys(),
      ]);

      for (const date of allDates) {
        const localLog = this.storage.readDailyLog(date);
        const remoteLog = remoteByDate.get(date) ?? null;
        const winner = mergeDailyLogs(localLog, remoteLog);
        if (!winner) continue;
        this.storage.writeDailyLog(winner);
        if (!remoteLog || winner.updatedAt !== remoteLog.updatedAt) {
          await this.writeDailyLogDoc(
            `${FIRESTORE_BASE}/users/${uid}/daily_logs/${date}`,
            idToken,
            uid,
            winner
          );
        }
      }

      this.lastSyncedAt = new Date().toISOString();
      return { workspace: mergedWs, status: this.getStatus() };
    } catch (err) {
      this.lastError = err instanceof Error ? err.message : String(err);
      return { workspace: this.storage.readWorkspace(), status: this.getStatus() };
    } finally {
      this.syncing = false;
    }
  }

  private async fetchWorkspaceDoc(url: string, token: string): Promise<WorkspaceData | null> {
    const res = await fetch(url, { headers: { Authorization: `Bearer ${token}` } });
    if (res.status === 404) return null;
    if (!res.ok) throw new Error(`Lỗi đọc Firestore (${res.status}): ${await res.text()}`);
    const doc = (await res.json()) as {
      fields?: { payloadJson?: { stringValue?: string } };
    };
    const payloadJson = doc.fields?.payloadJson?.stringValue;
    return payloadJson ? (JSON.parse(payloadJson) as WorkspaceData) : null;
  }

  private async writeWorkspaceDoc(
    url: string,
    token: string,
    uid: string,
    ws: WorkspaceData
  ): Promise<void> {
    const res = await fetch(url, {
      method: 'PATCH',
      headers: {
        Authorization: `Bearer ${token}`,
        'Content-Type': 'application/json',
      },
      body: JSON.stringify({
        fields: {
          ownerUid: { stringValue: uid },
          schemaVersion: { integerValue: '1' },
          updatedAt: { stringValue: ws.updatedAt },
          payloadJson: { stringValue: JSON.stringify(ws) },
        },
      }),
    });
    if (!res.ok) throw new Error(`Lỗi lưu Firestore (${res.status}): ${await res.text()}`);
  }

  private async fetchDailyLogDocs(url: string, token: string): Promise<DailyLog[]> {
    const res = await fetch(url, { headers: { Authorization: `Bearer ${token}` } });
    if (res.status === 404) return [];
    if (!res.ok) throw new Error(`Lỗi đọc nhật ký Firestore (${res.status})`);
    const json = (await res.json()) as {
      documents?: Array<{ fields?: Record<string, { stringValue?: string }> }>;
    };
    return (json.documents ?? [])
      .map((d) => {
        const f = d.fields ?? {};
        const date = f.date?.stringValue ?? '';
        if (!date) return null;
        return {
          date,
          updatedAt: f.updatedAt?.stringValue ?? '',
          device: f.device?.stringValue ?? 'unknown',
          doneSection: f.doneSection?.stringValue ?? '',
          statusSection: f.statusSection?.stringValue ?? '',
          planSection: f.planSection?.stringValue ?? '',
        } as DailyLog;
      })
      .filter((x): x is DailyLog => x !== null);
  }

  private async writeDailyLogDoc(
    url: string,
    token: string,
    uid: string,
    log: DailyLog
  ): Promise<void> {
    const res = await fetch(url, {
      method: 'PATCH',
      headers: {
        Authorization: `Bearer ${token}`,
        'Content-Type': 'application/json',
      },
      body: JSON.stringify({
        fields: {
          ownerUid: { stringValue: uid },
          date: { stringValue: log.date },
          updatedAt: { stringValue: log.updatedAt },
          device: { stringValue: log.device || 'windows-desktop' },
          doneSection: { stringValue: log.doneSection },
          statusSection: { stringValue: log.statusSection },
          planSection: { stringValue: log.planSection },
        },
      }),
    });
    if (!res.ok) throw new Error(`Lỗi lưu nhật ký ${log.date} lên Firestore (${res.status})`);
  }
}
