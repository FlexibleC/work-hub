import path from 'path';
import { app, BrowserWindow, ipcMain, Menu, nativeImage, Tray } from 'electron';
import { DailyLog, WorkspaceData } from '../shared/types';
import { LocalStorage } from './storage';
import { FirebaseCloudSync } from './cloudSync';
import { DailyReminderScheduler } from './scheduler';

let mainWindow: BrowserWindow | null = null;
let tray: Tray | null = null;
let isQuitting = false;
let syncTimer: NodeJS.Timeout | null = null;

let storage: LocalStorage;
let cloudSync: FirebaseCloudSync;
let scheduler: DailyReminderScheduler;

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
  const iconDataUrl =
    'data:image/png;base64,iVBORw0KGgoAAAANSUhEUgAAABAAAAAQCAIAAACQkWg2AAAAKklEQVR4nGP8//8/AyWYgWQNDGNgYGBgYGLi//+fAQ0MjYHR5hO0bGgAAH5iBgM8P8oPAAAAAElFTkSuQmCC';
  const icon = nativeImage.createFromDataURL(iconDataUrl);
  tray = new Tray(icon);
  tray.setToolTip('WorkHub — Quản lý công việc & Nhật ký');

  const menu = Menu.buildFromTemplate([
    { label: 'Mở WorkHub', click: () => showWindowAndNavigate() },
    { label: 'Chốt ngày & Ghi nhật ký', click: () => showWindowAndNavigate('review') },
    {
      label: 'Đồng bộ Google Cloud ngay',
      click: async () => {
        const res = await cloudSync.syncNow();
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

  mainWindow.on('focus', () => {
    triggerBackgroundSync();
  });

  mainWindow.on('close', (event) => {
    if (!isQuitting) {
      event.preventDefault();
      mainWindow?.hide();
    }
  });
}

function setupAutoSync(): void {
  if (syncTimer) clearInterval(syncTimer);
  // Cloud-First real-time polling every 15 seconds while connected
  syncTimer = setInterval(async () => {
    if (!cloudSync.getStatus().connected) return;
    const res = await cloudSync.syncNow();
    mainWindow?.webContents.send('workhub:synced', res);
  }, 15_000);
}

function triggerBackgroundSync(): void {
  if (!cloudSync.getStatus().connected) return;
  cloudSync.syncNow().then((res) => {
    mainWindow?.webContents.send('workhub:synced', res);
  });
}

function registerIpc(): void {
  ipcMain.handle('workspace:get', async () => {
    if (cloudSync.getStatus().connected) {
      const res = await cloudSync.syncNow();
      mainWindow?.webContents.send('workhub:synced', res);
      return res.workspace;
    }
    return storage.readWorkspace();
  });

  ipcMain.handle('workspace:save', async (_e, data: WorkspaceData) => {
    const updated: WorkspaceData = {
      ...data,
      schemaVersion: 1,
      updatedAt: new Date().toISOString(),
    };
    const res = await cloudSync.saveWorkspaceCloudFirst(updated);
    mainWindow?.webContents.send('workhub:synced', res);
    return res.workspace;
  });

  ipcMain.handle('logs:listDates', () => storage.listDailyLogDates());

  ipcMain.handle('logs:get', (_e, date: string) => storage.readDailyLog(date));

  ipcMain.handle('logs:save', async (_e, log: DailyLog) => {
    const res = await cloudSync.saveDailyLogCloudFirst({
      ...log,
      updatedAt: new Date().toISOString(),
      device: 'windows-desktop',
    });
    mainWindow?.webContents.send('workhub:synced', {
      workspace: storage.readWorkspace(),
      status: res.status,
    });
    return res.log;
  });

  ipcMain.handle('drive:status', () => cloudSync.getStatus());

  ipcMain.handle('drive:getOAuthConfig', () => null);

  ipcMain.handle('drive:signIn', async () => {
    const status = await cloudSync.signInWithGoogle();
    const synced = await cloudSync.syncNow();
    return { ...synced, status: synced.status.connected ? synced.status : status };
  });

  ipcMain.handle('drive:signOut', () => cloudSync.signOut());

  ipcMain.handle('drive:syncNow', async () => cloudSync.syncNow());

  ipcMain.handle('notifications:test', () => {
    scheduler.sendDailyReviewNotification();
    return true;
  });

  ipcMain.handle('app:getAutoStart', () => app.getLoginItemSettings().openAtLogin);

  ipcMain.handle('app:setAutoStart', (_e, enabled: boolean) => {
    app.setLoginItemSettings({ openAtLogin: enabled });
    return app.getLoginItemSettings().openAtLogin;
  });
}

app.whenReady().then(() => {
  storage = new LocalStorage(app.getPath('userData'));
  cloudSync = new FirebaseCloudSync(storage);
  scheduler = new DailyReminderScheduler(storage, (tab) => showWindowAndNavigate(tab));

  registerIpc();
  createWindow();
  createTray();
  scheduler.start();
  setupAutoSync();
  triggerBackgroundSync();

  app.on('activate', () => showWindowAndNavigate());
});

app.on('before-quit', () => {
  isQuitting = true;
  scheduler?.stop();
  if (syncTimer) clearInterval(syncTimer);
});
