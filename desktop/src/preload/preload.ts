import { contextBridge, ipcRenderer } from 'electron';
import { DailyLog, DriveSyncStatus, OAuthConfig, WorkspaceData } from '../shared/types';

export interface WorkHubApi {
  getWorkspace: () => Promise<WorkspaceData>;
  saveWorkspace: (data: WorkspaceData) => Promise<WorkspaceData>;
  listDailyLogDates: () => Promise<string[]>;
  getDailyLog: (date: string) => Promise<DailyLog | null>;
  saveDailyLog: (log: DailyLog) => Promise<DailyLog>;
  getDriveStatus: () => Promise<DriveSyncStatus>;
  getOAuthConfig: () => Promise<OAuthConfig | null>;
  signInDrive: (config?: OAuthConfig) => Promise<{ workspace: WorkspaceData; status: DriveSyncStatus }>;
  signOutDrive: () => Promise<DriveSyncStatus>;
  syncNow: () => Promise<{ workspace: WorkspaceData; status: DriveSyncStatus }>;
  testNotification: () => Promise<boolean>;
  getAutoStart: () => Promise<boolean>;
  setAutoStart: (enabled: boolean) => Promise<boolean>;
  onNavigate: (cb: (tab: string) => void) => () => void;
  onSynced: (cb: (payload: { workspace: WorkspaceData; status: DriveSyncStatus }) => void) => () => void;
}

const api: WorkHubApi = {
  getWorkspace: () => ipcRenderer.invoke('workspace:get'),
  saveWorkspace: (data) => ipcRenderer.invoke('workspace:save', data),
  listDailyLogDates: () => ipcRenderer.invoke('logs:listDates'),
  getDailyLog: (date) => ipcRenderer.invoke('logs:get', date),
  saveDailyLog: (log) => ipcRenderer.invoke('logs:save', log),
  getDriveStatus: () => ipcRenderer.invoke('drive:status'),
  getOAuthConfig: () => ipcRenderer.invoke('drive:getOAuthConfig'),
  signInDrive: (config) => ipcRenderer.invoke('drive:signIn', config),
  signOutDrive: () => ipcRenderer.invoke('drive:signOut'),
  syncNow: () => ipcRenderer.invoke('drive:syncNow'),
  testNotification: () => ipcRenderer.invoke('notifications:test'),
  getAutoStart: () => ipcRenderer.invoke('app:getAutoStart'),
  setAutoStart: (enabled) => ipcRenderer.invoke('app:setAutoStart', enabled),
  onNavigate: (cb) => {
    const listener = (_event: Electron.IpcRendererEvent, tab: string) => cb(tab);
    ipcRenderer.on('workhub:navigate', listener);
    return () => ipcRenderer.removeListener('workhub:navigate', listener);
  },
  onSynced: (cb) => {
    const listener = (
      _event: Electron.IpcRendererEvent,
      payload: { workspace: WorkspaceData; status: DriveSyncStatus }
    ) => cb(payload);
    ipcRenderer.on('workhub:synced', listener);
    return () => ipcRenderer.removeListener('workhub:synced', listener);
  },
};

contextBridge.exposeInMainWorld('workhub', api);
