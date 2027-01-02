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
      pendingSync: this.storage.hasPendingSync(),
      error: this.lastError,
      folderName: `${PROJECT_ID}/${DATABASE_ID}`,
    };
  }

  signOut(): DriveSyncStatus {
    this.storage.clearCloudSession();
    this.storage.setPendingSync(false);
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
        const parsedUrl = new URL(req.url ?? '/', 'http://127.0.0.1');
        const urlPath = parsedUrl.pathname;
        res.setHeader('Access-Control-Allow-Origin', '*');
        res.setHeader('Access-Control-Allow-Private-Network', 'true');
        res.setHeader('Access-Control-Allow-Methods', 'GET, POST, OPTIONS');
        res.setHeader('Access-Control-Allow-Headers', 'Content-Type');

        if (req.method === 'OPTIONS') {
          res.writeHead(204);
          res.end();
          return;
        }

        if (req.method === 'GET' && urlPath === '/callback') {
          const uid = parsedUrl.searchParams.get('uid') ?? '';
          const email = parsedUrl.searchParams.get('email') ?? undefined;
          const idToken = parsedUrl.searchParams.get('idToken') ?? '';
          const refreshToken = parsedUrl.searchParams.get('refreshToken') ?? '';
          if (!uid || !idToken) {
            res.writeHead(400, { 'Content-Type': 'text/html; charset=utf-8' });
            res.end('<h3>Thiếu thông tin xác thực từ Google. Vui lòng thử lại.</h3>');
            server.close();
            reject(new Error('Thiếu thông tin xác thực từ Google.'));
            return;
          }
          res.writeHead(200, { 'Content-Type': 'text/html; charset=utf-8' });
          res.end(
            `<!doctype html><html lang="vi"><body style="font-family:system-ui;display:grid;place-items:center;min-height:100vh;background:#f4f6fa;color:#0f172a"><div style="background:#fff;padding:28px 32px;border-radius:16px;text-align:center;box-shadow:0 8px 24px rgba(0,0,0,.08)"><h2 style="color:#059669;margin-top:0">Đăng nhập WorkHub thành công!</h2><p>Tài khoản: <strong>${email ?? ''}</strong></p><p>Bạn có thể đóng tab này và quay lại ứng dụng WorkHub trên Windows.</p></div></body></html>`
          );
          server.close();
          resolve({
            uid,
            email,
            idToken,
            refreshToken,
            expiryDate: Date.now() + 55 * 60_000,
          });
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

  async saveWorkspaceCloudFirst(
    ws: WorkspaceData
  ): Promise<{ workspace: WorkspaceData; status: DriveSyncStatus }> {
    const stamped: WorkspaceData = {
      ...ws,
      schemaVersion: 1,
      updatedAt: ws.updatedAt || new Date().toISOString(),
    };
    this.storage.writeWorkspace(stamped);
    // Mark pending BEFORE network write so concurrent 15s polling cannot overwrite unsynced edits
    this.storage.setPendingSync(true);
    if (!this.storage.readCloudSession()) {
      return { workspace: stamped, status: this.getStatus() };
    }
    try {
      const session = await this.getValidSession();
      const wsUrl = `${FIRESTORE_BASE}/users/${session.uid}/workspaces/main`;
      await this.writeWorkspaceDoc(wsUrl, session.idToken, session.uid, stamped);
      this.storage.setPendingSync(false);
      this.lastSyncedAt = new Date().toISOString();
      this.lastError = undefined;
    } catch (err) {
      this.storage.setPendingSync(true);
      this.lastError = err instanceof Error ? err.message : String(err);
    }
    return { workspace: stamped, status: this.getStatus() };
  }

  async saveDailyLogCloudFirst(log: DailyLog): Promise<{ log: DailyLog; status: DriveSyncStatus }> {
    const saved = this.storage.writeDailyLog({
      ...log,
      updatedAt: log.updatedAt || new Date().toISOString(),
    });
    this.storage.setPendingSync(true);
    if (!this.storage.readCloudSession()) {
      return { log: saved, status: this.getStatus() };
    }
    try {
      const session = await this.getValidSession();
      await this.writeDailyLogDoc(
        `${FIRESTORE_BASE}/users/${session.uid}/daily_logs/${saved.date}`,
        session.idToken,
        session.uid,
        saved
      );
      this.storage.setPendingSync(false);
      this.lastSyncedAt = new Date().toISOString();
      this.lastError = undefined;
    } catch (err) {
      this.storage.setPendingSync(true);
      this.lastError = err instanceof Error ? err.message : String(err);
    }
    return { log: saved, status: this.getStatus() };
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

      const wsUrl = `${FIRESTORE_BASE}/users/${uid}/workspaces/main`;
      const localWs = this.storage.readWorkspace();
      const remoteWs = await this.fetchWorkspaceDoc(wsUrl, idToken);
      const hasPending = this.storage.hasPendingSync();
      const localNewer =
        remoteWs != null && Date.parse(localWs.updatedAt || '') > Date.parse(remoteWs.updatedAt || '');

      const shouldMergeAndPush = remoteWs == null || hasPending || localNewer;
      const authoritativeWs =
        remoteWs == null
          ? localWs
          : shouldMergeAndPush
          ? mergeWorkspaces(localWs, remoteWs)
          : remoteWs;

      this.storage.writeWorkspace(authoritativeWs);
      if (shouldMergeAndPush) {
        await this.writeWorkspaceDoc(wsUrl, idToken, uid, authoritativeWs);
      }

      const remoteLogs = await this.fetchDailyLogDocs(uid, idToken);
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
        const safeWinner: DailyLog = {
          ...winner,
          updatedAt: winner.updatedAt || new Date().toISOString(),
        };
        this.storage.writeDailyLog(safeWinner);
        if (!remoteLog || safeWinner.updatedAt !== remoteLog.updatedAt) {
          await this.writeDailyLogDoc(
            `${FIRESTORE_BASE}/users/${uid}/daily_logs/${date}`,
            idToken,
            uid,
            safeWinner
          );
        }
      }

      this.storage.setPendingSync(false);
      this.lastSyncedAt = new Date().toISOString();
      return { workspace: authoritativeWs, status: this.getStatus() };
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

  private async fetchDailyLogDocs(uid: string, token: string): Promise<DailyLog[]> {
    const queryUrl = `${FIRESTORE_BASE}/users/${uid}:runQuery`;
    const res = await fetch(queryUrl, {
      method: 'POST',
      headers: {
        Authorization: `Bearer ${token}`,
        'Content-Type': 'application/json',
      },
      body: JSON.stringify({
        structuredQuery: {
          from: [{ collectionId: 'daily_logs' }],
          limit: 200,
        },
      }),
    });
    if (res.status === 404) return [];
    if (!res.ok) {
      throw new Error(`Lỗi đọc nhật ký Firestore (${res.status}): ${await res.text()}`);
    }
    const rows = (await res.json()) as Array<{
      document?: { fields?: Record<string, { stringValue?: string }> };
    }>;
    return (Array.isArray(rows) ? rows : [])
      .map((row) => {
        const f = row.document?.fields;
        if (!f) return null;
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
