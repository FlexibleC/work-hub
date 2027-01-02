import {
  AutomationRule,
  CalendarEventItem,
  CustomFieldDef,
  DailyLog,
  DocPage,
  Goal,
  Project,
  RescheduleEntry,
  Space,
  Sprint,
  TaskComment,
  TaskItem,
  TaskTemplate,
  TeamMember,
  TimeEntry,
  WhiteboardNode,
  WorkspaceData,
} from '../shared/types';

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
    spaces: [
      {
        id: 'space-work',
        name: 'Công việc & Dự án',
        icon: '🚀',
        color: '#2563EB',
        description: 'Không gian quản lý các dự án chuyên môn và khách hàng',
        updatedAt: now,
        deleted: false,
      },
      {
        id: 'space-personal',
        name: 'Cá nhân & Gia đình',
        icon: '🏠',
        color: '#10B981',
        description: 'Mục tiêu cá nhân, sức khỏe, tài chính và học tập',
        updatedAt: now,
        deleted: false,
      },
    ],
    projects: [
      {
        id: 'personal',
        spaceId: 'space-personal',
        name: 'Công việc cá nhân',
        description: 'Các đầu việc cá nhân, tài chính, sức khỏe và gia đình',
        color: '#10B981',
        category: 'personal',
        status: 'active',
        lists: ['Chung', 'Tài chính', 'Sức khỏe'],
        updatedAt: now,
        deleted: false,
      },
      {
        id: 'proj-sample-1',
        spaceId: 'space-work',
        name: 'Dự án mẫu #1',
        description: 'Ví dụ một dự án bạn đang tham gia — có thể đổi tên hoặc xóa',
        color: '#3B82F6',
        category: 'project',
        status: 'active',
        lists: ['Backlog', 'Đang triển khai', 'Nghiệm thu'],
        updatedAt: now,
        deleted: false,
      },
    ],
    tasks: [
      {
        id: 'task-welcome-1',
        projectId: 'proj-sample-1',
        listName: 'Đang triển khai',
        title: 'Thiết lập kết nối Cloud-First để đồng bộ Windows & Android',
        notes: 'Vào mục Cài đặt -> Google Cloud để đăng nhập tài khoản Google của bạn.',
        status: 'in_progress',
        priority: 'high',
        progress: 30,
        startDate: today,
        scheduledDate: today,
        dueDate: today,
        storyPoints: 3,
        rescheduleHistory: [],
        createdAt: now,
        updatedAt: now,
        deleted: false,
      },
      {
        id: 'task-welcome-2',
        projectId: 'personal',
        listName: 'Chung',
        title: 'Cập nhật nhật ký cuối ngày & lên lịch cho ngày mai',
        notes: 'Nhấn vào mục Chốt ngày hoặc bấm vào thông báo nhắc cuối ngày.',
        status: 'todo',
        priority: 'medium',
        progress: 0,
        startDate: today,
        scheduledDate: today,
        dueDate: null,
        storyPoints: 1,
        rescheduleHistory: [],
        createdAt: now,
        updatedAt: now,
        deleted: false,
      },
    ],
    customFields: [
      {
        id: 'cf-client',
        name: 'Khách hàng / Đối tác',
        type: 'text',
        projectId: null,
        updatedAt: now,
        deleted: false,
      },
      {
        id: 'cf-budget',
        name: 'Ngân sách (VNĐ)',
        type: 'currency',
        projectId: null,
        updatedAt: now,
        deleted: false,
      },
    ],
    goals: [],
    docs: [],
    sprints: [],
    templates: [
      {
        id: 'tpl-meeting-followup',
        name: 'Biên bản & Hành động sau họp',
        defaultTitle: 'Tổng hợp biên bản họp & phân rã đầu việc',
        defaultNotes: 'Ghi nhận quyết định chính, đầu mối phụ trách và hạn chót.',
        defaultPriority: 'high',
        defaultEstimatedMinutes: 30,
        defaultStoryPoints: 2,
        defaultTags: ['họp', 'follow-up'],
        defaultSubtasks: ['Gửi tóm tắt biên bản', 'Cập nhật deadline các đầu việc', 'Nhắc lịch review'],
        updatedAt: now,
        deleted: false,
      },
    ],
    automations: [
      {
        id: 'auto-blocked-urgent',
        name: 'Khi việc bị vướng → nâng ưu tiên Khẩn cấp',
        enabled: true,
        trigger: 'status_changed',
        triggerValue: 'blocked',
        action: 'set_priority',
        actionValue: 'urgent',
        updatedAt: now,
        deleted: false,
      },
      {
        id: 'auto-subtasks-done',
        name: 'Khi xong toàn bộ việc con → tự hoàn thành Task',
        enabled: true,
        trigger: 'all_subtasks_done',
        triggerValue: 'true',
        action: 'set_status',
        actionValue: 'done',
        updatedAt: now,
        deleted: false,
      },
    ],
    timeEntries: [],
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

function mergeLwwList<T extends { id: string; updatedAt: string }>(local?: T[], remote?: T[]): T[] {
  const map = new Map<string, T>();
  for (const item of local ?? []) {
    map.set(item.id, item);
  }
  for (const item of remote ?? []) {
    const existing = map.get(item.id);
    if (!existing || isNewer(item.updatedAt, existing.updatedAt)) {
      map.set(item.id, item);
    }
  }
  return Array.from(map.values());
}

function mergeComments(a?: TaskComment[], b?: TaskComment[]): TaskComment[] {
  const map = new Map<string, TaskComment>();
  for (const item of [...(a ?? []), ...(b ?? [])]) {
    if (!map.has(item.id)) {
      map.set(item.id, item);
    }
  }
  return Array.from(map.values()).sort((x, y) => Date.parse(x.createdAt) - Date.parse(y.createdAt));
}

function mergeTimeEntries(a?: TimeEntry[], b?: TimeEntry[]): TimeEntry[] {
  const map = new Map<string, TimeEntry>();
  for (const item of [...(a ?? []), ...(b ?? [])]) {
    if (!map.has(item.id)) {
      map.set(item.id, item);
    }
  }
  return Array.from(map.values()).sort((x, y) => Date.parse(y.createdAt) - Date.parse(x.createdAt));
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
  const spaces = mergeLwwList<Space>(local.spaces, remote.spaces);
  const projects = mergeLwwList<Project>(local.projects, remote.projects);
  const customFields = mergeLwwList<CustomFieldDef>(local.customFields, remote.customFields);
  const goals = mergeLwwList<Goal>(local.goals, remote.goals);
  const docs = mergeLwwList<DocPage>(local.docs, remote.docs);
  const sprints = mergeLwwList<Sprint>(local.sprints, remote.sprints);
  const templates = mergeLwwList<TaskTemplate>(local.templates, remote.templates);
  const automations = mergeLwwList<AutomationRule>(local.automations, remote.automations);
  const timeEntries = mergeTimeEntries(local.timeEntries, remote.timeEntries);
  const calendarEvents = mergeLwwList<CalendarEventItem>(local.calendarEvents, remote.calendarEvents);
  const teamMembers = mergeLwwList<TeamMember>(local.teamMembers, remote.teamMembers);
  const whiteboardNodes = mergeLwwList<WhiteboardNode>(local.whiteboardNodes, remote.whiteboardNodes);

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
        comments: mergeComments(existing.comments, t.comments),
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
    spaces,
    projects,
    tasks: Array.from(taskMap.values()),
    customFields,
    goals,
    docs,
    sprints,
    templates,
    automations,
    timeEntries,
    calendarEvents,
    teamMembers,
    whiteboardNodes,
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
