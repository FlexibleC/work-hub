import { DailyLog, Project, RescheduleEntry, TaskItem, WorkspaceData } from '../shared/types';

export function todayIsoDate(): string {
  const now = new Date();
  const y = now.getFullYear();
  const m = String(now.getMonth() + 1).padStart(2, '0');
  const d = String(now.getDate()).padStart(2, '0');
  return `${y}-${m}-${d}`;
}

export function createDefaultWorkspace(): WorkspaceData {
  const now = new Date().toISOString();
  const today = todayIsoDate();
  return {
    schemaVersion: 1,
    updatedAt: now,
    projects: [
      {
        id: 'personal',
        name: 'Công việc cá nhân',
        description: 'Các đầu việc cá nhân, tài chính, sức khỏe và gia đình',
        color: '#10B981',
        category: 'personal',
        status: 'active',
        updatedAt: now,
        deleted: false,
      },
      {
        id: 'proj-sample-1',
        name: 'Dự án mẫu #1',
        description: 'Ví dụ một dự án bạn đang tham gia — có thể đổi tên hoặc xóa',
        color: '#3B82F6',
        category: 'project',
        status: 'active',
        updatedAt: now,
        deleted: false,
      },
    ],
    tasks: [
      {
        id: 'task-welcome-1',
        projectId: 'proj-sample-1',
        title: 'Thiết lập kết nối Google Drive để đồng bộ Windows & Android',
        notes: 'Vào mục Cài đặt -> Google Drive để đăng nhập tài khoản Google của bạn.',
        status: 'in_progress',
        priority: 'high',
        progress: 30,
        scheduledDate: today,
        dueDate: today,
        rescheduleHistory: [],
        createdAt: now,
        updatedAt: now,
        deleted: false,
      },
      {
        id: 'task-welcome-2',
        projectId: 'personal',
        title: 'Cập nhật nhật ký cuối ngày & lên lịch cho ngày mai',
        notes: 'Nhấn vào mục Chốt ngày hoặc bấm vào thông báo nhắc cuối ngày.',
        status: 'todo',
        priority: 'medium',
        progress: 0,
        scheduledDate: today,
        dueDate: null,
        rescheduleHistory: [],
        createdAt: now,
        updatedAt: now,
        deleted: false,
      },
    ],
    settings: {
      dailyReviewEnabled: true,
      dailyReviewTime: '17:30',
      autoSyncIntervalMinutes: 5,
      updatedAt: now,
    },
  };
}

function isNewer(a: string, b: string): boolean {
  return Date.parse(a) > Date.parse(b);
}

function mergeRescheduleHistory(a: RescheduleEntry[], b: RescheduleEntry[]): RescheduleEntry[] {
  const map = new Map<string, RescheduleEntry>();
  for (const item of [...a, ...b]) {
    const key = `${item.at}|${item.fromDate ?? ''}|${item.toDate}`;
    if (!map.has(key)) {
      map.set(key, item);
    }
  }
  return Array.from(map.values()).sort((x, y) => Date.parse(x.at) - Date.parse(y.at));
}

export function mergeWorkspaces(local: WorkspaceData, remote: WorkspaceData): WorkspaceData {
  const projectMap = new Map<string, Project>();
  for (const p of local.projects) {
    projectMap.set(p.id, p);
  }
  for (const p of remote.projects) {
    const existing = projectMap.get(p.id);
    if (!existing || isNewer(p.updatedAt, existing.updatedAt)) {
      projectMap.set(p.id, p);
    }
  }

  const taskMap = new Map<string, TaskItem>();
  for (const t of local.tasks) {
    taskMap.set(t.id, t);
  }
  for (const t of remote.tasks) {
    const existing = taskMap.get(t.id);
    if (!existing) {
      taskMap.set(t.id, t);
    } else {
      const winner = isNewer(t.updatedAt, existing.updatedAt) ? t : existing;
      taskMap.set(t.id, {
        ...winner,
        rescheduleHistory: mergeRescheduleHistory(
          existing.rescheduleHistory ?? [],
          t.rescheduleHistory ?? []
        ),
      });
    }
  }

  const settings = isNewer(remote.settings.updatedAt, local.settings.updatedAt)
    ? remote.settings
    : local.settings;

  const updatedAt = isNewer(remote.updatedAt, local.updatedAt) ? remote.updatedAt : local.updatedAt;

  return {
    schemaVersion: 1,
    updatedAt,
    projects: Array.from(projectMap.values()),
    tasks: Array.from(taskMap.values()),
    settings,
  };
}

export function serializeDailyLogMarkdown(log: DailyLog): string {
  const done = log.doneSection.trim() || '- (Chưa ghi chú)';
  const status = log.statusSection.trim() || '- (Không có vướng mắc)';
  const plan = log.planSection.trim() || '- (Chưa lên kế hoạch)';

  return [
    '---',
    `date: ${log.date}`,
    `updatedAt: ${log.updatedAt}`,
    `device: ${log.device || 'windows-desktop'}`,
    '---',
    '',
    `# Nhật ký công việc - ${log.date}`,
    '',
    '## Nội dung đã thực hiện',
    done,
    '',
    '## Thực trạng & Vướng mắc',
    status,
    '',
    '## Kế hoạch & Lịch ngày mai',
    plan,
    '',
  ].join('\n');
}

export function parseDailyLogMarkdown(dateFallback: string, markdown: string): DailyLog {
  let date = dateFallback;
  let updatedAt = new Date(0).toISOString();
  let device = 'unknown';
  let body = markdown;

  const fmMatch = markdown.match(/^---\r?\n([\s\S]*?)\r?\n---\r?\n?([\s\S]*)$/);
  if (fmMatch) {
    const fmLines = fmMatch[1].split(/\r?\n/);
    for (const line of fmLines) {
      const idx = line.indexOf(':');
      if (idx === -1) continue;
      const key = line.slice(0, idx).trim();
      const val = line.slice(idx + 1).trim();
      if (key === 'date' && val) date = val;
      if (key === 'updatedAt' && val) updatedAt = val;
      if (key === 'device' && val) device = val;
    }
    body = fmMatch[2];
  }

  const extractSection = (heading: string): string => {
    const escaped = heading.replace(/[.*+?^${}()|[\]\\]/g, '\\$&');
    const regex = new RegExp(`##\\s+${escaped}\\r?\\n([\\s\\S]*?)(?=\\r?\\n##\\s+|$)`);
    const match = body.match(regex);
    return match ? match[1].trim() : '';
  };

  return {
    date,
    updatedAt,
    device,
    doneSection: extractSection('Nội dung đã thực hiện'),
    statusSection: extractSection('Thực trạng & Vướng mắc'),
    planSection: extractSection('Kế hoạch & Lịch ngày mai'),
    rawMarkdown: markdown,
  };
}

export function mergeDailyLogs(local: DailyLog | null, remote: DailyLog | null): DailyLog | null {
  if (!local) return remote;
  if (!remote) return local;
  return isNewer(remote.updatedAt, local.updatedAt) ? remote : local;
}
