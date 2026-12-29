export type ProjectCategory = 'project' | 'personal';
export type ProjectStatus = 'active' | 'on_hold' | 'completed' | 'archived';
export type TaskStatus = 'todo' | 'in_progress' | 'blocked' | 'done';
export type TaskPriority = 'low' | 'medium' | 'high' | 'urgent';

export interface SubtaskItem {
  id: string;
  title: string;
  done: boolean;
}

export interface Project {
  id: string;
  name: string;
  description: string;
  color: string;
  category: ProjectCategory;
  status: ProjectStatus;
  updatedAt: string;
  deleted: boolean;
}

export interface RescheduleEntry {
  fromDate: string | null;
  toDate: string;
  reason: string;
  at: string;
}

export interface TaskItem {
  id: string;
  projectId: string | null;
  title: string;
  notes: string;
  status: TaskStatus;
  priority: TaskPriority;
  progress: number;
  scheduledDate: string | null;
  dueDate: string | null;
  subtasks?: SubtaskItem[];
  rescheduleHistory: RescheduleEntry[];
  createdAt: string;
  updatedAt: string;
  deleted: boolean;
}

export interface WorkspaceSettings {
  dailyReviewEnabled: boolean;
  dailyReviewTime: string; // HH:mm (24h)
  autoSyncIntervalMinutes: number;
  theme?: 'light' | 'dark';
  updatedAt: string;
}

export interface WorkspaceData {
  schemaVersion: 1;
  updatedAt: string;
  projects: Project[];
  tasks: TaskItem[];
  settings: WorkspaceSettings;
}

export interface DailyLog {
  date: string; // YYYY-MM-DD
  updatedAt: string;
  device: string;
  doneSection: string;
  statusSection: string;
  planSection: string;
  rawMarkdown?: string;
}

export interface OAuthConfig {
  clientId: string;
  clientSecret: string;
}

export interface DriveSyncStatus {
  connected: boolean;
  accountEmail?: string;
  lastSyncedAt?: string;
  syncing: boolean;
  error?: string;
  folderName: string;
}
