import React, { useEffect, useMemo, useState } from 'react';
import {
  BarChart3,
  Bell,
  BookMarked,
  BookOpen,
  Bot,
  Calendar,
  CalendarClock,
  CheckCircle2,
  ClipboardCheck,
  Cloud,
  Download,
  Edit3,
  FileText,
  FolderKanban,
  GitBranch,
  GitFork,
  Inbox,
  Moon,
  Play,
  Plus,
  RefreshCw,
  Repeat,
  Settings,
  Sparkles,
  Sun,
  Target,
  Trash2,
  Upload,
  Users,
} from 'lucide-react';
import {
  DailyLog,
  DriveSyncStatus,
  EisenhowerQuadrant,
  Project,
  ProjectCategory,
  ProjectStatus,
  RecurrenceType,
  SubtaskItem,
  TaskComment,
  TaskItem,
  TaskPriority,
  TaskStatus,
  WorkspaceData,
} from '../shared/types';
import {
  EisenhowerMatrixView,
  FocusTimerBar,
  formatMinutes,
  KanbanBoardView,
  ProjectDetailModal,
  TaskLinksRow,
  WeeklyPlannerView,
  WeeklyReviewModal,
} from './components/WorkHubV3Views';
import {
  applyAutomationRules,
  CalendarMonthView,
  ClickUpAutomationHub,
  DocsWikiView,
  GanttView,
  GoalsOkrsView,
  SprintsView,
  TableView,
} from './components/ClickUpViews';
import {
  GoogleCalendarSyncView,
  MindMapWhiteboardView,
  TeamCollaborationView,
  WorkHubAiAssistantView,
} from './components/WorkHubV5Views';

type TabKey =
  | 'dashboard'
  | 'tasks'
  | 'projects'
  | 'goals'
  | 'docs'
  | 'sprints'
  | 'mindmap'
  | 'gcal'
  | 'ai'
  | 'team'
  | 'hub'
  | 'review'
  | 'logs'
  | 'settings';
type TaskViewMode = 'list' | 'kanban' | 'table' | 'gantt' | 'calendar' | 'eisenhower' | 'weekly';

function getToday(): string {
  const d = new Date();
  return `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}-${String(
    d.getDate()
  ).padStart(2, '0')}`;
}

function addDays(baseIso: string, days: number): string {
  const [y, m, d] = baseIso.split('-').map(Number);
  const dt = new Date(y, m - 1, d);
  dt.setDate(dt.getDate() + days);
  return `${dt.getFullYear()}-${String(dt.getMonth() + 1).padStart(2, '0')}-${String(
    dt.getDate()
  ).padStart(2, '0')}`;
}

function nextRecurrenceDate(baseIso: string, rec: RecurrenceType): string {
  if (rec === 'daily') return addDays(baseIso, 1);
  if (rec === 'weekly') return addDays(baseIso, 7);
  if (rec === 'monthly') return addDays(baseIso, 30);
  return baseIso;
}

const PRIORITY_LABELS: Record<TaskPriority, string> = {
  urgent: 'Khẩn cấp',
  high: 'Cao',
  medium: 'Trung bình',
  low: 'Thấp',
};

const STATUS_LABELS: Record<TaskStatus, string> = {
  todo: 'Chưa làm',
  in_progress: 'Đang làm',
  blocked: 'Đang vướng',
  done: 'Hoàn thành',
};

const PROJ_STATUS_LABELS: Record<ProjectStatus, string> = {
  active: 'Đang chạy',
  on_hold: 'Tạm dừng',
  completed: 'Hoàn thành',
  archived: 'Lưu trữ',
};

const RECURRENCE_LABELS: Record<RecurrenceType, string> = {
  none: 'Không lặp',
  daily: 'Hàng ngày',
  weekly: 'Hàng tuần',
  monthly: 'Hàng tháng',
};

function DonutChart({
  done,
  inProgress,
  blocked,
  todo,
  pct,
}: {
  done: number;
  inProgress: number;
  blocked: number;
  todo: number;
  pct: number;
}) {
  const total = Math.max(1, done + inProgress + blocked + todo);
  const r = 52;
  const circ = 2 * Math.PI * r;
  const segments = [
    { val: done, color: '#10b981' },
    { val: inProgress, color: '#2563eb' },
    { val: blocked, color: '#ef4444' },
    { val: todo, color: '#94a3b8' },
  ];
  let offset = 0;

  return (
    <svg width="140" height="140" viewBox="0 0 140 140">
      <circle cx="70" cy="70" r={r} fill="none" stroke="var(--surface-2)" strokeWidth="18" />
      {segments.map((s, idx) => {
        const len = (s.val / total) * circ;
        const dashOffset = -offset;
        offset += len;
        if (s.val === 0) return null;
        return (
          <circle
            key={idx}
            cx="70"
            cy="70"
            r={r}
            fill="none"
            stroke={s.color}
            strokeWidth="18"
            strokeDasharray={`${len} ${circ - len}`}
            strokeDashoffset={dashOffset}
            transform="rotate(-90 70 70)"
          />
        );
      })}
      <text x="70" y="68" textAnchor="middle" fontSize="22" fontWeight="700" fill="currentColor">
        {pct}%
      </text>
      <text x="70" y="86" textAnchor="middle" fontSize="11" fill="var(--muted)">
        Hoàn thành
      </text>
    </svg>
  );
}

export function App() {
  const [tab, setTab] = useState<TabKey>('dashboard');
  const [taskViewMode, setTaskViewMode] = useState<TaskViewMode>('list');
  const [workspace, setWorkspace] = useState<WorkspaceData | null>(null);
  const [driveStatus, setDriveStatus] = useState<DriveSyncStatus>({
    connected: false,
    syncing: false,
    folderName: 'WorkHub',
  });
  const [autoStart, setAutoStart] = useState(false);
  const [authBusy, setAuthBusy] = useState(false);
  const [toastMsg, setToastMsg] = useState<string | null>(null);

  // Quick Inbox input & Focus Timer & Weekly Report
  const [inboxInput, setInboxInput] = useState('');
  const [focusTask, setFocusTask] = useState<TaskItem | null>(null);
  const [showWeeklyReport, setShowWeeklyReport] = useState(false);
  const [detailProject, setDetailProject] = useState<Project | null>(null);

  // Search & filters
  const [searchQuery, setSearchQuery] = useState('');
  const [statusFilter, setStatusFilter] = useState<'all' | 'inbox' | 'today' | 'overdue' | 'blocked' | 'done'>('all');
  const [selectedProjectFilter, setSelectedProjectFilter] = useState<string>('all');
  const [selectedTagFilter, setSelectedTagFilter] = useState<string>('all');

  // Modals
  const [editingTask, setEditingTask] = useState<TaskItem | null>(null);
  const [showTaskModal, setShowTaskModal] = useState(false);
  const [editingProject, setEditingProject] = useState<Project | null>(null);
  const [showProjectModal, setShowProjectModal] = useState(false);
  const [rescheduleTask, setRescheduleTask] = useState<TaskItem | null>(null);
  const [rescheduleDate, setRescheduleDate] = useState(addDays(getToday(), 1));
  const [rescheduleReason, setRescheduleReason] = useState('');

  // Task editor fields
  const [taskTitle, setTaskTitle] = useState('');
  const [taskProjectId, setTaskProjectId] = useState<string>('personal');
  const [taskPriority, setTaskPriority] = useState<TaskPriority>('medium');
  const [taskStatus, setTaskStatus] = useState<TaskStatus>('todo');
  const [taskScheduledDate, setTaskScheduledDate] = useState<string>(getToday());
  const [taskDueDate, setTaskDueDate] = useState<string>('');
  const [taskEstimatedMin, setTaskEstimatedMin] = useState<number>(30);
  const [taskTimeBlock, setTaskTimeBlock] = useState<string>('');
  const [taskReminderAt, setTaskReminderAt] = useState<string>('');
  const [taskRecurrence, setTaskRecurrence] = useState<RecurrenceType>('none');
  const [taskEisenhower, setTaskEisenhower] = useState<EisenhowerQuadrant>('schedule');
  const [taskTagsText, setTaskTagsText] = useState<string>('');
  const [taskLinksText, setTaskLinksText] = useState<string>('');
  const [taskNotes, setTaskNotes] = useState('');
  const [taskSubtasks, setTaskSubtasks] = useState<SubtaskItem[]>([]);
  const [newSubtaskTitle, setNewSubtaskTitle] = useState('');
  const [taskStartDate, setTaskStartDate] = useState<string>('');
  const [taskStoryPoints, setTaskStoryPoints] = useState<number>(0);
  const [taskSprintId, setTaskSprintId] = useState<string>('');
  const [taskListName, setTaskListName] = useState<string>('');
  const [taskBlockedBy, setTaskBlockedBy] = useState<string[]>([]);
  const [taskCustomFields, setTaskCustomFields] = useState<Record<string, string>>({});
  const [taskComments, setTaskComments] = useState<TaskComment[]>([]);
  const [newCommentText, setNewCommentText] = useState('');
  const [taskAssigneeEmail, setTaskAssigneeEmail] = useState('');

  // Project editor fields
  const [projName, setProjName] = useState('');
  const [projDesc, setProjDesc] = useState('');
  const [projColor, setProjColor] = useState('#2563EB');
  const [projCategory, setProjCategory] = useState<ProjectCategory>('project');
  const [projStatus, setProjStatus] = useState<ProjectStatus>('active');
  const [projSpaceId, setProjSpaceId] = useState<string>('');

  // Daily logs
  const [logDates, setLogDates] = useState<string[]>([]);
  const [activeLogDate, setActiveLogDate] = useState<string>(getToday());
  const [logDraft, setLogDraft] = useState<DailyLog>({
    date: getToday(),
    updatedAt: new Date().toISOString(),
    device: 'windows-desktop',
    doneSection: '',
    statusSection: '',
    planSection: '',
  });

  const today = getToday();

  const flash = (msg: string) => {
    setToastMsg(msg);
    setTimeout(() => setToastMsg((prev) => (prev === msg ? null : prev)), 3500);
  };

  useEffect(() => {
    (async () => {
      const [ws, status, dates, auto] = await Promise.all([
        window.workhub.getWorkspace(),
        window.workhub.getDriveStatus(),
        window.workhub.listDailyLogDates(),
        window.workhub.getAutoStart(),
      ]);
      setWorkspace(ws);
      setDriveStatus(status);
      setLogDates(dates);
      setAutoStart(auto);
    })();

    const offNav = window.workhub.onNavigate((target) => {
      if (['dashboard', 'tasks', 'projects', 'review', 'logs', 'settings'].includes(target)) {
        setTab(target as TabKey);
      }
    });
    const offSync = window.workhub.onSynced((payload) => {
      setWorkspace(payload.workspace);
      setDriveStatus(payload.status);
    });
    return () => {
      offNav();
      offSync();
    };
  }, []);

  useEffect(() => {
    (async () => {
      const existing = await window.workhub.getDailyLog(activeLogDate);
      if (existing) {
        setLogDraft(existing);
      } else {
        setLogDraft({
          date: activeLogDate,
          updatedAt: new Date().toISOString(),
          device: 'windows-desktop',
          doneSection: '',
          statusSection: '',
          planSection: '',
        });
      }
    })();
  }, [activeLogDate]);

  const activeProjects = useMemo(
    () => (workspace?.projects ?? []).filter((p) => !p.deleted),
    [workspace]
  );

  const activeTasks = useMemo(
    () => (workspace?.tasks ?? []).filter((t) => !t.deleted),
    [workspace]
  );

  const projectMap = useMemo(() => {
    const map = new Map<string, Project>();
    for (const p of activeProjects) map.set(p.id, p);
    return map;
  }, [activeProjects]);

  const allTags = useMemo(() => {
    const set = new Set<string>();
    for (const t of activeTasks) {
      for (const tag of t.tags ?? []) set.add(tag);
    }
    return Array.from(set).sort();
  }, [activeTasks]);

  const inboxCount = useMemo(
    () => activeTasks.filter((t) => t.isInbox && t.status !== 'done').length,
    [activeTasks]
  );

  const pendingForReview = useMemo(
    () =>
      activeTasks.filter(
        (t) => t.status !== 'done' && !t.isInbox && (!t.scheduledDate || t.scheduledDate <= today)
      ),
    [activeTasks, today]
  );

  const todayLoadMinutes = useMemo(
    () =>
      activeTasks
        .filter((t) => t.status !== 'done' && t.scheduledDate === today)
        .reduce((acc, t) => acc + (t.estimatedMinutes ?? 30), 0),
    [activeTasks, today]
  );

  const filteredTasks = useMemo(() => {
    const q = searchQuery.trim().toLowerCase();
    return activeTasks
      .filter((t) => {
        const matchQ =
          !q ||
          t.title.toLowerCase().includes(q) ||
          t.notes.toLowerCase().includes(q) ||
          (t.tags ?? []).some((tg) => tg.toLowerCase().includes(q));
        const matchProj =
          selectedProjectFilter === 'all' || t.projectId === selectedProjectFilter;
        const matchTag =
          selectedTagFilter === 'all' || (t.tags ?? []).includes(selectedTagFilter);
        const matchStatus =
          statusFilter === 'all'
            ? true
            : statusFilter === 'inbox'
            ? Boolean(t.isInbox) && t.status !== 'done'
            : statusFilter === 'today'
            ? t.status !== 'done' && (!t.scheduledDate || t.scheduledDate <= today)
            : statusFilter === 'overdue'
            ? t.status !== 'done' && Boolean(t.scheduledDate && t.scheduledDate < today)
            : statusFilter === 'blocked'
            ? t.status === 'blocked'
            : t.status === 'done';
        return matchQ && matchProj && matchTag && matchStatus;
      })
      .sort((a, b) => Number(a.status === 'done') - Number(b.status === 'done'));
  }, [activeTasks, searchQuery, selectedProjectFilter, selectedTagFilter, statusFilter, today]);

  const persistWorkspace = async (next: WorkspaceData) => {
    setWorkspace(next);
    const saved = await window.workhub.saveWorkspace(next);
    setWorkspace(saved);
  };

  const handleQuickAddInbox = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!workspace || !inboxInput.trim()) return;
    const now = new Date().toISOString();
    const task: TaskItem = {
      id: `task-${Date.now()}`,
      projectId: 'personal',
      title: inboxInput.trim(),
      notes: '',
      status: 'todo',
      priority: 'medium',
      progress: 0,
      scheduledDate: null,
      dueDate: null,
      isInbox: true,
      estimatedMinutes: 30,
      actualMinutes: 0,
      recurrence: 'none',
      tags: [],
      eisenhower: 'schedule',
      links: [],
      subtasks: [],
      rescheduleHistory: [],
      createdAt: now,
      updatedAt: now,
      deleted: false,
    };
    await persistWorkspace({
      ...workspace,
      updatedAt: now,
      tasks: [task, ...workspace.tasks],
    });
    setInboxInput('');
    flash('Đã ghi nhanh vào Hộp thư đến (Inbox)!');
  };

  const openTaskEditor = (task: TaskItem | null) => {
    setEditingTask(task);
    setTaskTitle(task?.title ?? '');
    setTaskProjectId(task?.projectId ?? activeProjects[0]?.id ?? 'personal');
    setTaskPriority(task?.priority ?? 'medium');
    setTaskStatus(task?.status ?? 'todo');
    setTaskStartDate(task?.startDate ?? today);
    setTaskScheduledDate(task?.scheduledDate ?? today);
    setTaskDueDate(task?.dueDate ?? '');
    setTaskEstimatedMin(task?.estimatedMinutes ?? 30);
    setTaskStoryPoints(task?.storyPoints ?? 0);
    setTaskSprintId(task?.sprintId ?? '');
    setTaskListName(task?.listName ?? '');
    setTaskTimeBlock(task?.timeBlockStart ?? '');
    setTaskReminderAt(task?.reminderAt ?? '');
    setTaskRecurrence(task?.recurrence ?? 'none');
    setTaskEisenhower(task?.eisenhower ?? 'schedule');
    setTaskTagsText((task?.tags ?? []).join(', '));
    setTaskLinksText((task?.links ?? []).join('\n'));
    setTaskNotes(task?.notes ?? '');
    setTaskSubtasks(task?.subtasks ?? []);
    setTaskBlockedBy(task?.blockedBy ?? []);
    setTaskCustomFields(task?.customFields ?? {});
    setTaskComments(task?.comments ?? []);
    setTaskAssigneeEmail(task?.assigneeEmail ?? '');
    setNewCommentText('');
    setNewSubtaskTitle('');
    setShowTaskModal(true);
  };

  const openProjectEditor = (proj: Project | null) => {
    setEditingProject(proj);
    setProjName(proj?.name ?? '');
    setProjDesc(proj?.description ?? '');
    setProjColor(proj?.color ?? '#2563EB');
    setProjCategory(proj?.category ?? 'project');
    setProjStatus(proj?.status ?? 'active');
    setProjSpaceId(proj?.spaceId ?? '');
    setShowProjectModal(true);
  };

  const handleUpdateTask = async (id: string, patch: Partial<TaskItem>) => {
    if (!workspace) return;
    const now = new Date().toISOString();
    const existing = workspace.tasks.find((t) => t.id === id);
    let spawnedNext: TaskItem | null = null;
    let triggeredAutomations: string[] = [];

    const updatedTasks = workspace.tasks.map((t) => {
      if (t.id !== id) return t;
      const nextStatus = patch.status ?? t.status;
      const merged: TaskItem = {
        ...t,
        ...patch,
        progress:
          patch.status === 'done'
            ? 100
            : patch.progress !== undefined
            ? patch.progress
            : t.progress,
        completedAt: nextStatus === 'done' ? t.completedAt ?? today : null,
        updatedAt: now,
      };
      const autoRes = applyAutomationRules(t, merged, workspace.automations);
      triggeredAutomations = autoRes.triggeredNames;
      return autoRes.task;
    });

    const updatedTarget = updatedTasks.find((t) => t.id === id);

    // Auto-spawn next occurrence when a recurring task is marked done
    if (
      existing &&
      updatedTarget?.status === 'done' &&
      existing.status !== 'done' &&
      existing.recurrence &&
      existing.recurrence !== 'none'
    ) {
      const nextDate = nextRecurrenceDate(existing.scheduledDate ?? today, existing.recurrence);
      spawnedNext = {
        ...existing,
        id: `task-${Date.now()}-rec`,
        status: 'todo',
        progress: 0,
        actualMinutes: 0,
        completedAt: null,
        scheduledDate: nextDate,
        dueDate: existing.dueDate ? nextRecurrenceDate(existing.dueDate, existing.recurrence) : null,
        reminderAt: null,
        subtasks: (existing.subtasks ?? []).map((s) => ({ ...s, done: false })),
        rescheduleHistory: [],
        createdAt: now,
        updatedAt: now,
      };
    }

    await persistWorkspace({
      ...workspace,
      updatedAt: now,
      tasks: spawnedNext ? [spawnedNext, ...updatedTasks] : updatedTasks,
    });

    if (spawnedNext) {
      flash(`Đã hoàn thành & tự tạo kỳ lặp tiếp theo vào ngày ${spawnedNext.scheduledDate}!`);
    } else if (triggeredAutomations.length > 0) {
      flash(`⚡ Automation đã chạy: ${triggeredAutomations.join(', ')}`);
    }
  };

  const handleSaveTaskModal = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!workspace || !taskTitle.trim()) return;
    const now = new Date().toISOString();
    const parsedTags = taskTagsText
      .split(',')
      .map((s) => s.trim())
      .filter(Boolean)
      .map((s) => (s.startsWith('#') ? s : `#${s}`));
    const parsedLinks = taskLinksText
      .split('\n')
      .map((s) => s.trim())
      .filter((s) => /^https?:\/\//i.test(s));

    const computedProgress =
      taskStatus === 'done'
        ? 100
        : taskSubtasks.length > 0
        ? Math.round((taskSubtasks.filter((s) => s.done).length / taskSubtasks.length) * 100)
        : editingTask?.progress ?? 0;

    const assignedMember = (workspace.teamMembers ?? []).find(
      (m) => !m.deleted && m.email === taskAssigneeEmail
    );

    if (editingTask) {
      await handleUpdateTask(editingTask.id, {
        title: taskTitle.trim(),
        projectId: taskProjectId || 'personal',
        listName: taskListName.trim() || null,
        sprintId: taskSprintId || null,
        priority: taskPriority,
        status: taskStatus,
        progress: computedProgress,
        startDate: taskStartDate || null,
        scheduledDate: taskScheduledDate || null,
        dueDate: taskDueDate || null,
        isInbox: false,
        estimatedMinutes: Math.max(5, Number(taskEstimatedMin) || 30),
        storyPoints: Math.max(0, Number(taskStoryPoints) || 0),
        timeBlockStart: taskTimeBlock || null,
        reminderAt: taskReminderAt || null,
        recurrence: taskRecurrence,
        eisenhower: taskEisenhower,
        tags: parsedTags,
        links: parsedLinks,
        notes: taskNotes.trim(),
        subtasks: taskSubtasks,
        blockedBy: taskBlockedBy,
        customFields: taskCustomFields,
        comments: taskComments,
        assigneeEmail: assignedMember?.email ?? null,
        assigneeName: assignedMember?.name ?? null,
      });
      flash('Đã cập nhật công việc.');
    } else {
      const rawCreated: TaskItem = {
        id: `task-${Date.now()}`,
        projectId: taskProjectId || 'personal',
        listName: taskListName.trim() || null,
        sprintId: taskSprintId || null,
        title: taskTitle.trim(),
        notes: taskNotes.trim(),
        status: taskStatus,
        priority: taskPriority,
        progress: computedProgress,
        startDate: taskStartDate || today,
        scheduledDate: taskScheduledDate || today,
        dueDate: taskDueDate || null,
        isInbox: false,
        estimatedMinutes: Math.max(5, Number(taskEstimatedMin) || 30),
        actualMinutes: 0,
        storyPoints: Math.max(0, Number(taskStoryPoints) || 0),
        timeBlockStart: taskTimeBlock || null,
        reminderAt: taskReminderAt || null,
        recurrence: taskRecurrence,
        eisenhower: taskEisenhower,
        tags: parsedTags,
        links: parsedLinks,
        subtasks: taskSubtasks,
        blockedBy: taskBlockedBy,
        customFields: taskCustomFields,
        comments: taskComments,
        assigneeEmail: assignedMember?.email ?? null,
        assigneeName: assignedMember?.name ?? null,
        completedAt: taskStatus === 'done' ? today : null,
        rescheduleHistory: [],
        createdAt: now,
        updatedAt: now,
        deleted: false,
      };
      const autoRes = applyAutomationRules(null, rawCreated, workspace.automations);
      await persistWorkspace({
        ...workspace,
        updatedAt: now,
        tasks: [autoRes.task, ...workspace.tasks],
      });
      flash(
        autoRes.triggeredNames.length > 0
          ? `Đã thêm công việc & chạy Automation: ${autoRes.triggeredNames.join(', ')}`
          : 'Đã thêm công việc mới.'
      );
    }
    setShowTaskModal(false);
    setEditingTask(null);
  };

  const handleSaveProjectModal = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!workspace || !projName.trim()) return;
    const now = new Date().toISOString();
    if (editingProject) {
      await persistWorkspace({
        ...workspace,
        updatedAt: now,
        projects: workspace.projects.map((p) =>
          p.id === editingProject.id
            ? {
                ...p,
                spaceId: projSpaceId || null,
                name: projName.trim(),
                description: projDesc.trim(),
                color: projColor,
                category: projCategory,
                status: projStatus,
                updatedAt: now,
              }
            : p
        ),
      });
      flash('Đã cập nhật dự án.');
    } else {
      const proj: Project = {
        id: `proj-${Date.now()}`,
        spaceId: projSpaceId || null,
        name: projName.trim(),
        description: projDesc.trim(),
        color: projColor,
        category: projCategory,
        status: projStatus,
        lists: ['Backlog', 'Đang làm', 'Hoàn thành'],
        milestones: [],
        meetingNotes: [],
        updatedAt: now,
        deleted: false,
      };
      await persistWorkspace({
        ...workspace,
        updatedAt: now,
        projects: [...workspace.projects, proj],
      });
      flash('Đã tạo dự án mới.');
    }
    setShowProjectModal(false);
    setEditingProject(null);
  };

  const handleConfirmReschedule = async () => {
    if (!rescheduleTask || !workspace) return;
    const now = new Date().toISOString();
    const entry = {
      fromDate: rescheduleTask.scheduledDate,
      toDate: rescheduleDate,
      reason: rescheduleReason.trim() || 'Cập nhật lại lịch hàng ngày',
      at: now,
    };
    await handleUpdateTask(rescheduleTask.id, {
      scheduledDate: rescheduleDate,
      isInbox: false,
      rescheduleHistory: [...rescheduleTask.rescheduleHistory, entry],
    });
    setRescheduleTask(null);
    setRescheduleReason('');
    flash(`Đã dời lịch sang ${rescheduleDate}.`);
  };

  const handleSaveDailyLog = async () => {
    const saved = await window.workhub.saveDailyLog({
      ...logDraft,
      date: activeLogDate,
    });
    setLogDraft(saved);
    const dates = await window.workhub.listDailyLogDates();
    setLogDates(dates);
    flash(`Đã lưu nhật ký ngày ${activeLogDate}.md`);
  };

  const handleAutoFillLogFromToday = () => {
    const doneToday = activeTasks.filter(
      (t) => t.status === 'done' && t.updatedAt.slice(0, 10) === today
    );
    const blockedOrInProgress = activeTasks.filter(
      (t) => t.status === 'in_progress' || t.status === 'blocked'
    );
    const tomorrow = addDays(today, 1);
    const tomorrowTasks = activeTasks.filter(
      (t) => t.status !== 'done' && t.scheduledDate === tomorrow
    );

    setActiveLogDate(today);
    setLogDraft({
      ...logDraft,
      date: today,
      doneSection:
        doneToday
          .map((t) => `- [x] ${t.title} (${formatMinutes(t.actualMinutes ?? 0)})`)
          .join('\n') || '- ',
      statusSection:
        blockedOrInProgress
          .map(
            (t) =>
              `- [${STATUS_LABELS[t.status]} - ${t.progress}%] ${t.title}${
                t.notes ? `: ${t.notes}` : ''
              }`
          )
          .join('\n') || '- ',
      planSection: tomorrowTasks.map((t) => `- [ ] ${t.title}`).join('\n') || '- ',
    });
    flash('Đã tự động tổng hợp dữ liệu hôm nay vào mẫu nhật ký.');
  };

  const handleExportJsonFile = () => {
    if (!workspace) return;
    const blob = new Blob([JSON.stringify(workspace, null, 2)], { type: 'application/json' });
    const url = URL.createObjectURL(blob);
    const a = document.createElement('a');
    a.href = url;
    a.download = 'workspace.json';
    a.click();
    URL.revokeObjectURL(url);
    flash('Đã xuất tệp sao lưu workspace.json.');
  };

  const handleImportJsonFile = (e: React.ChangeEvent<HTMLInputElement>) => {
    const file = e.target.files?.[0];
    if (!file || !workspace) return;
    const reader = new FileReader();
    reader.onload = async () => {
      try {
        const parsed = JSON.parse(String(reader.result)) as WorkspaceData;
        if (parsed.schemaVersion !== 1 || !Array.isArray(parsed.tasks)) {
          throw new Error('Định dạng file workspace.json không hợp lệ.');
        }
        await persistWorkspace(parsed);
        flash('Đã nhập dữ liệu từ tệp workspace.json thành công!');
      } catch (err) {
        flash(err instanceof Error ? err.message : 'Lỗi đọc file JSON.');
      }
    };
    reader.readAsText(file);
    e.target.value = '';
  };

  const handleSyncNow = async () => {
    setDriveStatus((s) => ({ ...s, syncing: true }));
    const res = await window.workhub.syncNow();
    setWorkspace(res.workspace);
    setDriveStatus(res.status);
    const dates = await window.workhub.listDailyLogDates();
    setLogDates(dates);
    if (res.status.error) {
      flash(`Lỗi đồng bộ: ${res.status.error}`);
    } else {
      flash('Đã đồng bộ hai chiều với Google Cloud Firestore!');
    }
  };

  const handleConnectCloud = async (e: React.FormEvent) => {
    e.preventDefault();
    setAuthBusy(true);
    try {
      const res = await window.workhub.signInDrive();
      setWorkspace(res.workspace);
      setDriveStatus(res.status);
      flash('Đã kết nối và đồng bộ Google Cloud Firestore thành công!');
    } catch (err) {
      flash(err instanceof Error ? err.message : 'Lỗi kết nối Google Cloud.');
    } finally {
      setAuthBusy(false);
    }
  };

  if (!workspace) {
    return <div className="main">Đang tải dữ liệu WorkHub...</div>;
  }

  const isDark = workspace.settings.theme === 'dark';
  const dailyCap = workspace.settings.dailyCapacityMinutes ?? 480;
  const pomodoroMin = workspace.settings.pomodoroMinutes ?? 25;
  const isOverloaded = todayLoadMinutes > dailyCap;

  const doneCount = activeTasks.filter((t) => t.status === 'done').length;
  const inProgCount = activeTasks.filter((t) => t.status === 'in_progress').length;
  const blockedCount = activeTasks.filter((t) => t.status === 'blocked').length;
  const todoCount = activeTasks.filter((t) => t.status === 'todo').length;
  const overdueCount = activeTasks.filter(
    (t) => t.status !== 'done' && t.scheduledDate && t.scheduledDate < today
  ).length;
  const completionPct =
    activeTasks.length === 0 ? 0 : Math.round((doneCount / activeTasks.length) * 100);
  const totalActualMin = activeTasks.reduce((acc, t) => acc + (t.actualMinutes ?? 0), 0);
  const totalEstimatedMin = activeTasks.reduce((acc, t) => acc + (t.estimatedMinutes ?? 30), 0);
  const bottlenecks = activeTasks
    .filter((t) => t.rescheduleHistory.length > 0)
    .sort((a, b) => b.rescheduleHistory.length - a.rescheduleHistory.length)
    .slice(0, 4);

  const toggleTheme = () =>
    persistWorkspace({
      ...workspace,
      settings: {
        ...workspace.settings,
        theme: isDark ? 'light' : 'dark',
        updatedAt: new Date().toISOString(),
      },
    });

  const renderTaskRow = (task: TaskItem) => {
    const proj = task.projectId ? projectMap.get(task.projectId) : undefined;
    const isOverdue = Boolean(
      task.status !== 'done' && task.scheduledDate && task.scheduledDate < today
    );
    const subDone = (task.subtasks ?? []).filter((s) => s.done).length;
    const subTotal = (task.subtasks ?? []).length;

    return (
      <div
        key={task.id}
        className={`task-row ${isOverdue ? 'overdue' : ''}`}
        style={{ borderLeftColor: isOverdue ? '#ef4444' : proj?.color ?? '#2563eb' }}
      >
        <div className="task-top">
          <input
            type="checkbox"
            checked={task.status === 'done'}
            onChange={(e) =>
              handleUpdateTask(task.id, {
                status: e.target.checked ? 'done' : 'in_progress',
                progress: e.target.checked ? 100 : Math.min(task.progress, 90),
              })
            }
          />
          <span
            className={`task-title ${task.status === 'done' ? 'done' : ''}`}
            style={{ cursor: 'pointer' }}
            onClick={() => openTaskEditor(task)}
          >
            {task.title}
          </span>
          {task.isInbox && <span className="tag" style={{ color: '#7c3aed' }}>📥 Inbox</span>}
          {proj && (
            <span className="tag" style={{ borderLeft: `3px solid ${proj.color}` }}>
              {proj.name}{task.listName ? ` / ${task.listName}` : ''}
            </span>
          )}
          <span className={`tag priority-${task.priority}`}>
            {PRIORITY_LABELS[task.priority]}
          </span>
          {(task.storyPoints ?? 0) > 0 && (
            <span className="tag">⚡ {task.storyPoints} pts</span>
          )}
          {(task.blockedBy ?? []).some((bid) => {
            const bt = activeTasks.find((x) => x.id === bid);
            return bt && bt.status !== 'done';
          }) && (
            <span className="tag" style={{ color: '#ef4444', borderColor: '#ef4444' }}>
              🔒 Bị chặn
            </span>
          )}
          {task.recurrence && task.recurrence !== 'none' && (
            <span className="tag">
              <Repeat size={10} /> {RECURRENCE_LABELS[task.recurrence]}
            </span>
          )}
          {(task.tags ?? []).map((tg) => (
            <span key={tg} className="tag" style={{ color: 'var(--primary)' }}>
              {tg}
            </span>
          ))}
        </div>

        {task.notes && (
          <div style={{ fontSize: 12.5, color: 'var(--muted)', paddingLeft: 24 }}>
            {task.notes}
          </div>
        )}

        <TaskLinksRow links={task.links} />

        <div className="task-meta" style={{ paddingLeft: 24 }}>
          <span>Lịch: {task.scheduledDate ?? 'Inbox'}</span>
          {task.timeBlockStart && <span>⏰ {task.timeBlockStart}</span>}
          <span>
            ⏱ {formatMinutes(task.actualMinutes ?? 0)} / {formatMinutes(task.estimatedMinutes ?? 30)}
          </span>
          {task.reminderAt && <span>🔔 {task.reminderAt.replace('T', ' ')}</span>}
          {isOverdue && <span style={{ color: '#ef4444', fontWeight: 600 }}>Quá lịch</span>}
          {subTotal > 0 && (
            <span style={{ color: 'var(--primary)', fontWeight: 600 }}>
              Checklist: {subDone}/{subTotal}
            </span>
          )}

          <div className="progress-wrap">
            <span>{task.progress}%</span>
            <input
              type="range"
              min={0}
              max={100}
              step={10}
              value={task.progress}
              onChange={(e) =>
                handleUpdateTask(task.id, {
                  progress: Number(e.target.value),
                  status:
                    Number(e.target.value) === 100
                      ? 'done'
                      : task.status === 'done'
                      ? 'in_progress'
                      : task.status,
                })
              }
            />
          </div>

          <div style={{ marginLeft: 'auto', display: 'flex', gap: 6 }}>
            {task.status !== 'done' && (
              <button
                className="btn btn-primary btn-sm"
                onClick={() => setFocusTask(task)}
                title="Bắt đầu Pomodoro"
              >
                <Play size={12} /> Tập trung
              </button>
            )}
            <button className="btn btn-sm" onClick={() => openTaskEditor(task)}>
              <Edit3 size={12} /> Sửa
            </button>
            <button
              className="btn btn-warning btn-sm"
              onClick={() => {
                setRescheduleTask(task);
                setRescheduleDate(addDays(today, 1));
              }}
            >
              <CalendarClock size={12} /> Dời
            </button>
            <button
              className="btn btn-danger btn-sm"
              onClick={() => handleUpdateTask(task.id, { deleted: true })}
            >
              <Trash2 size={12} />
            </button>
          </div>
        </div>
      </div>
    );
  };

  return (
    <div className="layout" data-theme={isDark ? 'dark' : 'light'}>
      <aside className="sidebar">
        <div className="brand">
          <div className="brand-badge">W</div>
          <div>
            <h1>WorkHub v5</h1>
            <small>ClickUp + AI + Team • Cloud</small>
          </div>
        </div>

        <button className={`nav-btn ${tab === 'dashboard' ? 'active' : ''}`} onClick={() => setTab('dashboard')}>
          <BarChart3 size={17} /> Tổng quan & Thống kê
        </button>
        <button className={`nav-btn ${tab === 'tasks' ? 'active' : ''}`} onClick={() => setTab('tasks')}>
          <CheckCircle2 size={17} /> Công việc & Đa góc nhìn
          {inboxCount > 0 && <span className="nav-badge">{inboxCount}</span>}
        </button>
        <button className={`nav-btn ${tab === 'projects' ? 'active' : ''}`} onClick={() => setTab('projects')}>
          <FolderKanban size={17} /> Dự án & Milestones
        </button>
        <button className={`nav-btn ${tab === 'goals' ? 'active' : ''}`} onClick={() => setTab('goals')}>
          <Target size={17} /> Mục tiêu & OKRs
        </button>
        <button className={`nav-btn ${tab === 'docs' ? 'active' : ''}`} onClick={() => setTab('docs')}>
          <BookMarked size={17} /> Tài liệu & Wiki
        </button>
        <button className={`nav-btn ${tab === 'sprints' ? 'active' : ''}`} onClick={() => setTab('sprints')}>
          <GitBranch size={17} /> Sprints & Burndown
        </button>
        <button className={`nav-btn ${tab === 'mindmap' ? 'active' : ''}`} onClick={() => setTab('mindmap')}>
          <GitFork size={17} /> Mind Map & Bảng trắng
        </button>
        <button className={`nav-btn ${tab === 'gcal' ? 'active' : ''}`} onClick={() => setTab('gcal')}>
          <Calendar size={17} /> Google Calendar 2 chiều
        </button>
        <button className={`nav-btn ${tab === 'ai' ? 'active' : ''}`} onClick={() => setTab('ai')}>
          <Bot size={17} /> Trợ lý AI (Gemini)
        </button>
        <button className={`nav-btn ${tab === 'team' ? 'active' : ''}`} onClick={() => setTab('team')}>
          <Users size={17} /> Đội nhóm & Workload
        </button>
        <button className={`nav-btn ${tab === 'hub' ? 'active' : ''}`} onClick={() => setTab('hub')}>
          <Sparkles size={17} /> Tự động hóa & Hub
        </button>
        <button className={`nav-btn ${tab === 'review' ? 'active' : ''}`} onClick={() => setTab('review')}>
          <ClipboardCheck size={17} /> Chốt ngày
          {pendingForReview.length > 0 && <span className="nav-badge">{pendingForReview.length}</span>}
        </button>
        <button className={`nav-btn ${tab === 'logs' ? 'active' : ''}`} onClick={() => setTab('logs')}>
          <BookOpen size={17} /> Nhật ký ngày
        </button>
        <button className={`nav-btn ${tab === 'settings' ? 'active' : ''}`} onClick={() => setTab('settings')}>
          <Settings size={17} /> Thiết lập & Cloud
        </button>

        <div className="sidebar-footer">
          <button className="btn btn-sm" style={{ justifyContent: 'center' }} onClick={toggleTheme}>
            {isDark ? <Sun size={14} /> : <Moon size={14} />}
            {isDark ? 'Chuyển sang Nền sáng' : 'Chuyển sang Nền tối'}
          </button>
          <div className="sync-pill">
            <span className={`dot ${driveStatus.error || driveStatus.pendingSync ? 'error' : driveStatus.connected ? 'online' : ''}`} />
            <span style={{ overflow: 'hidden', textOverflow: 'ellipsis', whiteSpace: 'nowrap' }}>
              {driveStatus.connected
                ? driveStatus.pendingSync
                  ? 'Offline • Chờ đẩy Cloud'
                  : driveStatus.accountEmail || 'Cloud-First • Đã đồng bộ'
                : 'Chưa kết nối Cloud'}
            </span>
          </div>
          <button
            className="btn btn-primary"
            style={{ width: '100%', justifyContent: 'center' }}
            onClick={handleSyncNow}
            disabled={!driveStatus.connected || driveStatus.syncing}
          >
            <RefreshCw size={15} />
            {driveStatus.syncing ? 'Đang tải từ Cloud...' : 'Làm mới từ Cloud'}
          </button>
        </div>
      </aside>

      <main className="main">
        {!driveStatus.connected && (
          <div className="banner" style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', gap: 12 }}>
            <span>
              <strong>Chế độ Cloud-First:</strong> Đăng nhập Google Cloud để lưu & đồng bộ dữ liệu trực tiếp trên Cloud Firestore (dữ liệu hiện tại chỉ nằm ở bộ nhớ đệm tạm).
            </span>
            <button className="btn btn-primary btn-sm" onClick={() => setTab('settings')}>
              Đăng nhập ngay
            </button>
          </div>
        )}
        {driveStatus.pendingSync && driveStatus.connected && (
          <div className="banner error">
            Đang ở chế độ Offline — có thay đổi tạm trong bộ nhớ đệm chưa đẩy được lên Cloud. Hệ thống sẽ tự đẩy lại khi có mạng.
          </div>
        )}
        {focusTask && (
          <FocusTimerBar
            task={focusTask}
            defaultMinutes={pomodoroMin}
            onCompleteSession={async (taskId, loggedMin) => {
              const target = activeTasks.find((t) => t.id === taskId);
              if (target && workspace) {
                const now = new Date().toISOString();
                await persistWorkspace({
                  ...workspace,
                  updatedAt: now,
                  timeEntries: [
                    {
                      id: `te-pomo-${Date.now()}`,
                      taskId,
                      date: today,
                      minutes: loggedMin,
                      note: 'Phiên tập trung Pomodoro',
                      createdAt: now,
                    },
                    ...(workspace.timeEntries ?? []),
                  ],
                  tasks: workspace.tasks.map((t) =>
                    t.id === taskId
                      ? {
                          ...t,
                          actualMinutes: (t.actualMinutes ?? 0) + loggedMin,
                          status: t.status === 'todo' ? 'in_progress' : t.status,
                          updatedAt: now,
                        }
                      : t
                  ),
                });
                flash(`Đã ghi nhận ${loggedMin} phút tập trung vào Timesheet cho "${target.title}"!`);
              }
              setFocusTask(null);
            }}
            onClose={() => setFocusTask(null)}
          />
        )}

        {toastMsg && <div className="banner">{toastMsg}</div>}
        {driveStatus.error && <div className="banner error">Google Cloud: {driveStatus.error}</div>}

        {/* Quick Inbox Capture Bar on Dashboard & Tasks */}
        {(tab === 'dashboard' || tab === 'tasks') && (
          <form className="inbox-bar" onSubmit={handleQuickAddInbox}>
            <Inbox size={18} color="#7c3aed" />
            <input
              value={inboxInput}
              onChange={(e) => setInboxInput(e.target.value)}
              placeholder="Ghi nhanh việc phát sinh vào Hộp thư đến (Enter để lưu ngay, phân loại sau)..."
            />
            <button type="submit" className="btn btn-primary btn-sm">
              + Inbox
            </button>
          </form>
        )}

        {/* Daily Capacity Load Bar */}
        {(tab === 'dashboard' || tab === 'tasks') && (
          <div className={`capacity-card ${isOverloaded ? 'overloaded' : ''}`}>
            <div style={{ flex: 1 }}>
              <div style={{ display: 'flex', justifyContent: 'space-between', fontSize: 13, marginBottom: 6 }}>
                <strong>
                  Quỹ giờ hôm nay: {formatMinutes(todayLoadMinutes)} / {formatMinutes(dailyCap)}
                </strong>
                <span style={{ color: isOverloaded ? '#ef4444' : '#10b981', fontWeight: 600 }}>
                  {isOverloaded
                    ? `⚠ Quá tải ${formatMinutes(todayLoadMinutes - dailyCap)} — nên dời bớt việc!`
                    : `✓ Còn dư ${formatMinutes(dailyCap - todayLoadMinutes)}`}
                </span>
              </div>
              <div className="progress-bar">
                <div
                  className="progress-fill"
                  style={{
                    width: `${Math.min(100, Math.round((todayLoadMinutes / Math.max(1, dailyCap)) * 100))}%`,
                    background: isOverloaded ? '#ef4444' : '#2563eb',
                  }}
                />
              </div>
            </div>
          </div>
        )}

        {tab === 'dashboard' && (
          <>
            <div className="page-header">
              <div>
                <h2>Bảng điều khiển & Thống kê ({today})</h2>
                <p>Toàn cảnh đa dự án, quỹ giờ, hiệu suất Pomodoro và báo cáo tổng kết tuần.</p>
              </div>
              <div style={{ display: 'flex', gap: 10 }}>
                <button className="btn" onClick={() => setShowWeeklyReport(true)}>
                  <FileText size={15} /> Báo cáo tuần (.md)
                </button>
                <button className="btn btn-primary" onClick={() => openTaskEditor(null)}>
                  <Plus size={16} /> Thêm công việc
                </button>
              </div>
            </div>

            <div className="stats-grid">
              <div className="stat-card">
                <div className="stat-label">Tỷ lệ hoàn thành</div>
                <div className="stat-value" style={{ color: '#10b981' }}>{completionPct}%</div>
                <div style={{ fontSize: 12, color: 'var(--muted)' }}>{doneCount}/{activeTasks.length} đầu việc</div>
              </div>
              <div className="stat-card">
                <div className="stat-label">Quá hạn & Đang vướng</div>
                <div className="stat-value" style={{ color: overdueCount + blockedCount > 0 ? '#ef4444' : 'var(--text)' }}>
                  {overdueCount + blockedCount}
                </div>
                <div style={{ fontSize: 12, color: 'var(--muted)' }}>{overdueCount} quá hạn • {blockedCount} vướng</div>
              </div>
              <div className="stat-card">
                <div className="stat-label">Giờ thực tế / Dự kiến</div>
                <div className="stat-value" style={{ color: '#2563eb' }}>{formatMinutes(totalActualMin)}</div>
                <div style={{ fontSize: 12, color: 'var(--muted)' }}>Dự kiến: {formatMinutes(totalEstimatedMin)}</div>
              </div>
              <div className="stat-card">
                <div className="stat-label">Inbox chưa phân loại</div>
                <div className="stat-value" style={{ color: '#7c3aed' }}>{inboxCount}</div>
                <div style={{ fontSize: 12, color: 'var(--muted)' }}>{logDates.length} ngày nhật ký đã ghi</div>
              </div>
            </div>

            <div className="charts-grid">
              <div className="card" style={{ marginBottom: 0 }}>
                <div className="card-header"><h3>Phân bổ trạng thái</h3></div>
                <div style={{ display: 'flex', alignItems: 'center', gap: 20 }}>
                  <DonutChart done={doneCount} inProgress={inProgCount} blocked={blockedCount} todo={todoCount} pct={completionPct} />
                  <div style={{ flex: 1, display: 'flex', flexDirection: 'column', gap: 8, fontSize: 13 }}>
                    <div><span style={{ color: '#10b981' }}>●</span> Hoàn thành: <strong>{doneCount}</strong></div>
                    <div><span style={{ color: '#2563eb' }}>●</span> Đang làm: <strong>{inProgCount}</strong></div>
                    <div><span style={{ color: '#ef4444' }}>●</span> Đang vướng: <strong>{blockedCount}</strong></div>
                    <div><span style={{ color: '#94a3b8' }}>●</span> Chưa làm: <strong>{todoCount}</strong></div>
                  </div>
                </div>
              </div>

              <div className="card" style={{ marginBottom: 0 }}>
                <div className="card-header"><h3>Tiến độ & Thời gian theo dự án</h3></div>
                <div style={{ display: 'flex', flexDirection: 'column', gap: 12 }}>
                  {activeProjects.map((proj) => {
                    const tasks = activeTasks.filter((t) => t.projectId === proj.id);
                    const avg = tasks.length === 0 ? 0 : Math.round(tasks.reduce((s, t) => s + t.progress, 0) / tasks.length);
                    const act = tasks.reduce((s, t) => s + (t.actualMinutes ?? 0), 0);
                    return (
                      <div key={proj.id}>
                        <div style={{ display: 'flex', justifyContent: 'space-between', fontSize: 13, marginBottom: 4 }}>
                          <span>
                            <span style={{ display: 'inline-block', width: 9, height: 9, borderRadius: '50%', background: proj.color, marginRight: 8 }} />
                            <strong>{proj.name}</strong>
                          </span>
                          <span style={{ color: 'var(--muted)' }}>
                            {avg}% • {formatMinutes(act)} thực tế
                          </span>
                        </div>
                        <div className="progress-bar">
                          <div className="progress-fill" style={{ width: `${avg}%`, background: proj.color }} />
                        </div>
                      </div>
                    );
                  })}
                </div>
              </div>
            </div>

            {bottlenecks.length > 0 && (
              <div className="card">
                <div className="card-header"><h3 style={{ color: '#d97706' }}>Cảnh báo điểm nghẽn (Dời lịch nhiều lần)</h3></div>
                <div className="task-list">
                  {bottlenecks.map((t) => (
                    <div key={t.id} style={{ display: 'flex', justifyContent: 'space-between', fontSize: 13, padding: '8px 10px', borderRadius: 8, background: 'var(--row-bg)' }}>
                      <span>{t.title}</span>
                      <strong style={{ color: '#ef4444' }}>Dời {t.rescheduleHistory.length} lần</strong>
                    </div>
                  ))}
                </div>
              </div>
            )}
          </>
        )}

        {tab === 'tasks' && (
          <>
            <div className="page-header">
              <div>
                <h2>Công việc & Quy hoạch đa góc nhìn (ClickUp Views)</h2>
                <p>Chuyển đổi linh hoạt giữa Danh sách, Bảng Kanban, Bảng tính Table, Biểu đồ Gantt, Lịch tháng, Ma trận 4 ô và Lịch tuần.</p>
              </div>
              <div style={{ display: 'flex', gap: 6, flexWrap: 'wrap' }}>
                {([
                  ['list', 'Danh sách'],
                  ['kanban', 'Kanban'],
                  ['table', 'Bảng tính'],
                  ['gantt', 'Gantt'],
                  ['calendar', 'Lịch tháng'],
                  ['eisenhower', 'Ma trận 4 ô'],
                  ['weekly', 'Lịch tuần'],
                ] as const).map(([mode, label]) => (
                  <button
                    key={mode}
                    className={`chip ${taskViewMode === mode ? 'active' : ''}`}
                    onClick={() => setTaskViewMode(mode)}
                  >
                    {label}
                  </button>
                ))}
                <button className="btn btn-primary" onClick={() => openTaskEditor(null)}>
                  <Plus size={15} /> Thêm việc
                </button>
              </div>
            </div>

            <div className="toolbar">
              <input
                className="search-input"
                placeholder="Tìm kiếm công việc, ghi chú, #tag..."
                value={searchQuery}
                onChange={(e) => setSearchQuery(e.target.value)}
              />
              {([
                ['all', `Tất cả (${activeTasks.length})`],
                ['inbox', `Inbox (${inboxCount})`],
                ['today', `Hôm nay (${pendingForReview.length})`],
                ['overdue', `Quá hạn (${overdueCount})`],
                ['blocked', `Vướng (${blockedCount})`],
                ['done', `Xong (${doneCount})`],
              ] as const).map(([key, label]) => (
                <button key={key} className={`chip ${statusFilter === key ? 'active' : ''}`} onClick={() => setStatusFilter(key)}>
                  {label}
                </button>
              ))}
            </div>

            <div className="toolbar">
              <button className={`chip ${selectedProjectFilter === 'all' ? 'active' : ''}`} onClick={() => setSelectedProjectFilter('all')}>
                Mọi dự án
              </button>
              {activeProjects.map((p) => (
                <button key={p.id} className={`chip ${selectedProjectFilter === p.id ? 'active' : ''}`} onClick={() => setSelectedProjectFilter(p.id)}>
                  <span style={{ display: 'inline-block', width: 8, height: 8, borderRadius: '50%', background: p.color, marginRight: 6 }} />
                  {p.name}
                </button>
              ))}
              {allTags.length > 0 && (
                <>
                  <span style={{ color: 'var(--muted)', fontSize: 12 }}>| Thẻ:</span>
                  <button className={`chip ${selectedTagFilter === 'all' ? 'active' : ''}`} onClick={() => setSelectedTagFilter('all')}>
                    Tất cả
                  </button>
                  {allTags.map((tg) => (
                    <button key={tg} className={`chip ${selectedTagFilter === tg ? 'active' : ''}`} onClick={() => setSelectedTagFilter(tg)}>
                      {tg}
                    </button>
                  ))}
                </>
              )}
            </div>

            {taskViewMode === 'list' && (
              <div className="card">
                <div className="task-list">
                  {filteredTasks.length === 0 ? (
                    <p style={{ color: 'var(--muted)' }}>Không có công việc nào khớp bộ lọc.</p>
                  ) : (
                    filteredTasks.map(renderTaskRow)
                  )}
                </div>
              </div>
            )}

            {taskViewMode === 'kanban' && (
              <KanbanBoardView
                tasks={filteredTasks}
                projectMap={projectMap}
                onMoveStatus={(id, status) => handleUpdateTask(id, { status })}
                onEditTask={openTaskEditor}
                onStartFocus={setFocusTask}
              />
            )}

            {taskViewMode === 'table' && (
              <TableView
                tasks={filteredTasks}
                allTasks={activeTasks}
                projectMap={projectMap}
                customFields={workspace.customFields ?? []}
                onUpdateTask={handleUpdateTask}
                onEditTask={openTaskEditor}
              />
            )}

            {taskViewMode === 'gantt' && (
              <GanttView
                today={today}
                tasks={filteredTasks}
                allTasks={activeTasks}
                projectMap={projectMap}
                onEditTask={openTaskEditor}
              />
            )}

            {taskViewMode === 'calendar' && (
              <CalendarMonthView
                today={today}
                tasks={filteredTasks}
                projectMap={projectMap}
                onEditTask={openTaskEditor}
              />
            )}

            {taskViewMode === 'eisenhower' && (
              <EisenhowerMatrixView
                tasks={filteredTasks}
                projectMap={projectMap}
                onEditTask={openTaskEditor}
                onToggleDone={(t) => handleUpdateTask(t.id, { status: 'done', progress: 100 })}
              />
            )}

            {taskViewMode === 'weekly' && (
              <WeeklyPlannerView
                today={today}
                tasks={filteredTasks}
                projectMap={projectMap}
                dailyCapacityMinutes={dailyCap}
                onEditTask={openTaskEditor}
              />
            )}
          </>
        )}

        {tab === 'goals' && (
          <GoalsOkrsView workspace={workspace} onSaveWorkspace={persistWorkspace} onFlash={flash} />
        )}

        {tab === 'docs' && (
          <DocsWikiView workspace={workspace} onSaveWorkspace={persistWorkspace} onFlash={flash} />
        )}

        {tab === 'sprints' && (
          <SprintsView
            today={today}
            workspace={workspace}
            projectMap={projectMap}
            onSaveWorkspace={persistWorkspace}
            onEditTask={openTaskEditor}
            onFlash={flash}
          />
        )}

        {tab === 'hub' && (
          <ClickUpAutomationHub
            today={today}
            workspace={workspace}
            onSaveWorkspace={persistWorkspace}
            onFlash={flash}
          />
        )}

        {tab === 'mindmap' && (
          <MindMapWhiteboardView
            today={today}
            workspace={workspace}
            onSaveWorkspace={persistWorkspace}
            onEditTask={openTaskEditor}
            onFlash={flash}
          />
        )}

        {tab === 'gcal' && (
          <GoogleCalendarSyncView
            today={today}
            workspace={workspace}
            onSaveWorkspace={persistWorkspace}
            onFlash={flash}
          />
        )}

        {tab === 'ai' && (
          <WorkHubAiAssistantView
            today={today}
            workspace={workspace}
            onSaveWorkspace={persistWorkspace}
            onFlash={flash}
          />
        )}

        {tab === 'team' && (
          <TeamCollaborationView
            workspace={workspace}
            onSaveWorkspace={persistWorkspace}
            onFlash={flash}
          />
        )}

        {tab === 'projects' && (
          <>
            <div className="page-header">
              <div>
                <h2>Quản trị dự án, Cột mốc & Biên bản họp</h2>
                <p>Theo dõi tiến độ, quản lý cột mốc bàn giao (Milestones) và lưu biên bản họp theo từng dự án.</p>
              </div>
              <button className="btn btn-primary" onClick={() => openProjectEditor(null)}>
                <Plus size={16} /> Tạo dự án mới
              </button>
            </div>

            <div className="projects-grid">
              {activeProjects.map((proj) => {
                const tasks = activeTasks.filter((t) => t.projectId === proj.id);
                const done = tasks.filter((t) => t.status === 'done').length;
                const avg = tasks.length === 0 ? 0 : Math.round(tasks.reduce((s, t) => s + t.progress, 0) / tasks.length);
                const msCount = (proj.milestones ?? []).length;
                const mnCount = (proj.meetingNotes ?? []).length;
                return (
                  <div key={proj.id} className="project-card">
                    <div style={{ display: 'flex', alignItems: 'center', gap: 8 }}>
                      <span style={{ width: 12, height: 12, borderRadius: '50%', background: proj.color }} />
                      <strong style={{ flex: 1 }}>{proj.name}</strong>
                      <span className="tag">{PROJ_STATUS_LABELS[proj.status]}</span>
                    </div>
                    <div style={{ fontSize: 12.5, color: 'var(--muted)' }}>{proj.description || 'Chưa có mô tả'}</div>
                    <div style={{ display: 'flex', gap: 6, flexWrap: 'wrap' }}>
                      <span className="tag">🚩 {msCount} cột mốc</span>
                      <span className="tag">📝 {mnCount} biên bản họp</span>
                    </div>
                    <div className="progress-bar">
                      <div className="progress-fill" style={{ width: `${avg}%`, background: proj.color }} />
                    </div>
                    <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', fontSize: 12 }}>
                      <span style={{ color: 'var(--muted)' }}>{done}/{tasks.length} xong ({avg}%)</span>
                      <div style={{ display: 'flex', gap: 6 }}>
                        <button className="btn btn-sm btn-primary" onClick={() => setDetailProject(proj)}>
                          Mốc & Họp
                        </button>
                        <button className="btn btn-sm" onClick={() => { setSelectedProjectFilter(proj.id); setStatusFilter('all'); setTab('tasks'); }}>
                          Việc
                        </button>
                        <button className="btn btn-sm" onClick={() => openProjectEditor(proj)}>
                          <Edit3 size={12} />
                        </button>
                        {proj.id !== 'personal' && (
                          <button
                            className="btn btn-danger btn-sm"
                            onClick={() =>
                              persistWorkspace({
                                ...workspace,
                                projects: workspace.projects.map((p) =>
                                  p.id === proj.id ? { ...p, deleted: true, updatedAt: new Date().toISOString() } : p
                                ),
                              })
                            }
                          >
                            <Trash2 size={12} />
                          </button>
                        )}
                      </div>
                    </div>
                  </div>
                );
              })}
            </div>
          </>
        )}

        {tab === 'review' && (
          <>
            <div className="page-header">
              <div>
                <h2>Chốt ngày & Cập nhật thực trạng ({today})</h2>
                <p>Rà soát việc chưa xong, dời lịch hợp lý và tổng hợp nhật ký cuối ngày.</p>
              </div>
              <button className="btn btn-primary" onClick={handleAutoFillLogFromToday}>
                Tổng hợp tự động vào nhật ký
              </button>
            </div>
            <div className="card">
              <div className="card-header"><h3>1. Việc chưa hoàn thành ({pendingForReview.length})</h3></div>
              <div className="task-list">
                {pendingForReview.length === 0 ? (
                  <p style={{ color: '#10b981' }}>Tuyệt vời! Bạn đã xử lý xong toàn bộ đầu việc dự kiến hôm nay.</p>
                ) : (
                  pendingForReview.map(renderTaskRow)
                )}
              </div>
            </div>
            <div className="card">
              <div className="card-header">
                <h3>2. Ghi nhật ký hôm nay ({today}.md)</h3>
                <button className="btn btn-success" onClick={handleSaveDailyLog}>Lưu nhật ký</button>
              </div>
              <div className="field"><label>Nội dung đã thực hiện</label><textarea value={logDraft.doneSection} onChange={(e) => setLogDraft({ ...logDraft, doneSection: e.target.value })} /></div>
              <div className="field"><label>Thực trạng & Vướng mắc</label><textarea value={logDraft.statusSection} onChange={(e) => setLogDraft({ ...logDraft, statusSection: e.target.value })} /></div>
              <div className="field"><label>Kế hoạch & Lịch ngày mai</label><textarea value={logDraft.planSection} onChange={(e) => setLogDraft({ ...logDraft, planSection: e.target.value })} /></div>
            </div>
          </>
        )}

        {tab === 'logs' && (
          <>
            <div className="page-header">
              <div>
                <h2>Nhật ký công việc hàng ngày</h2>
                <p>Lưu trữ & đồng bộ theo từng ngày lên Cloud Firestore.</p>
              </div>
              <button className="btn btn-success" onClick={handleSaveDailyLog}>Lưu file {activeLogDate}.md</button>
            </div>
            <div className="logs-split">
              <div className="card">
                <div className="field">
                  <label>Chọn ngày</label>
                  <input type="date" value={activeLogDate} onChange={(e) => setActiveLogDate(e.target.value)} />
                </div>
                <div className="date-list">
                  {Array.from(new Set([today, ...logDates])).map((d) => (
                    <button key={d} className={`nav-btn ${activeLogDate === d ? 'active' : ''}`} onClick={() => setActiveLogDate(d)}>
                      {d}
                    </button>
                  ))}
                </div>
              </div>
              <div className="card">
                <div className="field"><label>Nội dung đã thực hiện</label><textarea value={logDraft.doneSection} onChange={(e) => setLogDraft({ ...logDraft, doneSection: e.target.value })} /></div>
                <div className="field"><label>Thực trạng & Vướng mắc</label><textarea value={logDraft.statusSection} onChange={(e) => setLogDraft({ ...logDraft, statusSection: e.target.value })} /></div>
                <div className="field"><label>Kế hoạch & Lịch ngày mai</label><textarea value={logDraft.planSection} onChange={(e) => setLogDraft({ ...logDraft, planSection: e.target.value })} /></div>
              </div>
            </div>
          </>
        )}

        {tab === 'settings' && (
          <>
            <div className="page-header">
              <div>
                <h2>Thiết lập, Quỹ giờ, Thông báo & Google Cloud</h2>
                <p>Cấu hình nghi thức sáng/tối, quỹ giờ làm việc, Pomodoro và đồng bộ 1 chạm Google Cloud.</p>
              </div>
            </div>

            <div className="card">
              <div className="card-header">
                <h3><Bell size={16} style={{ verticalAlign: 'middle', marginRight: 6 }} />Lịch thông báo, Quỹ giờ & Pomodoro</h3>
                <button className="btn btn-warning btn-sm" onClick={async () => { await window.workhub.testNotification(); flash('Đã gửi thông báo thử nghiệm lên Windows!'); }}>
                  Gửi thử thông báo ngay
                </button>
              </div>
              <div className="form-grid">
                <div className="field">
                  <label>Giờ nhắc lên kế hoạch sáng</label>
                  <input
                    type="time"
                    value={workspace.settings.morningPlanTime ?? '08:30'}
                    onChange={(e) =>
                      persistWorkspace({
                        ...workspace,
                        settings: { ...workspace.settings, morningPlanTime: e.target.value, updatedAt: new Date().toISOString() },
                      })
                    }
                  />
                </div>
                <div className="field">
                  <label>Giờ nhắc chốt ngày & ghi nhật ký tối</label>
                  <input
                    type="time"
                    value={workspace.settings.dailyReviewTime}
                    onChange={(e) =>
                      persistWorkspace({
                        ...workspace,
                        settings: { ...workspace.settings, dailyReviewTime: e.target.value, updatedAt: new Date().toISOString() },
                      })
                    }
                  />
                </div>
                <div className="field">
                  <label>Quỹ giờ làm việc mỗi ngày (phút, 480 = 8h)</label>
                  <input
                    type="number"
                    min={60}
                    max={960}
                    step={30}
                    value={dailyCap}
                    onChange={(e) =>
                      persistWorkspace({
                        ...workspace,
                        settings: { ...workspace.settings, dailyCapacityMinutes: Math.max(60, Number(e.target.value) || 480), updatedAt: new Date().toISOString() },
                      })
                    }
                  />
                </div>
                <div className="field">
                  <label>Thời lượng 1 phiên Pomodoro (phút)</label>
                  <input
                    type="number"
                    min={5}
                    max={90}
                    value={pomodoroMin}
                    onChange={(e) =>
                      persistWorkspace({
                        ...workspace,
                        settings: { ...workspace.settings, pomodoroMinutes: Math.max(5, Number(e.target.value) || 25), updatedAt: new Date().toISOString() },
                      })
                    }
                  />
                </div>
              </div>
              <label style={{ display: 'flex', alignItems: 'center', gap: 8, marginTop: 8, fontSize: 13 }}>
                <input
                  type="checkbox"
                  checked={workspace.settings.dailyReviewEnabled}
                  onChange={(e) =>
                    persistWorkspace({
                      ...workspace,
                      settings: { ...workspace.settings, dailyReviewEnabled: e.target.checked, updatedAt: new Date().toISOString() },
                    })
                  }
                />
                Bật thông báo nhắc sáng & chốt ngày cuối buổi trên Windows và Android
              </label>
              <label style={{ display: 'flex', alignItems: 'center', gap: 8, marginTop: 10, fontSize: 13 }}>
                <input
                  type="checkbox"
                  checked={autoStart}
                  onChange={async (e) => {
                    const next = await window.workhub.setAutoStart(e.target.checked);
                    setAutoStart(next);
                  }}
                />
                Tự động khởi chạy ngầm cùng Windows
              </label>
            </div>

            <div className="card">
              <div className="card-header">
                <h3><Cloud size={16} style={{ verticalAlign: 'middle', marginRight: 6 }} />Kết nối Google Cloud (Firebase Auth + Firestore • 1 chạm)</h3>
                {driveStatus.connected && (
                  <button className="btn btn-danger btn-sm" onClick={async () => { const s = await window.workhub.signOutDrive(); setDriveStatus(s); flash('Đã ngắt kết nối Google Cloud.'); }}>
                    Ngắt kết nối
                  </button>
                )}
              </div>
              {driveStatus.connected ? (
                <p style={{ fontSize: 13.5, color: '#10b981' }}>
                  Đang đồng bộ với tài khoản <strong>{driveStatus.accountEmail}</strong> (CSDL <code>workhub-db</code>).
                  {driveStatus.lastSyncedAt && <> Lần đồng bộ gần nhất: {new Date(driveStatus.lastSyncedAt).toLocaleString('vi-VN')}</>}
                </p>
              ) : (
                <form onSubmit={handleConnectCloud}>
                  <p style={{ fontSize: 13, color: 'var(--muted)' }}>
                    Đăng nhập 1 chạm bằng tài khoản Google — tự động đồng bộ hai chiều giữa Windows và Android qua Google Cloud Firestore (miễn phí Starter Tier).
                  </p>
                  <button className="btn btn-primary" type="submit" disabled={authBusy}>
                    {authBusy ? 'Đang mở trình duyệt đăng nhập...' : 'Đăng nhập Google (Google Cloud)'}
                  </button>
                </form>
              )}
            </div>

            <div className="card">
              <div className="card-header"><h3>Sao lưu & Nhập tệp thủ công (JSON)</h3></div>
              <div style={{ display: 'flex', gap: 10, flexWrap: 'wrap' }}>
                <button className="btn" onClick={handleExportJsonFile}><Download size={15} /> Xuất workspace.json</button>
                <label className="btn" style={{ cursor: 'pointer' }}>
                  <Upload size={15} /> Nhập workspace.json
                  <input type="file" accept=".json,application/json" style={{ display: 'none' }} onChange={handleImportJsonFile} />
                </label>
              </div>
            </div>
          </>
        )}
      </main>

      {showWeeklyReport && (
        <WeeklyReviewModal
          today={today}
          projects={activeProjects}
          tasks={activeTasks}
          onClose={() => setShowWeeklyReport(false)}
          onFlash={flash}
        />
      )}

      {detailProject && (
        <ProjectDetailModal
          project={detailProject}
          today={today}
          onSaveProject={async (updated) => {
            await persistWorkspace({
              ...workspace,
              projects: workspace.projects.map((p) => (p.id === updated.id ? updated : p)),
            });
            setDetailProject(updated);
            flash('Đã lưu cột mốc / biên bản họp.');
          }}
          onClose={() => setDetailProject(null)}
        />
      )}

      {showTaskModal && (
        <div className="modal-backdrop" onClick={() => setShowTaskModal(false)}>
          <div className="modal" style={{ width: 620 }} onClick={(e) => e.stopPropagation()}>
            <h3 style={{ marginTop: 0 }}>{editingTask ? 'Chi tiết & Sửa công việc' : 'Thêm công việc mới'}</h3>
            <form onSubmit={handleSaveTaskModal}>
              <div className="field">
                <label>Tên công việc</label>
                <input required value={taskTitle} onChange={(e) => setTaskTitle(e.target.value)} />
              </div>
              <div className="form-grid">
                <div className="field">
                  <label>Dự án / Cá nhân</label>
                  <select value={taskProjectId} onChange={(e) => setTaskProjectId(e.target.value)}>
                    {activeProjects.map((p) => <option key={p.id} value={p.id}>{p.name}</option>)}
                  </select>
                </div>
                <div className="field">
                  <label>Ưu tiên</label>
                  <select value={taskPriority} onChange={(e) => setTaskPriority(e.target.value as TaskPriority)}>
                    <option value="urgent">Khẩn cấp</option>
                    <option value="high">Cao</option>
                    <option value="medium">Trung bình</option>
                    <option value="low">Thấp</option>
                  </select>
                </div>
                <div className="field">
                  <label>Trạng thái</label>
                  <select value={taskStatus} onChange={(e) => setTaskStatus(e.target.value as TaskStatus)}>
                    <option value="todo">Chưa làm</option>
                    <option value="in_progress">Đang làm</option>
                    <option value="blocked">Đang vướng</option>
                    <option value="done">Hoàn thành</option>
                  </select>
                </div>
                <div className="field">
                  <label>Ma trận Eisenhower</label>
                  <select value={taskEisenhower} onChange={(e) => setTaskEisenhower(e.target.value as EisenhowerQuadrant)}>
                    <option value="do_now">1. Làm ngay (Quan trọng & Gấp)</option>
                    <option value="schedule">2. Lên lịch (Quan trọng)</option>
                    <option value="delegate">3. Phối hợp / Ủy quyền (Gấp)</option>
                    <option value="eliminate">4. Để sau</option>
                  </select>
                </div>
                <div className="field">
                  <label>Ngày bắt đầu (Gantt)</label>
                  <input type="date" value={taskStartDate} onChange={(e) => setTaskStartDate(e.target.value)} />
                </div>
                <div className="field">
                  <label>Ngày làm</label>
                  <input type="date" value={taskScheduledDate} onChange={(e) => setTaskScheduledDate(e.target.value)} />
                </div>
                <div className="field">
                  <label>Hạn chót</label>
                  <input type="date" value={taskDueDate} onChange={(e) => setTaskDueDate(e.target.value)} />
                </div>
                <div className="field">
                  <label>List / Nhóm việc trong dự án</label>
                  <input value={taskListName} onChange={(e) => setTaskListName(e.target.value)} placeholder="VD: Backlog, Đang triển khai..." />
                </div>
                <div className="field">
                  <label>Sprint Agile</label>
                  <select value={taskSprintId} onChange={(e) => setTaskSprintId(e.target.value)}>
                    <option value="">Không thuộc Sprint</option>
                    {(workspace.sprints ?? []).filter((s) => !s.deleted).map((s) => (
                      <option key={s.id} value={s.id}>{s.name}</option>
                    ))}
                  </select>
                </div>
                <div className="field">
                  <label>Story Points</label>
                  <input type="number" min={0} step={1} value={taskStoryPoints} onChange={(e) => setTaskStoryPoints(Number(e.target.value) || 0)} />
                </div>
                <div className="field">
                  <label>Người phụ trách (Assignee)</label>
                  <select value={taskAssigneeEmail} onChange={(e) => setTaskAssigneeEmail(e.target.value)}>
                    <option value="">Chính tôi (Cá nhân)</option>
                    {(workspace.teamMembers ?? []).filter((m) => !m.deleted).map((m) => (
                      <option key={m.id} value={m.email}>{m.name} ({m.email})</option>
                    ))}
                  </select>
                </div>
                <div className="field">
                  <label>Thời lượng dự kiến (phút)</label>
                  <input type="number" min={5} step={15} value={taskEstimatedMin} onChange={(e) => setTaskEstimatedMin(Number(e.target.value) || 30)} />
                </div>
                <div className="field">
                  <label>Khung giờ (Time Block)</label>
                  <input type="time" value={taskTimeBlock} onChange={(e) => setTaskTimeBlock(e.target.value)} />
                </div>
                <div className="field">
                  <label>Nhắc việc riêng (Ngày & Giờ)</label>
                  <input type="datetime-local" value={taskReminderAt} onChange={(e) => setTaskReminderAt(e.target.value)} />
                </div>
                <div className="field">
                  <label>Lặp lại định kỳ</label>
                  <select value={taskRecurrence} onChange={(e) => setTaskRecurrence(e.target.value as RecurrenceType)}>
                    <option value="none">Không lặp</option>
                    <option value="daily">Hàng ngày</option>
                    <option value="weekly">Hàng tuần</option>
                    <option value="monthly">Hàng tháng</option>
                  </select>
                </div>
              </div>

              {(workspace.customFields ?? []).filter((f) => !f.deleted).length > 0 && (
                <div className="field">
                  <label>Trường tùy chỉnh (Custom Fields)</label>
                  <div className="form-grid">
                    {(workspace.customFields ?? []).filter((f) => !f.deleted).map((cf) => (
                      <div key={cf.id} className="field" style={{ marginBottom: 4 }}>
                        <label>{cf.name}</label>
                        {cf.type === 'dropdown' && cf.options ? (
                          <select
                            value={taskCustomFields[cf.id] ?? ''}
                            onChange={(e) => setTaskCustomFields((prev) => ({ ...prev, [cf.id]: e.target.value }))}
                          >
                            <option value="">-- Chọn --</option>
                            {cf.options.map((opt) => <option key={opt} value={opt}>{opt}</option>)}
                          </select>
                        ) : cf.type === 'checkbox' ? (
                          <label style={{ display: 'flex', alignItems: 'center', gap: 6 }}>
                            <input
                              type="checkbox"
                              checked={taskCustomFields[cf.id] === 'true'}
                              onChange={(e) => setTaskCustomFields((prev) => ({ ...prev, [cf.id]: e.target.checked ? 'true' : 'false' }))}
                            />
                            Có
                          </label>
                        ) : (
                          <input
                            type={cf.type === 'number' || cf.type === 'currency' ? 'number' : 'text'}
                            value={taskCustomFields[cf.id] ?? ''}
                            onChange={(e) => setTaskCustomFields((prev) => ({ ...prev, [cf.id]: e.target.value }))}
                          />
                        )}
                      </div>
                    ))}
                  </div>
                </div>
              )}

              <div className="field">
                <label>Phụ thuộc — Đang bị chặn bởi công việc ({taskBlockedBy.length})</label>
                <div style={{ display: 'flex', gap: 6, flexWrap: 'wrap', marginBottom: 4 }}>
                  {taskBlockedBy.map((bid) => {
                    const bt = activeTasks.find((x) => x.id === bid);
                    return (
                      <span key={bid} className="tag" style={{ color: '#ef4444' }}>
                        🔒 {bt?.title ?? bid}
                        <button type="button" style={{ border: 'none', background: 'none', cursor: 'pointer', color: 'inherit' }} onClick={() => setTaskBlockedBy((p) => p.filter((x) => x !== bid))}>×</button>
                      </span>
                    );
                  })}
                </div>
                <select
                  value=""
                  onChange={(e) => {
                    const v = e.target.value;
                    if (v && !taskBlockedBy.includes(v)) setTaskBlockedBy((p) => [...p, v]);
                  }}
                >
                  <option value="">+ Thêm việc tiền đề đang chặn...</option>
                  {activeTasks
                    .filter((t) => t.id !== editingTask?.id && !taskBlockedBy.includes(t.id))
                    .map((t) => (
                      <option key={t.id} value={t.id}>{t.title}</option>
                    ))}
                </select>
              </div>

              <div className="field">
                <label>Thẻ ngữ cảnh (cách nhau bằng dấu phẩy, ví dụ: #chờ-khách, #họp)</label>
                <input value={taskTagsText} onChange={(e) => setTaskTagsText(e.target.value)} placeholder="#chờ-khách, #họp, #gấp" />
              </div>
              <div className="field">
                <label>Liên kết tài liệu / Google Drive / Jira (mỗi dòng 1 link https://...)</label>
                <textarea value={taskLinksText} onChange={(e) => setTaskLinksText(e.target.value)} style={{ minHeight: 58 }} placeholder="https://docs.google.com/..." />
              </div>
              <div className="field">
                <label>Ghi chú chi tiết</label>
                <textarea value={taskNotes} onChange={(e) => setTaskNotes(e.target.value)} />
              </div>
              <div className="field">
                <label>Checklist con ({taskSubtasks.filter((s) => s.done).length}/{taskSubtasks.length})</label>
                {taskSubtasks.map((s) => (
                  <div key={s.id} style={{ display: 'flex', alignItems: 'center', gap: 8 }}>
                    <input type="checkbox" checked={s.done} onChange={(e) => setTaskSubtasks((prev) => prev.map((x) => (x.id === s.id ? { ...x, done: e.target.checked } : x)))} />
                    <span style={{ flex: 1, fontSize: 13 }}>{s.title}</span>
                    <button type="button" className="btn btn-sm btn-danger" onClick={() => setTaskSubtasks((prev) => prev.filter((x) => x.id !== s.id))}>×</button>
                  </div>
                ))}
                <div style={{ display: 'flex', gap: 8 }}>
                  <input value={newSubtaskTitle} onChange={(e) => setNewSubtaskTitle(e.target.value)} placeholder="Thêm mục checklist..." style={{ flex: 1 }} />
                  <button type="button" className="btn btn-sm" onClick={() => { if (!newSubtaskTitle.trim()) return; setTaskSubtasks((prev) => [...prev, { id: `sub-${Date.now()}`, title: newSubtaskTitle.trim(), done: false }]); setNewSubtaskTitle(''); }}>+ Thêm</button>
                </div>
              </div>

              <div className="field">
                <label>Bình luận & Nhật ký hoạt động ({taskComments.length})</label>
                {taskComments.map((c) => (
                  <div key={c.id} style={{ fontSize: 12.5, padding: '6px 8px', borderRadius: 6, background: 'var(--row-bg)', marginBottom: 4 }}>
                    <strong>{c.author}</strong> <span style={{ color: 'var(--muted)', fontSize: 11 }}>• {new Date(c.createdAt).toLocaleString('vi-VN')}</span>
                    <div>{c.text}</div>
                  </div>
                ))}
                <div style={{ display: 'flex', gap: 8 }}>
                  <input value={newCommentText} onChange={(e) => setNewCommentText(e.target.value)} placeholder="Thêm bình luận / ghi nhận trao đổi..." style={{ flex: 1 }} />
                  <button
                    type="button"
                    className="btn btn-sm"
                    onClick={() => {
                      if (!newCommentText.trim()) return;
                      setTaskComments((p) => [
                        ...p,
                        { id: `cmt-${Date.now()}`, text: newCommentText.trim(), author: 'Tôi', createdAt: new Date().toISOString() },
                      ]);
                      setNewCommentText('');
                    }}
                  >
                    + Gửi
                  </button>
                </div>
              </div>

              <div className="modal-actions">
                <button type="button" className="btn" onClick={() => setShowTaskModal(false)}>Hủy</button>
                <button type="submit" className="btn btn-primary">Lưu công việc</button>
              </div>
            </form>
          </div>
        </div>
      )}

      {showProjectModal && (
        <div className="modal-backdrop" onClick={() => setShowProjectModal(false)}>
          <div className="modal" onClick={(e) => e.stopPropagation()}>
            <h3 style={{ marginTop: 0 }}>{editingProject ? 'Sửa dự án' : 'Tạo dự án / Nhóm việc mới'}</h3>
            <form onSubmit={handleSaveProjectModal}>
              <div className="field"><label>Tên dự án</label><input required value={projName} onChange={(e) => setProjName(e.target.value)} /></div>
              <div className="form-grid">
                <div className="field">
                  <label>Không gian (Space)</label>
                  <select value={projSpaceId} onChange={(e) => setProjSpaceId(e.target.value)}>
                    <option value="">Không gắn Space</option>
                    {(workspace.spaces ?? []).filter((s) => !s.deleted).map((s) => (
                      <option key={s.id} value={s.id}>{s.icon} {s.name}</option>
                    ))}
                  </select>
                </div>
                <div className="field">
                  <label>Phân loại</label>
                  <select value={projCategory} onChange={(e) => setProjCategory(e.target.value as ProjectCategory)}>
                    <option value="project">Dự án công việc</option>
                    <option value="personal">Nhóm việc cá nhân</option>
                  </select>
                </div>
                <div className="field">
                  <label>Trạng thái</label>
                  <select value={projStatus} onChange={(e) => setProjStatus(e.target.value as ProjectStatus)}>
                    <option value="active">Đang chạy</option>
                    <option value="on_hold">Tạm dừng</option>
                    <option value="completed">Hoàn thành</option>
                    <option value="archived">Lưu trữ</option>
                  </select>
                </div>
                <div className="field">
                  <label>Màu nhận diện</label>
                  <input type="color" value={projColor} onChange={(e) => setProjColor(e.target.value)} style={{ height: 38, padding: 2 }} />
                </div>
              </div>
              <div className="field"><label>Mô tả ngắn</label><textarea value={projDesc} onChange={(e) => setProjDesc(e.target.value)} /></div>
              <div className="modal-actions">
                <button type="button" className="btn" onClick={() => setShowProjectModal(false)}>Hủy</button>
                <button type="submit" className="btn btn-primary">Lưu dự án</button>
              </div>
            </form>
          </div>
        </div>
      )}

      {rescheduleTask && (
        <div className="modal-backdrop" onClick={() => setRescheduleTask(null)}>
          <div className="modal" onClick={(e) => e.stopPropagation()}>
            <h3 style={{ marginTop: 0 }}>Lên lịch lại công việc</h3>
            <p style={{ fontSize: 13, color: 'var(--muted)' }}><strong>{rescheduleTask.title}</strong></p>
            <div style={{ display: 'flex', gap: 8, marginBottom: 12 }}>
              <button className="btn btn-sm" onClick={() => setRescheduleDate(addDays(today, 1))}>Ngày mai</button>
              <button className="btn btn-sm" onClick={() => setRescheduleDate(addDays(today, 3))}>+3 ngày</button>
              <button className="btn btn-sm" onClick={() => setRescheduleDate(addDays(today, 7))}>Tuần sau</button>
            </div>
            <div className="field"><label>Ngày mới</label><input type="date" value={rescheduleDate} onChange={(e) => setRescheduleDate(e.target.value)} /></div>
            <div className="field"><label>Lý do dời lịch</label><input value={rescheduleReason} onChange={(e) => setRescheduleReason(e.target.value)} placeholder="Ví dụ: Phát sinh việc ưu tiên cao hơn..." /></div>
            <div className="modal-actions">
              <button className="btn" onClick={() => setRescheduleTask(null)}>Hủy</button>
              <button className="btn btn-primary" onClick={handleConfirmReschedule}>Xác nhận dời lịch</button>
            </div>
          </div>
        </div>
      )}
    </div>
  );
}
