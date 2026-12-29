import path from 'path';
import { app, BrowserWindow, ipcMain, Menu, nativeImage, Tray } from 'electron';
import { DailyLog, OAuthConfig, WorkspaceData } from '../shared/types';
import { LocalStorage } from './storage';
import { GoogleDriveSync } from './driveSync';
import { DailyReminderScheduler } from './scheduler';

let mainWindow: BrowserWindow | null = null;
let tray: Tray | null = null;
let isQuitting = false;
let syncTimer: NodeJS.Timeout | null = null;

let storage: LocalStorage;
let driveSync: GoogleDriveSync;
let scheduler: DailyReminderScheduler;

// Necessary on Windows 10/11 so native Toast notifications display "WorkHub"
if (process.platform === 'win32') {
  app.setAppUserModelId('com.workhub.desktop');
}

function showWindowAndNavigate(tab?: string): void {
  if (!mainWindow) {
    createWindow();
  }
  if (!mainWindow) return;
  if (mainWindow.isMinimized()) mainWindow.restore();
  mainWindow.show();
  mainWindow.focus();
  if (tab) {
    mainWindow.webContents.send('workhub:navigate', tab);
  }
}

function createTray(): void {
  // Simple 16x16 blue square PNG icon embedded as data URL so tray always works without external asset issues
  const iconDataUrl =
    'data:image/png;base64,iVBORw0KGgoAAAANSUhEUgAAABAAAAAQCAIAAACQkWg2AAAAKklEQVR4nGP8//8/AyWYgWQNDGNgYGBgYGLi//+fAQ0MjYHR5hO0bGgAAH5iBgM8P8oPAAAAAElFTkSuQmCC';
  const icon = nativeImage.createFromDataURL(iconDataUrl);
  tray = new Tray(icon);
  tray.setToolTip('WorkHub — Quản lý công việc & Nhật ký');

  const menu = Menu.buildFromTemplate([
    { label: 'Mở WorkHub', click: () => showWindowAndNavigate() },
    { label: 'Chốt ngày & Ghi nhật ký', click: () => showWindowAndNavigate('review') },
    {
      label: 'Đồng bộ Google Drive ngay',
      click: async () => {
        const res = await driveSync.syncNow();
        mainWindow?.webContents.send('workhub:synced', res);
      },
    },
    { type: 'separator' },
    {
      label: 'Thoát hoàn toàn',
      click: () => {
        isQuitting = true;
        app.quit();
      },
    },
  ]);

  tray.setContextMenu(menu);
  tray.on('double-click', () => showWindowAndNavigate());
}

function createWindow(): void {
  mainWindow = new BrowserWindow({
    width: 1220,
    height: 800,
    minWidth: 960,
    minHeight: 640,
    title: 'WorkHub — Quản lý công việc & Nhật ký hàng ngày',
    webPreferences: {
      preload: path.join(__dirname, '../preload/preload.js'),
      contextIsolation: true,
      nodeIntegration: false,
    },
  });

  if (process.env.VITE_DEV_SERVER_URL) {
    mainWindow.loadURL(process.env.VITE_DEV_SERVER_URL);
  } else {
    mainWindow.loadFile(path.join(__dirname, '../renderer/index.html'));
  }

  // Minimize to Windows System Tray on close so daily notifications keep running
  mainWindow.on('close', (event) => {
    if (!isQuitting) {
      event.preventDefault();
      mainWindow?.hide();
    }
  });
}

function setupAutoSync(): void {
  if (syncTimer) clearInterval(syncTimer);
  const ws = storage.readWorkspace();
  const minutes = Math.max(1, ws.settings.autoSyncIntervalMinutes || 5);
  syncTimer = setInterval(async () => {
    if (!driveSync.getStatus().connected) return;
    const res = await driveSync.syncNow();
    mainWindow?.webContents.send('workhub:synced', res);
  }, minutes * 60_000);
}

function registerIpc(): void {
  ipcMain.handle('workspace:get', () => storage.readWorkspace());

  ipcMain.handle('workspace:save', (_e, data: WorkspaceData) => {
    const updated: WorkspaceData = {
      ...data,
      schemaVersion: 1,
      updatedAt: new Date().toISOString(),
    };
    storage.writeWorkspace(updated);
    setupAutoSync();
    return updated;
  });

  ipcMain.handle('logs:listDates', () => storage.listDailyLogDates());

  ipcMain.handle('logs:get', (_e, date: string) => storage.readDailyLog(date));

  ipcMain.handle('logs:save', (_e, log: DailyLog) => {
    return storage.writeDailyLog({
      ...log,
      updatedAt: new Date().toISOString(),
      device: 'windows-desktop',
    });
  });

  ipcMain.handle('drive:status', () => driveSync.getStatus());

  ipcMain.handle('drive:getOAuthConfig', () => storage.readOAuthConfig());

  ipcMain.handle('drive:signIn', async (_e, config: OAuthConfig) => {
    const status = await driveSync.signIn(config);
    const synced = await driveSync.syncNow();
    return { ...synced, status: synced.status.connected ? synced.status : status };
  });

  ipcMain.handle('drive:signOut', () => driveSync.signOut());

  ipcMain.handle('drive:syncNow', async () => driveSync.syncNow());

  ipcMain.handle('notifications:test', () => {
    scheduler.sendDailyReviewNotification();
    return true;
  });

  ipcMain.handle('app:getAutoStart', () => {
    return app.getLoginItemSettings().openAtLogin;
  });

  ipcMain.handle('app:setAutoStart', (_e, enabled: boolean) => {
    app.setLoginItemSettings({ openAtLogin: enabled });
    return app.getLoginItemSettings().openAtLogin;
  });
}

app.whenReady().then(() => {
  storage = new LocalStorage(app.getPath('userData'));
  driveSync = new GoogleDriveSync(storage);
  scheduler = new DailyReminderScheduler(storage, () => showWindowAndNavigate('review'));

  registerIpc();
  createWindow();
  createTray();
  scheduler.start();
  setupAutoSync();

  app.on('activate', () => showWindowAndNavigate());
});

app.on('before-quit', () => {
  isQuitting = true;
  scheduler?.stop();
  if (syncTimer) clearInterval(syncTimer);
});
