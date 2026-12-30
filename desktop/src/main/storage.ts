import fs from 'fs';
import path from 'path';
import { DailyLog, OAuthConfig, WorkspaceData } from '../shared/types';
import {
  createDefaultWorkspace,
  parseDailyLogMarkdown,
  serializeDailyLogMarkdown,
} from './syncEngine';

export interface StoredTokens {
  accessToken: string;
  refreshToken?: string;
  expiryDate: number;
  email?: string;
}

export interface CloudAuthSession {
  uid: string;
  email?: string;
  idToken: string;
  refreshToken: string;
  expiryDate: number;
}

export class LocalStorage {
  private readonly rootDir: string;
  private readonly logsDir: string;
  private readonly workspacePath: string;
  private readonly oauthConfigPath: string;
  private readonly tokenPath: string;
  private readonly cloudSessionPath: string;
  private readonly pendingSyncPath: string;

  constructor(baseDir: string) {
    this.rootDir = path.join(baseDir, 'workhub-data');
    this.logsDir = path.join(this.rootDir, 'daily-logs');
    this.workspacePath = path.join(this.rootDir, 'workspace.json');
    this.oauthConfigPath = path.join(this.rootDir, 'oauth-config.json');
    this.tokenPath = path.join(this.rootDir, 'oauth-tokens.json');
    this.cloudSessionPath = path.join(this.rootDir, 'cloud-session.json');
    this.pendingSyncPath = path.join(this.rootDir, 'pending-sync.flag');
    fs.mkdirSync(this.logsDir, { recursive: true });
  }

  readWorkspace(): WorkspaceData {
    if (!fs.existsSync(this.workspacePath)) {
      const initial = createDefaultWorkspace();
      this.writeWorkspace(initial);
      return initial;
    }
    const raw = fs.readFileSync(this.workspacePath, 'utf-8');
    return JSON.parse(raw) as WorkspaceData;
  }

  writeWorkspace(data: WorkspaceData): void {
    fs.writeFileSync(this.workspacePath, JSON.stringify(data, null, 2), 'utf-8');
  }

  listDailyLogDates(): string[] {
    if (!fs.existsSync(this.logsDir)) return [];
    return fs
      .readdirSync(this.logsDir)
      .filter((f) => /^\d{4}-\d{2}-\d{2}\.md$/.test(f))
      .map((f) => f.replace(/\.md$/, ''))
      .sort()
      .reverse();
  }

  readDailyLog(date: string): DailyLog | null {
    const filePath = path.join(this.logsDir, `${date}.md`);
    if (!fs.existsSync(filePath)) return null;
    const raw = fs.readFileSync(filePath, 'utf-8');
    return parseDailyLogMarkdown(date, raw);
  }

  writeDailyLog(log: DailyLog): DailyLog {
    const normalized: DailyLog = {
      ...log,
      updatedAt: log.updatedAt || new Date().toISOString(),
      device: log.device || 'windows-desktop',
    };
    const markdown = serializeDailyLogMarkdown(normalized);
    const filePath = path.join(this.logsDir, `${normalized.date}.md`);
    fs.writeFileSync(filePath, markdown, 'utf-8');
    return { ...normalized, rawMarkdown: markdown };
  }

  readOAuthConfig(): OAuthConfig | null {
    if (!fs.existsSync(this.oauthConfigPath)) return null;
    return JSON.parse(fs.readFileSync(this.oauthConfigPath, 'utf-8')) as OAuthConfig;
  }

  writeOAuthConfig(config: OAuthConfig): void {
    fs.writeFileSync(this.oauthConfigPath, JSON.stringify(config, null, 2), 'utf-8');
  }

  readTokens(): StoredTokens | null {
    if (!fs.existsSync(this.tokenPath)) return null;
    return JSON.parse(fs.readFileSync(this.tokenPath, 'utf-8')) as StoredTokens;
  }

  writeTokens(tokens: StoredTokens): void {
    fs.writeFileSync(this.tokenPath, JSON.stringify(tokens, null, 2), 'utf-8');
  }

  clearTokens(): void {
    if (fs.existsSync(this.tokenPath)) {
      fs.unlinkSync(this.tokenPath);
    }
  }

  readCloudSession(): CloudAuthSession | null {
    if (!fs.existsSync(this.cloudSessionPath)) return null;
    return JSON.parse(fs.readFileSync(this.cloudSessionPath, 'utf-8')) as CloudAuthSession;
  }

  writeCloudSession(session: CloudAuthSession): void {
    fs.writeFileSync(this.cloudSessionPath, JSON.stringify(session, null, 2), 'utf-8');
  }

  clearCloudSession(): void {
    if (fs.existsSync(this.cloudSessionPath)) {
      fs.unlinkSync(this.cloudSessionPath);
    }
  }

  hasPendingSync(): boolean {
    return fs.existsSync(this.pendingSyncPath);
  }

  setPendingSync(pending: boolean): void {
    if (pending) {
      fs.writeFileSync(this.pendingSyncPath, new Date().toISOString(), 'utf-8');
    } else if (fs.existsSync(this.pendingSyncPath)) {
      fs.unlinkSync(this.pendingSyncPath);
    }
  }
}
