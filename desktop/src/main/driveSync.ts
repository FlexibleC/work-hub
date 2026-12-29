import http from 'http';
import crypto from 'crypto';
import { shell } from 'electron';
import { DriveSyncStatus, OAuthConfig, WorkspaceData } from '../shared/types';
import { LocalStorage, StoredTokens } from './storage';
import {
  mergeDailyLogs,
  mergeWorkspaces,
  parseDailyLogMarkdown,
  serializeDailyLogMarkdown,
} from './syncEngine';

const DRIVE_FOLDER_NAME = 'WorkHub';
const DAILY_LOGS_FOLDER_NAME = 'daily-logs';
const WORKSPACE_FILE_NAME = 'workspace.json';
const DRIVE_SCOPE =
  'https://www.googleapis.com/auth/drive.file https://www.googleapis.com/auth/userinfo.email';

interface DriveFileMeta {
  id: string;
  name: string;
  modifiedTime?: string;
}

export class GoogleDriveSync {
  private readonly storage: LocalStorage;
  private syncing = false;
  private lastSyncedAt?: string;
  private lastError?: string;

  constructor(storage: LocalStorage) {
    this.storage = storage;
  }

  getStatus(): DriveSyncStatus {
    const tokens = this.storage.readTokens();
    return {
      connected: Boolean(tokens?.accessToken),
      accountEmail: tokens?.email,
      lastSyncedAt: this.lastSyncedAt,
      syncing: this.syncing,
      error: this.lastError,
      folderName: DRIVE_FOLDER_NAME,
    };
  }

  async signIn(config: OAuthConfig): Promise<DriveSyncStatus> {
    this.storage.writeOAuthConfig(config);
    const codeVerifier = crypto.randomBytes(32).toString('base64url');
    const codeChallenge = crypto
      .createHash('sha256')
      .update(codeVerifier)
      .digest('base64url');
    const state = crypto.randomBytes(16).toString('hex');

    const { code, redirectUri } = await this.waitForOAuthCode(
      config.clientId,
      codeChallenge,
      state
    );

    const tokenRes = await fetch('https://oauth2.googleapis.com/token', {
      method: 'POST',
      headers: { 'Content-Type': 'application/x-www-form-urlencoded' },
      body: new URLSearchParams({
        code,
        client_id: config.clientId,
        client_secret: config.clientSecret,
        redirect_uri: redirectUri,
        grant_type: 'authorization_code',
        code_verifier: codeVerifier,
      }),
    });

    if (!tokenRes.ok) {
      const errText = await tokenRes.text();
      throw new Error(`Không thể lấy token từ Google OAuth: ${errText}`);
    }

    const tokenJson = (await tokenRes.json()) as {
      access_token: string;
      refresh_token?: string;
      expires_in: number;
    };

    const email = await this.fetchUserEmail(tokenJson.access_token);
    const stored: StoredTokens = {
      accessToken: tokenJson.access_token,
      refreshToken: tokenJson.refresh_token,
      expiryDate: Date.now() + (tokenJson.expires_in - 60) * 1000,
      email,
    };
    this.storage.writeTokens(stored);
    this.lastError = undefined;
    return this.getStatus();
  }

  signOut(): DriveSyncStatus {
    this.storage.clearTokens();
    this.lastError = undefined;
    return this.getStatus();
  }

  private waitForOAuthCode(
    clientId: string,
    codeChallenge: string,
    expectedState: string
  ): Promise<{ code: string; redirectUri: string }> {
    return new Promise((resolve, reject) => {
      const server = http.createServer((req, res) => {
        if (!req.url?.startsWith('/oauth2callback')) {
          res.writeHead(404);
          res.end('Not found');
          return;
        }
        const address = server.address();
        const port = typeof address === 'object' && address ? address.port : 0;
        const redirectUri = `http://127.0.0.1:${port}/oauth2callback`;
        const url = new URL(req.url, `http://127.0.0.1:${port}`);
        const code = url.searchParams.get('code');
        const state = url.searchParams.get('state');
        const error = url.searchParams.get('error');

        res.writeHead(200, { 'Content-Type': 'text/html; charset=utf-8' });
        if (error || !code || state !== expectedState) {
          res.end(
            '<h2>Đăng nhập không thành công</h2><p>Bạn có thể đóng tab này và thử lại trong WorkHub.</p>'
          );
          server.close();
          reject(new Error(error ?? 'OAuth state không khớp hoặc thiếu mã xác thực.'));
          return;
        }

        res.end(
          '<h2>Đã kết nối Google Drive thành công!</h2><p>Bạn có thể đóng cửa sổ trình duyệt này và quay lại ứng dụng WorkHub.</p>'
        );
        server.close();
        resolve({ code, redirectUri });
      });

      server.listen(0, '127.0.0.1', () => {
        const address = server.address();
        const port = typeof address === 'object' && address ? address.port : 0;
        const redirectUri = `http://127.0.0.1:${port}/oauth2callback`;
        const authUrl = new URL('https://accounts.google.com/o/oauth2/v2/auth');
        authUrl.searchParams.set('client_id', clientId);
        authUrl.searchParams.set('redirect_uri', redirectUri);
        authUrl.searchParams.set('response_type', 'code');
        authUrl.searchParams.set('scope', DRIVE_SCOPE);
        authUrl.searchParams.set('access_type', 'offline');
        authUrl.searchParams.set('prompt', 'consent');
        authUrl.searchParams.set('state', expectedState);
        authUrl.searchParams.set('code_challenge', codeChallenge);
        authUrl.searchParams.set('code_challenge_method', 'S256');
        shell.openExternal(authUrl.toString());
      });

      setTimeout(() => {
        server.close();
        reject(new Error('Hết thời gian chờ đăng nhập Google (3 phút).'));
      }, 180_000);
    });
  }

  private async fetchUserEmail(accessToken: string): Promise<string | undefined> {
    const res = await fetch('https://www.googleapis.com/oauth2/v2/userinfo', {
      headers: { Authorization: `Bearer ${accessToken}` },
    });
    if (!res.ok) return undefined;
    const json = (await res.json()) as { email?: string };
    return json.email;
  }

  private async getValidAccessToken(): Promise<string> {
    const tokens = this.storage.readTokens();
    if (!tokens) throw new Error('Chưa kết nối tài khoản Google Drive.');
    if (Date.now() < tokens.expiryDate) {
      return tokens.accessToken;
    }

    const config = this.storage.readOAuthConfig();
    if (!tokens.refreshToken || !config) {
      throw new Error('Phiên đăng nhập Google đã hết hạn, vui lòng đăng nhập lại.');
    }

    const res = await fetch('https://oauth2.googleapis.com/token', {
      method: 'POST',
      headers: { 'Content-Type': 'application/x-www-form-urlencoded' },
      body: new URLSearchParams({
        client_id: config.clientId,
        client_secret: config.clientSecret,
        refresh_token: tokens.refreshToken,
        grant_type: 'refresh_token',
      }),
    });

    if (!res.ok) {
      throw new Error('Không thể làm mới token Google Drive. Vui lòng đăng nhập lại.');
    }

    const json = (await res.json()) as { access_token: string; expires_in: number };
    const updated: StoredTokens = {
      ...tokens,
      accessToken: json.access_token,
      expiryDate: Date.now() + (json.expires_in - 60) * 1000,
    };
    this.storage.writeTokens(updated);
    return updated.accessToken;
  }

  async syncNow(): Promise<{ workspace: WorkspaceData; status: DriveSyncStatus }> {
    if (this.syncing) {
      return { workspace: this.storage.readWorkspace(), status: this.getStatus() };
    }
    this.syncing = true;
    this.lastError = undefined;

    try {
      const token = await this.getValidAccessToken();
      const rootFolderId = await this.ensureFolder(token, DRIVE_FOLDER_NAME, null);
      const logsFolderId = await this.ensureFolder(token, DAILY_LOGS_FOLDER_NAME, rootFolderId);

      // 1. Sync workspace.json
      const localWorkspace = this.storage.readWorkspace();
      const remoteWsFile = await this.findFile(token, WORKSPACE_FILE_NAME, rootFolderId);
      let mergedWorkspace = localWorkspace;

      if (remoteWsFile) {
        const remoteText = await this.downloadFile(token, remoteWsFile.id);
        const remoteWorkspace = JSON.parse(remoteText) as WorkspaceData;
        mergedWorkspace = mergeWorkspaces(localWorkspace, remoteWorkspace);
      }

      this.storage.writeWorkspace(mergedWorkspace);
      await this.uploadTextFile(
        token,
        WORKSPACE_FILE_NAME,
        'application/json',
        JSON.stringify(mergedWorkspace, null, 2),
        rootFolderId,
        remoteWsFile?.id
      );

      // 2. Sync daily-logs/*.md
      const remoteLogs = await this.listFilesInFolder(token, logsFolderId);
      const remoteLogByDate = new Map<string, DriveFileMeta>();
      for (const f of remoteLogs) {
        if (/^\d{4}-\d{2}-\d{2}\.md$/.test(f.name)) {
          remoteLogByDate.set(f.name.replace(/\.md$/, ''), f);
        }
      }

      const allDates = new Set<string>([
        ...this.storage.listDailyLogDates(),
        ...remoteLogByDate.keys(),
      ]);

      for (const date of allDates) {
        const localLog = this.storage.readDailyLog(date);
        const remoteMeta = remoteLogByDate.get(date);
        const remoteLog = remoteMeta
          ? parseDailyLogMarkdown(date, await this.downloadFile(token, remoteMeta.id))
          : null;

        const winner = mergeDailyLogs(localLog, remoteLog);
        if (!winner) continue;

        this.storage.writeDailyLog(winner);
        if (!remoteLog || winner.updatedAt !== remoteLog.updatedAt) {
          await this.uploadTextFile(
            token,
            `${date}.md`,
            'text/markdown',
            serializeDailyLogMarkdown(winner),
            logsFolderId,
            remoteMeta?.id
          );
        }
      }

      this.lastSyncedAt = new Date().toISOString();
      return { workspace: mergedWorkspace, status: this.getStatus() };
    } catch (err) {
      this.lastError = err instanceof Error ? err.message : String(err);
      return { workspace: this.storage.readWorkspace(), status: this.getStatus() };
    } finally {
      this.syncing = false;
    }
  }

  private async ensureFolder(
    token: string,
    name: string,
    parentId: string | null
  ): Promise<string> {
    const existing = await this.findFile(
      token,
      name,
      parentId,
      'application/vnd.google-apps.folder'
    );
    if (existing) return existing.id;

    const body: Record<string, unknown> = {
      name,
      mimeType: 'application/vnd.google-apps.folder',
    };
    if (parentId) body.parents = [parentId];

    const res = await fetch('https://www.googleapis.com/drive/v3/files?fields=id', {
      method: 'POST',
      headers: {
        Authorization: `Bearer ${token}`,
        'Content-Type': 'application/json',
      },
      body: JSON.stringify(body),
    });
    if (!res.ok) throw new Error(`Không thể tạo thư mục ${name} trên Drive.`);
    const json = (await res.json()) as { id: string };
    return json.id;
  }

  private async findFile(
    token: string,
    name: string,
    parentId: string | null,
    mimeType?: string
  ): Promise<DriveFileMeta | null> {
    const clauses = [`name = '${name.replace(/'/g, "\\'")}'`, 'trashed = false'];
    if (parentId) clauses.push(`'${parentId}' in parents`);
    if (mimeType) clauses.push(`mimeType = '${mimeType}'`);

    const url = new URL('https://www.googleapis.com/drive/v3/files');
    url.searchParams.set('q', clauses.join(' and '));
    url.searchParams.set('fields', 'files(id,name,modifiedTime)');
    url.searchParams.set('pageSize', '1');

    const res = await fetch(url, { headers: { Authorization: `Bearer ${token}` } });
    if (!res.ok) throw new Error(`Lỗi tìm kiếm file ${name} trên Google Drive.`);
    const json = (await res.json()) as { files: DriveFileMeta[] };
    return json.files[0] ?? null;
  }

  private async listFilesInFolder(token: string, folderId: string): Promise<DriveFileMeta[]> {
    const url = new URL('https://www.googleapis.com/drive/v3/files');
    url.searchParams.set('q', `'${folderId}' in parents and trashed = false`);
    url.searchParams.set('fields', 'files(id,name,modifiedTime)');
    url.searchParams.set('pageSize', '200');

    const res = await fetch(url, { headers: { Authorization: `Bearer ${token}` } });
    if (!res.ok) throw new Error('Lỗi liệt kê file nhật ký trên Google Drive.');
    const json = (await res.json()) as { files: DriveFileMeta[] };
    return json.files ?? [];
  }

  private async downloadFile(token: string, fileId: string): Promise<string> {
    const res = await fetch(
      `https://www.googleapis.com/drive/v3/files/${fileId}?alt=media`,
      { headers: { Authorization: `Bearer ${token}` } }
    );
    if (!res.ok) throw new Error(`Không thể tải file ${fileId} từ Google Drive.`);
    return res.text();
  }

  private async uploadTextFile(
    token: string,
    name: string,
    mimeType: string,
    content: string,
    parentId: string,
    existingFileId?: string
  ): Promise<void> {
    if (existingFileId) {
      const res = await fetch(
        `https://www.googleapis.com/upload/drive/v3/files/${existingFileId}?uploadType=media`,
        {
          method: 'PATCH',
          headers: {
            Authorization: `Bearer ${token}`,
            'Content-Type': `${mimeType}; charset=utf-8`,
          },
          body: content,
        }
      );
      if (!res.ok) throw new Error(`Không thể cập nhật ${name} lên Google Drive.`);
      return;
    }

    const boundary = `workhub_${crypto.randomBytes(8).toString('hex')}`;
    const metadata = JSON.stringify({ name, parents: [parentId] });
    const multipartBody = [
      `--${boundary}`,
      'Content-Type: application/json; charset=UTF-8',
      '',
      metadata,
      `--${boundary}`,
      `Content-Type: ${mimeType}; charset=UTF-8`,
      '',
      content,
      `--${boundary}--`,
    ].join('\r\n');

    const res = await fetch(
      'https://www.googleapis.com/upload/drive/v3/files?uploadType=multipart',
      {
        method: 'POST',
        headers: {
          Authorization: `Bearer ${token}`,
          'Content-Type': `multipart/related; boundary=${boundary}`,
        },
        body: multipartBody,
      }
    );
    if (!res.ok) throw new Error(`Không thể tạo file ${name} trên Google Drive.`);
  }
}
