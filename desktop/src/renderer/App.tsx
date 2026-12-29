import React, { useEffect, useMemo, useState } from 'react';
import {
  BarChart3,
  Bell,
  BookOpen,
  CalendarClock,
  CheckCircle2,
  ClipboardCheck,
  Cloud,
  Download,
  Edit3,
  FolderKanban,
  Moon,
  Plus,
  RefreshCw,
  Settings,
  Sun,
  Trash2,
  Upload,
} from 'lucide-react';
import {
  DailyLog,
  DriveSyncStatus,
  Project,
  ProjectCategory,
  ProjectStatus,
  SubtaskItem,
  TaskItem,
  TaskPriority,
  TaskStatus,
  WorkspaceData,
} from '../shared/types';

type TabKey = 'dashboard' | 'tasks' | 'projects' | 'review' | 'logs' | 'settings';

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
  const [workspace, setWorkspace] = useState<WorkspaceData | null>(null);
  const [driveStatus, setDriveStatus] = useState<DriveSyncStatus>({
    connected: false,
    syncing: false,
    folderName: 'WorkHub',
  });
  const [autoStart, setAutoStart] = useState(false);

  // OAuth form
  const [clientId, setClientId] = useState('');
  const [clientSecret, setClientSecret] = useState('');
  const [authBusy, setAuthBusy] = useState(false);
  const [toastMsg, setToastMsg] = useState<string | null>(null);

  // Search & filters
  const [searchQuery, setSearchQuery] = useState('');
  const [statusFilter, setStatusFilter] = useState<'all' | 'today' | 'overdue' | 'blocked' | 'done'>('all');
  const [selectedProjectFilter, setSelectedProjectFilter] = useState<string>('all');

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
  const [taskNotes, setTaskNotes] = useState('');
  const [taskSubtasks, setTaskSubtasks] = useState<SubtaskItem[]>([]);
  const [newSubtaskTitle, setNewSubtaskTitle] = useState('');

  // Project editor fields
  const [projName, setProjName] = useState('');
  const [projDesc, setProjDesc] = useState('');
  const [projColor, setProjColor] = useState('#2563EB');
  const [projCategory, setProjCategory] = useState<ProjectCategory>('project');
  const [projStatus, setProjStatus] = useState<ProjectStatus>('active');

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
      const [ws, status, oauth, dates, auto] = await Promise.all([
        window.workhub.getWorkspace(),
        window.workhub.getDriveStatus(),
        window.workhub.getOAuthConfig(),
        window.workhub.listDailyLogDates(),
        window.workhub.getAutoStart(),
      ]);
      setWorkspace(ws);
      setDriveStatus(status);
      if (oauth) {
        setClientId(oauth.clientId);
        setClientSecret(oauth.clientSecret);
      }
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

  const pendingForReview = useMemo(
    () =>
      activeTasks.filter(
        (t) => t.status !== 'done' && (!t.scheduledDate || t.scheduledDate <= today)
      ),
    [activeTasks, today]
  );

  const filteredTasks = useMemo(() => {
    const q = searchQuery.trim().toLowerCase();
    return activeTasks
      .filter((t) => {
        const matchQ =
          !q || t.title.toLowerCase().includes(q) || t.notes.toLowerCase().includes(q);
        const matchProj =
          selectedProjectFilter === 'all' || t.projectId === selectedProjectFilter;
        const matchStatus =
          statusFilter === 'all'
            ? true
            : statusFilter === 'today'
            ? t.status !== 'done' && (!t.scheduledDate || t.scheduledDate <= today)
            : statusFilter === 'overdue'
            ? t.status !== 'done' && Boolean(t.scheduledDate && t.scheduledDate < today)
            : statusFilter === 'blocked'
            ? t.status === 'blocked'
            : t.status === 'done';
        return matchQ && matchProj && matchStatus;
      })
      .sort((a, b) => Number(a.status === 'done') - Number(b.status === 'done'));
  }, [activeTasks, searchQuery, selectedProjectFilter, statusFilter, today]);

  const persistWorkspace = async (next: WorkspaceData) => {
    setWorkspace(next);
    const saved = await window.workhub.saveWorkspace(next);
    setWorkspace(saved);
  };

  const openTaskEditor = (task: TaskItem | null) => {
    setEditingTask(task);
    setTaskTitle(task?.title ?? '');
    setTaskProjectId(task?.projectId ?? activeProjects[0]?.id ?? 'personal');
    setTaskPriority(task?.priority ?? 'medium');
    setTaskStatus(task?.status ?? 'todo');
    setTaskScheduledDate(task?.scheduledDate ?? today);
    setTaskDueDate(task?.dueDate ?? '');
    setTaskNotes(task?.notes ?? '');
    setTaskSubtasks(task?.subtasks ?? []);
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
    setShowProjectModal(true);
  };

  const handleUpdateTask = async (id: string, patch: Partial<TaskItem>) => {
    if (!workspace) return;
    const now = new Date().toISOString();
    await persistWorkspace({
      ...workspace,
      updatedAt: now,
      tasks: workspace.tasks.map((t) =>
        t.id === id
          ? {
              ...t,
              ...patch,
              progress:
                patch.status === 'done'
                  ? 100
                  : patch.progress !== undefined
                  ? patch.progress
                  : t.progress,
              updatedAt: now,
            }
          : t
      ),
    });
  };

  const handleSaveTaskModal = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!workspace || !taskTitle.trim()) return;
    const now = new Date().toISOString();
    const computedProgress =
      taskStatus === 'done'
        ? 100
        : taskSubtasks.length > 0
        ? Math.round(
            (taskSubtasks.filter((s) => s.done).length / taskSubtasks.length) * 100
          )
        : editingTask?.progress ?? 0;

    if (editingTask) {
      await handleUpdateTask(editingTask.id, {
        title: taskTitle.trim(),
        projectId: taskProjectId || 'personal',
        priority: taskPriority,
        status: taskStatus,
        progress: computedProgress,
        scheduledDate: taskScheduledDate || null,
        dueDate: taskDueDate || null,
        notes: taskNotes.trim(),
        subtasks: taskSubtasks,
      });
      flash('Đã cập nhật công việc.');
    } else {
      const created: TaskItem = {
        id: `task-${Date.now()}`,
        projectId: taskProjectId || 'personal',
        title: taskTitle.trim(),
        notes: taskNotes.trim(),
        status: taskStatus,
        priority: taskPriority,
        progress: computedProgress,
        scheduledDate: taskScheduledDate || today,
        dueDate: taskDueDate || null,
        subtasks: taskSubtasks,
        rescheduleHistory: [],
        createdAt: now,
        updatedAt: now,
        deleted: false,
      };
      await persistWorkspace({
        ...workspace,
        updatedAt: now,
        tasks: [created, ...workspace.tasks],
      });
      flash('Đã thêm công việc mới.');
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
        name: projName.trim(),
        description: projDesc.trim(),
        color: projColor,
        category: projCategory,
        status: projStatus,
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
      doneSection: doneToday.map((t) => `- [x] ${t.title}`).join('\n') || '- ',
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
    const blob = new Blob([JSON.stringify(workspace, null, 2)], {
      type: 'application/json',
    });
    const url = URL.createObjectURL(blob);
    const a = document.createElement('a');
    a.href = url;
    a.download = 'workspace.json';
    a.click();
    URL.revokeObjectURL(url);
    flash('Đã xuất tệp workspace.json (bạn có thể chép vào thư mục Google Drive WorkHub/).');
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
      flash('Đã đồng bộ hai chiều với Google Drive (WorkHub/).');
    }
  };

  const handleConnectDrive = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!clientId.trim() || !clientSecret.trim()) {
      flash('Vui lòng nhập đầy đủ OAuth Client ID và Client Secret.');
      return;
    }
    setAuthBusy(true);
    try {
      const res = await window.workhub.signInDrive({
        clientId: clientId.trim(),
        clientSecret: clientSecret.trim(),
      });
      setWorkspace(res.workspace);
      setDriveStatus(res.status);
      flash('Đã kết nối và đồng bộ Google Drive thành công!');
    } catch (err) {
      flash(err instanceof Error ? err.message : 'Lỗi kết nối Google Drive.');
    } finally {
      setAuthBusy(false);
    }
  };

  if (!workspace) {
    return <div className="main">Đang tải dữ liệu WorkHub...</div>;
  }

  const isDark = workspace.settings.theme === 'dark';
  const doneCount = activeTasks.filter((t) => t.status === 'done').length;
  const inProgCount = activeTasks.filter((t) => t.status === 'in_progress').length;
  const blockedCount = activeTasks.filter((t) => t.status === 'blocked').length;
  const todoCount = activeTasks.filter((t) => t.status === 'todo').length;
  const overdueCount = activeTasks.filter(
    (t) => t.status !== 'done' && t.scheduledDate && t.scheduledDate < today
  ).length;
  const completionPct =
    activeTasks.length === 0 ? 0 : Math.round((doneCount / activeTasks.length) * 100);
  const totalReschedules = activeTasks.reduce((acc, t) => acc + t.rescheduleHistory.length, 0);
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
          {proj && (
            <span className="tag" style={{ borderLeft: `3px solid ${proj.color}` }}>
              {proj.name}
            </span>
          )}
          <span className={`tag priority-${task.priority}`}>
            {PRIORITY_LABELS[task.priority]}
          </span>
          <select
            value={task.status}
            onChange={(e) =>
              handleUpdateTask(task.id, { status: e.target.value as TaskStatus })
            }
            style={{
              background: 'var(--surface)',
              color: 'var(--text)',
              border: '1px solid var(--border)',
              borderRadius: 6,
              padding: '3px 6px',
              fontSize: 12,
            }}
          >
            <option value="todo">Chưa làm</option>
            <option value="in_progress">Đang làm</option>
            <option value="blocked">Đang vướng</option>
            <option value="done">Hoàn thành</option>
          </select>
        </div>

        {task.notes && (
          <div style={{ fontSize: 12.5, color: 'var(--muted)', paddingLeft: 24 }}>
            {task.notes}
          </div>
        )}

        <div className="task-meta" style={{ paddingLeft: 24 }}>
          <span>Lịch: {task.scheduledDate ?? 'Chưa xếp'}</span>
          {task.dueDate && <span>Hạn chót: {task.dueDate}</span>}
          {isOverdue && <span style={{ color: '#ef4444', fontWeight: 600 }}>Quá lịch</span>}
          {subTotal > 0 && (
            <span style={{ color: 'var(--primary)', fontWeight: 600 }}>
              Checklist: {subDone}/{subTotal}
            </span>
          )}
          {task.rescheduleHistory.length > 0 && (
            <span style={{ color: '#d97706' }}>Dời {task.rescheduleHistory.length} lần</span>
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
            <button className="btn btn-sm" onClick={() => openTaskEditor(task)} title="Sửa chi tiết">
              <Edit3 size={13} /> Sửa
            </button>
            <button
              className="btn btn-warning btn-sm"
              onClick={() => {
                setRescheduleTask(task);
                setRescheduleDate(addDays(today, 1));
              }}
            >
              <CalendarClock size={13} /> Dời lịch
            </button>
            <button
              className="btn btn-danger btn-sm"
              onClick={() => handleUpdateTask(task.id, { deleted: true })}
              title="Xóa"
            >
              <Trash2 size={13} />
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
            <h1>WorkHub v2</h1>
            <small>Windows + Android • Drive</small>
          </div>
        </div>

        <button className={`nav-btn ${tab === 'dashboard' ? 'active' : ''}`} onClick={() => setTab('dashboard')}>
          <BarChart3 size={17} /> Tổng quan & Thống kê
        </button>
        <button className={`nav-btn ${tab === 'tasks' ? 'active' : ''}`} onClick={() => setTab('tasks')}>
          <CheckCircle2 size={17} /> Quản lý công việc
        </button>
        <button className={`nav-btn ${tab === 'projects' ? 'active' : ''}`} onClick={() => setTab('projects')}>
          <FolderKanban size={17} /> Quản trị dự án
        </button>
        <button className={`nav-btn ${tab === 'review' ? 'active' : ''}`} onClick={() => setTab('review')}>
          <ClipboardCheck size={17} /> Chốt ngày
          {pendingForReview.length > 0 && <span className="nav-badge">{pendingForReview.length}</span>}
        </button>
        <button className={`nav-btn ${tab === 'logs' ? 'active' : ''}`} onClick={() => setTab('logs')}>
          <BookOpen size={17} /> Nhật ký ngày
        </button>
        <button className={`nav-btn ${tab === 'settings' ? 'active' : ''}`} onClick={() => setTab('settings')}>
          <Settings size={17} /> Thiết lập & Drive
        </button>

        <div className="sidebar-footer">
          <button className="btn btn-sm" style={{ justifyContent: 'center' }} onClick={toggleTheme}>
            {isDark ? <Sun size={14} /> : <Moon size={14} />}
            {isDark ? 'Chuyển sang Nền sáng' : 'Chuyển sang Nền tối'}
          </button>
          <div className="sync-pill">
            <span className={`dot ${driveStatus.error ? 'error' : driveStatus.connected ? 'online' : ''}`} />
            <span style={{ overflow: 'hidden', textOverflow: 'ellipsis', whiteSpace: 'nowrap' }}>
              {driveStatus.connected
                ? driveStatus.accountEmail || 'Đã nối Google Drive'
                : 'Chưa nối Google Drive'}
            </span>
          </div>
          <button
            className="btn btn-primary"
            style={{ width: '100%', justifyContent: 'center' }}
            onClick={handleSyncNow}
            disabled={!driveStatus.connected || driveStatus.syncing}
          >
            <RefreshCw size={15} />
            {driveStatus.syncing ? 'Đang đồng bộ...' : 'Đồng bộ Drive ngay'}
          </button>
        </div>
      </aside>

      <main className="main">
        {toastMsg && <div className="banner">{toastMsg}</div>}
        {driveStatus.error && <div className="banner error">Google Drive: {driveStatus.error}</div>}

        {tab === 'dashboard' && (
          <>
            <div className="page-header">
              <div>
                <h2>Bảng điều khiển & Thống kê ({today})</h2>
                <p>Toàn cảnh tiến độ đa dự án, việc cá nhân, cảnh báo điểm nghẽn và nhật ký.</p>
              </div>
              <div style={{ display: 'flex', gap: 10 }}>
                <button className="btn" onClick={() => setTab('review')}>
                  Mở phiên chốt ngày
                </button>
                <button className="btn btn-primary" onClick={() => openTaskEditor(null)}>
                  <Plus size={16} /> Thêm công việc
                </button>
              </div>
            </div>

            <div className="stats-grid">
              <div className="stat-card">
                <div className="stat-label">Tỷ lệ hoàn thành</div>
                <div className="stat-value" style={{ color: '#10b981' }}>
                  {completionPct}%
                </div>
                <div style={{ fontSize: 12, color: 'var(--muted)' }}>
                  {doneCount}/{activeTasks.length} đầu việc
                </div>
              </div>
              <div className="stat-card">
                <div className="stat-label">Quá hạn & Đang vướng</div>
                <div className="stat-value" style={{ color: overdueCount + blockedCount > 0 ? '#ef4444' : 'var(--text)' }}>
                  {overdueCount + blockedCount}
                </div>
                <div style={{ fontSize: 12, color: 'var(--muted)' }}>
                  {overdueCount} quá hạn • {blockedCount} vướng
                </div>
              </div>
              <div className="stat-card">
                <div className="stat-label">Tổng lượt dời lịch</div>
                <div className="stat-value" style={{ color: '#f59e0b' }}>
                  {totalReschedules}
                </div>
                <div style={{ fontSize: 12, color: 'var(--muted)' }}>Theo dõi kỷ luật kế hoạch</div>
              </div>
              <div className="stat-card">
                <div className="stat-label">Nhật ký đã ghi</div>
                <div className="stat-value" style={{ color: '#2563eb' }}>
                  {logDates.length}
                </div>
                <div style={{ fontSize: 12, color: 'var(--muted)' }}>File Markdown trên Drive</div>
              </div>
            </div>

            <div className="charts-grid">
              <div className="card" style={{ marginBottom: 0 }}>
                <div className="card-header">
                  <h3>Phân bổ trạng thái</h3>
                </div>
                <div style={{ display: 'flex', alignItems: 'center', gap: 20 }}>
                  <DonutChart
                    done={doneCount}
                    inProgress={inProgCount}
                    blocked={blockedCount}
                    todo={todoCount}
                    pct={completionPct}
                  />
                  <div style={{ flex: 1, display: 'flex', flexDirection: 'column', gap: 8, fontSize: 13 }}>
                    <div><span style={{ color: '#10b981' }}>●</span> Hoàn thành: <strong>{doneCount}</strong></div>
                    <div><span style={{ color: '#2563eb' }}>●</span> Đang làm: <strong>{inProgCount}</strong></div>
                    <div><span style={{ color: '#ef4444' }}>●</span> Đang vướng: <strong>{blockedCount}</strong></div>
                    <div><span style={{ color: '#94a3b8' }}>●</span> Chưa làm: <strong>{todoCount}</strong></div>
                  </div>
                </div>
              </div>

              <div className="card" style={{ marginBottom: 0 }}>
                <div className="card-header">
                  <h3>Tiến độ theo từng dự án & cá nhân</h3>
                </div>
                <div style={{ display: 'flex', flexDirection: 'column', gap: 12 }}>
                  {activeProjects.map((proj) => {
                    const tasks = activeTasks.filter((t) => t.projectId === proj.id);
                    const avg =
                      tasks.length === 0
                        ? 0
                        : Math.round(tasks.reduce((s, t) => s + t.progress, 0) / tasks.length);
                    return (
                      <div key={proj.id}>
                        <div style={{ display: 'flex', justifyContent: 'space-between', fontSize: 13, marginBottom: 4 }}>
                          <span>
                            <span
                              style={{
                                display: 'inline-block',
                                width: 9,
                                height: 9,
                                borderRadius: '50%',
                                background: proj.color,
                                marginRight: 8,
                              }}
                            />
                            <strong>{proj.name}</strong>
                          </span>
                          <span style={{ color: 'var(--muted)' }}>
                            {avg}% ({tasks.filter((t) => t.status === 'done').length}/{tasks.length})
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
                <div className="card-header">
                  <h3 style={{ color: '#d97706' }}>Cảnh báo điểm nghẽn (Dời lịch nhiều lần)</h3>
                </div>
                <div className="task-list">
                  {bottlenecks.map((t) => (
                    <div
                      key={t.id}
                      style={{
                        display: 'flex',
                        justifyContent: 'space-between',
                        fontSize: 13,
                        padding: '8px 10px',
                        borderRadius: 8,
                        background: 'var(--row-bg)',
                      }}
                    >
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
                <h2>Quản lý & Quy hoạch công việc</h2>
                <p>Tìm kiếm, lọc đa chiều, cập nhật tiến độ, checklist đầu việc con và dời lịch.</p>
              </div>
              <button className="btn btn-primary" onClick={() => openTaskEditor(null)}>
                <Plus size={16} /> Thêm công việc
              </button>
            </div>

            <div className="toolbar">
              <input
                className="search-input"
                placeholder="Tìm kiếm theo tên công việc hoặc ghi chú..."
                value={searchQuery}
                onChange={(e) => setSearchQuery(e.target.value)}
              />
              {([
                ['all', `Tất cả (${activeTasks.length})`],
                ['today', `Hôm nay (${pendingForReview.length})`],
                ['overdue', `Quá hạn (${overdueCount})`],
                ['blocked', `Đang vướng (${blockedCount})`],
                ['done', `Hoàn thành (${doneCount})`],
              ] as const).map(([key, label]) => (
                <button
                  key={key}
                  className={`chip ${statusFilter === key ? 'active' : ''}`}
                  onClick={() => setStatusFilter(key)}
                >
                  {label}
                </button>
              ))}
            </div>

            <div className="toolbar">
              <button
                className={`chip ${selectedProjectFilter === 'all' ? 'active' : ''}`}
                onClick={() => setSelectedProjectFilter('all')}
              >
                Mọi dự án
              </button>
              {activeProjects.map((p) => (
                <button
                  key={p.id}
                  className={`chip ${selectedProjectFilter === p.id ? 'active' : ''}`}
                  onClick={() => setSelectedProjectFilter(p.id)}
                >
                  <span
                    style={{
                      display: 'inline-block',
                      width: 8,
                      height: 8,
                      borderRadius: '50%',
                      background: p.color,
                      marginRight: 6,
                    }}
                  />
                  {p.name}
                </button>
              ))}
            </div>

            <div className="card">
              <div className="task-list">
                {filteredTasks.length === 0 ? (
                  <p style={{ color: 'var(--muted)' }}>Không có công việc nào phù hợp bộ lọc.</p>
                ) : (
                  filteredTasks.map(renderTaskRow)
                )}
              </div>
            </div>
          </>
        )}

        {tab === 'projects' && (
          <>
            <div className="page-header">
              <div>
                <h2>Quản trị dự án & Việc cá nhân</h2>
                <p>Tạo mới, chỉnh sửa trạng thái/màu sắc, theo dõi tiến độ từng dự án đang tham gia.</p>
              </div>
              <button className="btn btn-primary" onClick={() => openProjectEditor(null)}>
                <Plus size={16} /> Tạo dự án mới
              </button>
            </div>

            <div className="projects-grid">
              {activeProjects.map((proj) => {
                const tasks = activeTasks.filter((t) => t.projectId === proj.id);
                const done = tasks.filter((t) => t.status === 'done').length;
                const avg =
                  tasks.length === 0
                    ? 0
                    : Math.round(tasks.reduce((s, t) => s + t.progress, 0) / tasks.length);
                return (
                  <div key={proj.id} className="project-card">
                    <div style={{ display: 'flex', alignItems: 'center', gap: 8 }}>
                      <span
                        style={{
                          width: 12,
                          height: 12,
                          borderRadius: '50%',
                          background: proj.color,
                        }}
                      />
                      <strong style={{ flex: 1 }}>{proj.name}</strong>
                      <span className="tag">{PROJ_STATUS_LABELS[proj.status]}</span>
                    </div>
                    <div style={{ fontSize: 12.5, color: 'var(--muted)' }}>
                      {proj.description || 'Chưa có mô tả'}
                    </div>
                    <div className="progress-bar">
                      <div className="progress-fill" style={{ width: `${avg}%`, background: proj.color }} />
                    </div>
                    <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', fontSize: 12 }}>
                      <span style={{ color: 'var(--muted)' }}>
                        {done}/{tasks.length} xong ({avg}%)
                      </span>
                      <div style={{ display: 'flex', gap: 6 }}>
                        <button
                          className="btn btn-sm"
                          onClick={() => {
                            setSelectedProjectFilter(proj.id);
                            setStatusFilter('all');
                            setTab('tasks');
                          }}
                        >
                          Xem việc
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
                                  p.id === proj.id
                                    ? { ...p, deleted: true, updatedAt: new Date().toISOString() }
                                    : p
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
                <p>Rà soát các việc chưa xong, cập nhật tiến độ hoặc dời lịch sang ngày mới, rồi lưu nhật ký.</p>
              </div>
              <button className="btn btn-primary" onClick={handleAutoFillLogFromToday}>
                Tổng hợp tự động vào nhật ký
              </button>
            </div>

            <div className="card">
              <div className="card-header">
                <h3>1. Việc chưa hoàn thành cần xử lý / dời lịch ({pendingForReview.length})</h3>
              </div>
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
                <h3>2. Ghi nhật ký làm việc hôm nay ({today}.md)</h3>
                <button className="btn btn-success" onClick={handleSaveDailyLog}>
                  Lưu nhật ký
                </button>
              </div>
              <div className="field">
                <label>Nội dung đã thực hiện</label>
                <textarea
                  value={logDraft.doneSection}
                  onChange={(e) => setLogDraft({ ...logDraft, doneSection: e.target.value })}
                />
              </div>
              <div className="field">
                <label>Thực trạng & Vướng mắc</label>
                <textarea
                  value={logDraft.statusSection}
                  onChange={(e) => setLogDraft({ ...logDraft, statusSection: e.target.value })}
                />
              </div>
              <div className="field">
                <label>Kế hoạch & Lịch ngày mai</label>
                <textarea
                  value={logDraft.planSection}
                  onChange={(e) => setLogDraft({ ...logDraft, planSection: e.target.value })}
                />
              </div>
            </div>
          </>
        )}

        {tab === 'logs' && (
          <>
            <div className="page-header">
              <div>
                <h2>Nhật ký công việc hàng ngày (Markdown)</h2>
                <p>Mỗi ngày lưu thành một file <code>WorkHub/daily-logs/YYYY-MM-DD.md</code> trên Google Drive.</p>
              </div>
              <button className="btn btn-success" onClick={handleSaveDailyLog}>
                Lưu file {activeLogDate}.md
              </button>
            </div>

            <div className="logs-split">
              <div className="card">
                <div className="field">
                  <label>Chọn ngày</label>
                  <input
                    type="date"
                    value={activeLogDate}
                    onChange={(e) => setActiveLogDate(e.target.value)}
                  />
                </div>
                <div className="date-list">
                  {Array.from(new Set([today, ...logDates])).map((d) => (
                    <button
                      key={d}
                      className={`nav-btn ${activeLogDate === d ? 'active' : ''}`}
                      onClick={() => setActiveLogDate(d)}
                    >
                      {d}
                    </button>
                  ))}
                </div>
              </div>

              <div className="card">
                <div className="field">
                  <label>Nội dung đã thực hiện</label>
                  <textarea
                    value={logDraft.doneSection}
                    onChange={(e) => setLogDraft({ ...logDraft, doneSection: e.target.value })}
                  />
                </div>
                <div className="field">
                  <label>Thực trạng & Vướng mắc</label>
                  <textarea
                    value={logDraft.statusSection}
                    onChange={(e) => setLogDraft({ ...logDraft, statusSection: e.target.value })}
                  />
                </div>
                <div className="field">
                  <label>Kế hoạch & Lịch ngày mai</label>
                  <textarea
                    value={logDraft.planSection}
                    onChange={(e) => setLogDraft({ ...logDraft, planSection: e.target.value })}
                  />
                </div>
              </div>
            </div>
          </>
        )}

        {tab === 'settings' && (
          <>
            <div className="page-header">
              <div>
                <h2>Thiết lập, Quản trị & Đồng bộ Google Drive</h2>
                <p>Cấu hình giao diện, thông báo tức thời Windows, đồng bộ Google Drive và sao lưu dữ liệu.</p>
              </div>
            </div>

            <div className="card">
              <div className="card-header">
                <h3>
                  <Bell size={16} style={{ verticalAlign: 'middle', marginRight: 6 }} />
                  Thông báo cuối ngày & Giao diện
                </h3>
                <button
                  className="btn btn-warning btn-sm"
                  onClick={async () => {
                    await window.workhub.testNotification();
                    flash('Đã gửi thông báo thử nghiệm lên Windows Notification Center!');
                  }}
                >
                  Gửi thử thông báo ngay
                </button>
              </div>
              <div className="form-grid">
                <div className="field">
                  <label>Giờ nhắc chốt ngày & ghi nhật ký hàng ngày</label>
                  <input
                    type="time"
                    value={workspace.settings.dailyReviewTime}
                    onChange={(e) =>
                      persistWorkspace({
                        ...workspace,
                        settings: {
                          ...workspace.settings,
                          dailyReviewTime: e.target.value,
                          updatedAt: new Date().toISOString(),
                        },
                      })
                    }
                  />
                </div>
                <div className="field">
                  <label>Chu kỳ tự động đồng bộ Google Drive (phút)</label>
                  <input
                    type="number"
                    min={1}
                    max={60}
                    value={workspace.settings.autoSyncIntervalMinutes}
                    onChange={(e) =>
                      persistWorkspace({
                        ...workspace,
                        settings: {
                          ...workspace.settings,
                          autoSyncIntervalMinutes: Math.max(1, Number(e.target.value) || 5),
                          updatedAt: new Date().toISOString(),
                        },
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
                      settings: {
                        ...workspace.settings,
                        dailyReviewEnabled: e.target.checked,
                        updatedAt: new Date().toISOString(),
                      },
                    })
                  }
                />
                Bật thông báo nhắc tự động cuối ngày trên Windows & Android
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
                <h3>
                  <Cloud size={16} style={{ verticalAlign: 'middle', marginRight: 6 }} />
                  Kết nối Google Drive tự động (Dùng chung 1 Client ID cho Windows & Android)
                </h3>
                {driveStatus.connected && (
                  <button
                    className="btn btn-danger btn-sm"
                    onClick={async () => {
                      const s = await window.workhub.signOutDrive();
                      setDriveStatus(s);
                      flash('Đã ngắt kết nối Google Drive.');
                    }}
                  >
                    Ngắt kết nối
                  </button>
                )}
              </div>

              {driveStatus.connected ? (
                <p style={{ fontSize: 13.5, color: '#10b981' }}>
                  Đang kết nối với tài khoản <strong>{driveStatus.accountEmail}</strong>.
                  {driveStatus.lastSyncedAt && (
                    <> Lần đồng bộ gần nhất: {new Date(driveStatus.lastSyncedAt).toLocaleString('vi-VN')}</>
                  )}
                </p>
              ) : (
                <form onSubmit={handleConnectDrive}>
                  <p style={{ fontSize: 13, color: 'var(--muted)' }}>
                    Dán OAuth 2.0 Client ID & Client Secret (loại Desktop app) — bộ khóa này dùng chung luôn cho ứng dụng Android mà không cần SHA-1.
                  </p>
                  <div className="field">
                    <label>Google OAuth Client ID (Desktop App)</label>
                    <input
                      value={clientId}
                      onChange={(e) => setClientId(e.target.value)}
                      placeholder="1234567890-xxxx.apps.googleusercontent.com"
                    />
                  </div>
                  <div className="field">
                    <label>Google OAuth Client Secret</label>
                    <input
                      type="password"
                      value={clientSecret}
                      onChange={(e) => setClientSecret(e.target.value)}
                      placeholder="GOCSPX-..."
                    />
                  </div>
                  <button className="btn btn-primary" type="submit" disabled={authBusy}>
                    {authBusy ? 'Đang mở trình duyệt đăng nhập...' : 'Đăng nhập Google & Đồng bộ ngay'}
                  </button>
                </form>
              )}
            </div>

            <div className="card">
              <div className="card-header">
                <h3>Sao lưu & Nhập tệp thủ công (Không cần API Key)</h3>
              </div>
              <div style={{ display: 'flex', gap: 10, flexWrap: 'wrap' }}>
                <button className="btn" onClick={handleExportJsonFile}>
                  <Download size={15} /> Xuất file workspace.json
                </button>
                <label className="btn" style={{ cursor: 'pointer' }}>
                  <Upload size={15} /> Nhập file workspace.json
                  <input type="file" accept=".json,application/json" style={{ display: 'none' }} onChange={handleImportJsonFile} />
                </label>
              </div>
            </div>
          </>
        )}
      </main>

      {showTaskModal && (
        <div className="modal-backdrop" onClick={() => setShowTaskModal(false)}>
          <div className="modal" onClick={(e) => e.stopPropagation()}>
            <h3 style={{ marginTop: 0 }}>
              {editingTask ? 'Chi tiết & Sửa công việc' : 'Thêm công việc mới'}
            </h3>
            <form onSubmit={handleSaveTaskModal}>
              <div className="field">
                <label>Tên công việc</label>
                <input
                  required
                  value={taskTitle}
                  onChange={(e) => setTaskTitle(e.target.value)}
                  placeholder="Ví dụ: Gửi báo cáo tiến độ tuần cho PM..."
                />
              </div>
              <div className="form-grid">
                <div className="field">
                  <label>Thuộc dự án / Cá nhân</label>
                  <select value={taskProjectId} onChange={(e) => setTaskProjectId(e.target.value)}>
                    {activeProjects.map((p) => (
                      <option key={p.id} value={p.id}>
                        {p.name}
                      </option>
                    ))}
                  </select>
                </div>
                <div className="field">
                  <label>Mức độ ưu tiên</label>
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
                  <label>Ngày dự kiến làm</label>
                  <input type="date" value={taskScheduledDate} onChange={(e) => setTaskScheduledDate(e.target.value)} />
                </div>
                <div className="field">
                  <label>Hạn chót (tùy chọn)</label>
                  <input type="date" value={taskDueDate} onChange={(e) => setTaskDueDate(e.target.value)} />
                </div>
              </div>
              <div className="field">
                <label>Ghi chú chi tiết</label>
                <textarea value={taskNotes} onChange={(e) => setTaskNotes(e.target.value)} />
              </div>

              <div className="field">
                <label>Checklist đầu việc con ({taskSubtasks.filter((s) => s.done).length}/{taskSubtasks.length})</label>
                {taskSubtasks.map((s) => (
                  <div key={s.id} style={{ display: 'flex', alignItems: 'center', gap: 8 }}>
                    <input
                      type="checkbox"
                      checked={s.done}
                      onChange={(e) =>
                        setTaskSubtasks((prev) =>
                          prev.map((item) => (item.id === s.id ? { ...item, done: e.target.checked } : item))
                        )
                      }
                    />
                    <span style={{ flex: 1, fontSize: 13 }}>{s.title}</span>
                    <button
                      type="button"
                      className="btn btn-sm btn-danger"
                      onClick={() => setTaskSubtasks((prev) => prev.filter((item) => item.id !== s.id))}
                    >
                      ×
                    </button>
                  </div>
                ))}
                <div style={{ display: 'flex', gap: 8 }}>
                  <input
                    value={newSubtaskTitle}
                    onChange={(e) => setNewSubtaskTitle(e.target.value)}
                    placeholder="Thêm mục checklist con..."
                    style={{ flex: 1 }}
                  />
                  <button
                    type="button"
                    className="btn btn-sm"
                    onClick={() => {
                      if (!newSubtaskTitle.trim()) return;
                      setTaskSubtasks((prev) => [
                        ...prev,
                        { id: `sub-${Date.now()}`, title: newSubtaskTitle.trim(), done: false },
                      ]);
                      setNewSubtaskTitle('');
                    }}
                  >
                    + Thêm
                  </button>
                </div>
              </div>

              {editingTask && editingTask.rescheduleHistory.length > 0 && (
                <div className="field">
                  <label>Lịch sử dời lịch</label>
                  {editingTask.rescheduleHistory.map((h, i) => (
                    <div key={i} style={{ fontSize: 12, color: 'var(--muted)' }}>
                      • {h.fromDate ?? '?'} → {h.toDate}: {h.reason}
                    </div>
                  ))}
                </div>
              )}

              <div className="modal-actions">
                <button type="button" className="btn" onClick={() => setShowTaskModal(false)}>
                  Hủy
                </button>
                <button type="submit" className="btn btn-primary">
                  Lưu công việc
                </button>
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
              <div className="field">
                <label>Tên dự án</label>
                <input required value={projName} onChange={(e) => setProjName(e.target.value)} />
              </div>
              <div className="form-grid">
                <div className="field">
                  <label>Phân loại</label>
                  <select value={projCategory} onChange={(e) => setProjCategory(e.target.value as ProjectCategory)}>
                    <option value="project">Dự án công việc</option>
                    <option value="personal">Nhóm việc cá nhân</option>
                  </select>
                </div>
                <div className="field">
                  <label>Trạng thái dự án</label>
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
              <div className="field">
                <label>Mô tả ngắn</label>
                <textarea value={projDesc} onChange={(e) => setProjDesc(e.target.value)} />
              </div>
              <div className="modal-actions">
                <button type="button" className="btn" onClick={() => setShowProjectModal(false)}>
                  Hủy
                </button>
                <button type="submit" className="btn btn-primary">
                  Lưu dự án
                </button>
              </div>
            </form>
          </div>
        </div>
      )}

      {rescheduleTask && (
        <div className="modal-backdrop" onClick={() => setRescheduleTask(null)}>
          <div className="modal" onClick={(e) => e.stopPropagation()}>
            <h3 style={{ marginTop: 0 }}>Lên lịch lại công việc</h3>
            <p style={{ fontSize: 13, color: 'var(--muted)' }}>
              <strong>{rescheduleTask.title}</strong>
            </p>
            <div style={{ display: 'flex', gap: 8, marginBottom: 12 }}>
              <button className="btn btn-sm" onClick={() => setRescheduleDate(addDays(today, 1))}>Ngày mai</button>
              <button className="btn btn-sm" onClick={() => setRescheduleDate(addDays(today, 3))}>+3 ngày</button>
              <button className="btn btn-sm" onClick={() => setRescheduleDate(addDays(today, 7))}>Tuần sau</button>
            </div>
            <div className="field">
              <label>Ngày mới</label>
              <input type="date" value={rescheduleDate} onChange={(e) => setRescheduleDate(e.target.value)} />
            </div>
            <div className="field">
              <label>Lý do dời lịch</label>
              <input
                value={rescheduleReason}
                onChange={(e) => setRescheduleReason(e.target.value)}
                placeholder="Ví dụ: Phát sinh việc ưu tiên cao hơn ở dự án B..."
              />
            </div>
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
