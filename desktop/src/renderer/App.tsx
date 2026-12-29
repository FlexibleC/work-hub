import React, { useEffect, useMemo, useState } from 'react';
import {
  Bell,
  BookOpen,
  CalendarClock,
  CheckCircle2,
  ClipboardCheck,
  Cloud,
  FolderKanban,
  Plus,
  RefreshCw,
  Settings,
  Trash2,
} from 'lucide-react';
import {
  DailyLog,
  DriveSyncStatus,
  Project,
  TaskItem,
  TaskPriority,
  TaskStatus,
  WorkspaceData,
} from '../shared/types';

type TabKey = 'today' | 'projects' | 'review' | 'logs' | 'settings';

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

export function App() {
  const [tab, setTab] = useState<TabKey>('today');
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

  // Filters & modals
  const [selectedProjectFilter, setSelectedProjectFilter] = useState<string>('all');
  const [showTaskModal, setShowTaskModal] = useState(false);
  const [showProjectModal, setShowProjectModal] = useState(false);
  const [rescheduleTask, setRescheduleTask] = useState<TaskItem | null>(null);
  const [rescheduleDate, setRescheduleDate] = useState(addDays(getToday(), 1));
  const [rescheduleReason, setRescheduleReason] = useState('');

  // New task form
  const [newTitle, setNewTitle] = useState('');
  const [newProjectId, setNewProjectId] = useState<string>('personal');
  const [newPriority, setNewPriority] = useState<TaskPriority>('medium');
  const [newScheduledDate, setNewScheduledDate] = useState<string>(getToday());
  const [newDueDate, setNewDueDate] = useState<string>('');
  const [newNotes, setNewNotes] = useState('');

  // New project form
  const [projName, setProjName] = useState('');
  const [projDesc, setProjDesc] = useState('');
  const [projColor, setProjColor] = useState('#3B82F6');
  const [projCategory, setProjCategory] = useState<'project' | 'personal'>('project');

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
      if (['today', 'projects', 'review', 'logs', 'settings'].includes(target)) {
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

  const todayAndOverdueTasks = useMemo(
    () =>
      activeTasks
        .filter((t) => !t.scheduledDate || t.scheduledDate <= today)
        .sort((a, b) => Number(a.status === 'done') - Number(b.status === 'done')),
    [activeTasks, today]
  );

  const pendingForReview = useMemo(
    () =>
      activeTasks.filter(
        (t) => t.status !== 'done' && t.scheduledDate && t.scheduledDate <= today
      ),
    [activeTasks, today]
  );

  const persistWorkspace = async (next: WorkspaceData) => {
    setWorkspace(next);
    const saved = await window.workhub.saveWorkspace(next);
    setWorkspace(saved);
  };

  const handleUpdateTask = async (id: string, patch: Partial<TaskItem>) => {
    if (!workspace) return;
    const now = new Date().toISOString();
    const next: WorkspaceData = {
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
    };
    await persistWorkspace(next);
  };

  const handleDeleteTask = async (id: string) => {
    await handleUpdateTask(id, { deleted: true });
    flash('Đã xóa công việc.');
  };

  const handleCreateTask = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!workspace || !newTitle.trim()) return;
    const now = new Date().toISOString();
    const task: TaskItem = {
      id: `task-${Date.now()}`,
      projectId: newProjectId || 'personal',
      title: newTitle.trim(),
      notes: newNotes.trim(),
      status: 'todo',
      priority: newPriority,
      progress: 0,
      scheduledDate: newScheduledDate || today,
      dueDate: newDueDate || null,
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
    setNewTitle('');
    setNewNotes('');
    setShowTaskModal(false);
    flash('Đã thêm công việc mới.');
  };

  const handleCreateProject = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!workspace || !projName.trim()) return;
    const now = new Date().toISOString();
    const proj: Project = {
      id: `proj-${Date.now()}`,
      name: projName.trim(),
      description: projDesc.trim(),
      color: projColor,
      category: projCategory,
      status: 'active',
      updatedAt: now,
      deleted: false,
    };
    await persistWorkspace({
      ...workspace,
      updatedAt: now,
      projects: [...workspace.projects, proj],
    });
    setProjName('');
    setProjDesc('');
    setShowProjectModal(false);
    flash('Đã tạo dự án mới.');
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
      doneSection:
        doneToday.map((t) => `- [x] ${t.title}`).join('\n') || '- ',
      statusSection:
        blockedOrInProgress
          .map(
            (t) =>
              `- [${STATUS_LABELS[t.status]} - ${t.progress}%] ${t.title}${
                t.notes ? `: ${t.notes}` : ''
              }`
          )
          .join('\n') || '- ',
      planSection:
        tomorrowTasks.map((t) => `- [ ] ${t.title}`).join('\n') || '- ',
    });
    flash('Đã tự động tổng hợp dữ liệu hôm nay vào mẫu nhật ký.');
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

  const renderTaskRow = (task: TaskItem) => {
    const proj = task.projectId ? projectMap.get(task.projectId) : undefined;
    const isOverdue = Boolean(
      task.status !== 'done' && task.scheduledDate && task.scheduledDate < today
    );

    return (
      <div key={task.id} className={`task-row ${isOverdue ? 'overdue' : ''}`}>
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
          <span className={`task-title ${task.status === 'done' ? 'done' : ''}`}>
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
              background: '#0f172a',
              color: '#f8fafc',
              border: '1px solid #334155',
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
          <div style={{ fontSize: 12.5, color: '#cbd5e1', paddingLeft: 24 }}>
            {task.notes}
          </div>
        )}

        <div className="task-meta" style={{ paddingLeft: 24 }}>
          <span>Lịch làm: {task.scheduledDate ?? 'Chưa xếp'}</span>
          {task.dueDate && <span>Hạn chót: {task.dueDate}</span>}
          {isOverdue && <span style={{ color: '#fca5a5', fontWeight: 600 }}>Quá lịch</span>}
          {task.rescheduleHistory.length > 0 && (
            <span>Đã dời lịch {task.rescheduleHistory.length} lần</span>
          )}

          <div className="progress-wrap">
            <span>Tiến độ: {task.progress}%</span>
            <input
              type="range"
              min={0}
              max={100}
              step={10}
              value={task.progress}
              onChange={(e) =>
                handleUpdateTask(task.id, {
                  progress: Number(e.target.value),
                  status: Number(e.target.value) === 100 ? 'done' : task.status === 'done' ? 'in_progress' : task.status,
                })
              }
            />
          </div>

          <div style={{ marginLeft: 'auto', display: 'flex', gap: 6 }}>
            <button
              className="btn btn-warning btn-sm"
              onClick={() => {
                setRescheduleTask(task);
                setRescheduleDate(addDays(today, 1));
              }}
            >
              <CalendarClock size={14} /> Dời lịch
            </button>
            <button
              className="btn btn-danger btn-sm"
              onClick={() => handleDeleteTask(task.id)}
              title="Xóa công việc"
            >
              <Trash2 size={14} />
            </button>
          </div>
        </div>
      </div>
    );
  };

  return (
    <div className="layout">
      <aside className="sidebar">
        <div className="brand">
          <div className="brand-badge">W</div>
          <div>
            <h1>WorkHub</h1>
            <small>Windows + Android • Drive</small>
          </div>
        </div>

        <button className={`nav-btn ${tab === 'today' ? 'active' : ''}`} onClick={() => setTab('today')}>
          <CheckCircle2 size={17} /> Hôm nay
        </button>
        <button className={`nav-btn ${tab === 'projects' ? 'active' : ''}`} onClick={() => setTab('projects')}>
          <FolderKanban size={17} /> Dự án & Cá nhân
        </button>
        <button className={`nav-btn ${tab === 'review' ? 'active' : ''}`} onClick={() => setTab('review')}>
          <ClipboardCheck size={17} /> Chốt ngày
          {pendingForReview.length > 0 && (
            <span className="nav-badge">{pendingForReview.length}</span>
          )}
        </button>
        <button className={`nav-btn ${tab === 'logs' ? 'active' : ''}`} onClick={() => setTab('logs')}>
          <BookOpen size={17} /> Nhật ký ngày
        </button>
        <button className={`nav-btn ${tab === 'settings' ? 'active' : ''}`} onClick={() => setTab('settings')}>
          <Settings size={17} /> Cài đặt & Drive
        </button>

        <div className="sidebar-footer">
          <div className="sync-pill">
            <span
              className={`dot ${
                driveStatus.error ? 'error' : driveStatus.connected ? 'online' : ''
              }`}
            />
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

        {tab === 'today' && (
          <>
            <div className="page-header">
              <div>
                <h2>Công việc hôm nay ({today})</h2>
                <p>Theo dõi đa dự án & việc cá nhân, cập nhật tiến độ hoặc lên lịch lại nhanh chóng.</p>
              </div>
              <button className="btn btn-primary" onClick={() => setShowTaskModal(true)}>
                <Plus size={16} /> Thêm công việc
              </button>
            </div>

            <div className="stats-grid">
              <div className="stat-card">
                <div className="stat-label">Cần xử lý hôm nay</div>
                <div className="stat-value">{pendingForReview.length}</div>
              </div>
              <div className="stat-card">
                <div className="stat-label">Đã hoàn thành</div>
                <div className="stat-value" style={{ color: '#10b981' }}>
                  {activeTasks.filter((t) => t.status === 'done').length}
                </div>
              </div>
              <div className="stat-card">
                <div className="stat-label">Đang vướng mắc</div>
                <div className="stat-value" style={{ color: '#f59e0b' }}>
                  {activeTasks.filter((t) => t.status === 'blocked').length}
                </div>
              </div>
              <div className="stat-card">
                <div className="stat-label">Dự án đang chạy</div>
                <div className="stat-value" style={{ color: '#60a5fa' }}>
                  {activeProjects.filter((p) => p.category === 'project' && p.status === 'active').length}
                </div>
              </div>
            </div>

            <div className="card">
              <div className="card-header">
                <h3>Danh sách việc hôm nay & quá hạn</h3>
                <button className="btn btn-sm" onClick={() => setTab('review')}>
                  Mở phiên chốt ngày →
                </button>
              </div>
              <div className="task-list">
                {todayAndOverdueTasks.length === 0 ? (
                  <p style={{ color: '#94a3b8' }}>Không có đầu việc nào cho hôm nay.</p>
                ) : (
                  todayAndOverdueTasks.map(renderTaskRow)
                )}
              </div>
            </div>
          </>
        )}

        {tab === 'projects' && (
          <>
            <div className="page-header">
              <div>
                <h2>Dự án & Công việc cá nhân</h2>
                <p>Quản lý tập trung tất cả dự án bạn đang tham gia và các đầu việc cá nhân.</p>
              </div>
              <div style={{ display: 'flex', gap: 10 }}>
                <button className="btn" onClick={() => setShowProjectModal(true)}>
                  <Plus size={16} /> Tạo dự án mới
                </button>
                <button className="btn btn-primary" onClick={() => setShowTaskModal(true)}>
                  <Plus size={16} /> Thêm công việc
                </button>
              </div>
            </div>

            <div className="projects-grid" style={{ marginBottom: 20 }}>
              {activeProjects.map((proj) => {
                const tasks = activeTasks.filter((t) => t.projectId === proj.id);
                const doneCount = tasks.filter((t) => t.status === 'done').length;
                const pct = tasks.length === 0 ? 0 : Math.round((doneCount / tasks.length) * 100);
                return (
                  <div
                    key={proj.id}
                    className="project-card"
                    style={{
                      borderColor: selectedProjectFilter === proj.id ? proj.color : undefined,
                      cursor: 'pointer',
                    }}
                    onClick={() =>
                      setSelectedProjectFilter(selectedProjectFilter === proj.id ? 'all' : proj.id)
                    }
                  >
                    <div style={{ display: 'flex', alignItems: 'center', gap: 8 }}>
                      <span
                        style={{
                          width: 11,
                          height: 11,
                          borderRadius: '50%',
                          background: proj.color,
                        }}
                      />
                      <strong>{proj.name}</strong>
                      <span className="tag" style={{ marginLeft: 'auto' }}>
                        {proj.category === 'personal' ? 'Cá nhân' : 'Dự án'}
                      </span>
                    </div>
                    <div style={{ fontSize: 12.5, color: '#94a3b8' }}>
                      {proj.description || 'Chưa có mô tả'}
                    </div>
                    <div className="progress-bar">
                      <div
                        className="progress-fill"
                        style={{ width: `${pct}%`, background: proj.color }}
                      />
                    </div>
                    <div style={{ fontSize: 12, color: '#94a3b8' }}>
                      {doneCount}/{tasks.length} đầu việc hoàn thành ({pct}%)
                    </div>
                  </div>
                );
              })}
            </div>

            <div className="card">
              <div className="card-header">
                <h3>
                  {selectedProjectFilter === 'all'
                    ? 'Tất cả công việc'
                    : `Công việc thuộc: ${projectMap.get(selectedProjectFilter)?.name ?? ''}`}
                </h3>
                {selectedProjectFilter !== 'all' && (
                  <button className="btn btn-sm" onClick={() => setSelectedProjectFilter('all')}>
                    Xem tất cả
                  </button>
                )}
              </div>
              <div className="task-list">
                {activeTasks
                  .filter(
                    (t) =>
                      selectedProjectFilter === 'all' || t.projectId === selectedProjectFilter
                  )
                  .map(renderTaskRow)}
              </div>
            </div>
          </>
        )}

        {tab === 'review' && (
          <>
            <div className="page-header">
              <div>
                <h2>Chốt ngày & Cập nhật thực trạng ({today})</h2>
                <p>
                  Rà soát các việc chưa xong, cập nhật tiến độ hoặc dời lịch sang ngày mới, sau đó lưu nhật ký cuối ngày.
                </p>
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
                  <p style={{ color: '#10b981' }}>
                    Tuyệt vời! Bạn đã xử lý xong toàn bộ đầu việc dự kiến hôm nay.
                  </p>
                ) : (
                  pendingForReview.map(renderTaskRow)
                )}
              </div>
            </div>

            <div className="card">
              <div className="card-header">
                <h3>2. Ghi nhật ký làm việc hôm nay ({today}.md)</h3>
                <button className="btn btn-success" onClick={handleSaveDailyLog}>
                  Lưu nhật ký & Chuẩn bị đồng bộ
                </button>
              </div>
              <div className="field">
                <label>Nội dung đã thực hiện</label>
                <textarea
                  value={logDraft.doneSection}
                  onChange={(e) => setLogDraft({ ...logDraft, doneSection: e.target.value })}
                  placeholder="- Hoàn thành hạng mục X&#10;- Họp chốt phạm vi dự án Y..."
                />
              </div>
              <div className="field">
                <label>Thực trạng & Vướng mắc</label>
                <textarea
                  value={logDraft.statusSection}
                  onChange={(e) => setLogDraft({ ...logDraft, statusSection: e.target.value })}
                  placeholder="- Hạng mục Z đạt 60%, đang chờ dữ liệu từ..."
                />
              </div>
              <div className="field">
                <label>Kế hoạch & Lịch ngày mai</label>
                <textarea
                  value={logDraft.planSection}
                  onChange={(e) => setLogDraft({ ...logDraft, planSection: e.target.value })}
                  placeholder="- Tập trung hoàn thiện..."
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
                <p>Mỗi ngày được lưu thành một file <code>WorkHub/daily-logs/YYYY-MM-DD.md</code> trên Google Drive.</p>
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
                <h2>Cài đặt thông báo & Đồng bộ Google Drive</h2>
                <p>Ứng dụng chạy ngầm ở khay hệ thống Windows để gửi thông báo tức thời đúng giờ mỗi ngày.</p>
              </div>
            </div>

            <div className="card">
              <div className="card-header">
                <h3>
                  <Bell size={16} style={{ verticalAlign: 'middle', marginRight: 6 }} />
                  Thông báo cuối ngày trên Windows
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
                Tự động khởi chạy ngầm cùng Windows (khuyên bật để không lỡ thông báo)
              </label>
            </div>

            <div className="card">
              <div className="card-header">
                <h3>
                  <Cloud size={16} style={{ verticalAlign: 'middle', marginRight: 6 }} />
                  Kết nối Google Drive (Thư mục <code>My Drive/WorkHub/</code>)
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
                  <p style={{ fontSize: 13, color: '#94a3b8' }}>
                    Nhập OAuth 2.0 Desktop Client ID & Client Secret từ Google Cloud Console (xem hướng dẫn trong <code>docs/GOOGLE_DRIVE_SETUP.md</code>).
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
          </>
        )}
      </main>

      {showTaskModal && (
        <div className="modal-backdrop" onClick={() => setShowTaskModal(false)}>
          <div className="modal" onClick={(e) => e.stopPropagation()}>
            <h3 style={{ marginTop: 0 }}>Thêm công việc mới</h3>
            <form onSubmit={handleCreateTask}>
              <div className="field">
                <label>Tên công việc</label>
                <input
                  required
                  value={newTitle}
                  onChange={(e) => setNewTitle(e.target.value)}
                  placeholder="Ví dụ: Gửi báo cáo tiến độ tuần cho PM..."
                />
              </div>
              <div className="form-grid">
                <div className="field">
                  <label>Thuộc dự án / Cá nhân</label>
                  <select value={newProjectId} onChange={(e) => setNewProjectId(e.target.value)}>
                    {activeProjects.map((p) => (
                      <option key={p.id} value={p.id}>
                        {p.name}
                      </option>
                    ))}
                  </select>
                </div>
                <div className="field">
                  <label>Mức độ ưu tiên</label>
                  <select
                    value={newPriority}
                    onChange={(e) => setNewPriority(e.target.value as TaskPriority)}
                  >
                    <option value="urgent">Khẩn cấp</option>
                    <option value="high">Cao</option>
                    <option value="medium">Trung bình</option>
                    <option value="low">Thấp</option>
                  </select>
                </div>
                <div className="field">
                  <label>Ngày dự kiến làm</label>
                  <input
                    type="date"
                    value={newScheduledDate}
                    onChange={(e) => setNewScheduledDate(e.target.value)}
                  />
                </div>
                <div className="field">
                  <label>Hạn chót (tùy chọn)</label>
                  <input
                    type="date"
                    value={newDueDate}
                    onChange={(e) => setNewDueDate(e.target.value)}
                  />
                </div>
              </div>
              <div className="field">
                <label>Ghi chú chi tiết</label>
                <textarea
                  value={newNotes}
                  onChange={(e) => setNewNotes(e.target.value)}
                  placeholder="Ghi chú nội dung, tài liệu liên quan..."
                />
              </div>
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
            <h3 style={{ marginTop: 0 }}>Tạo dự án / Nhóm việc mới</h3>
            <form onSubmit={handleCreateProject}>
              <div className="field">
                <label>Tên dự án</label>
                <input
                  required
                  value={projName}
                  onChange={(e) => setProjName(e.target.value)}
                  placeholder="Ví dụ: Dự án chuyển đổi số Q1"
                />
              </div>
              <div className="form-grid">
                <div className="field">
                  <label>Phân loại</label>
                  <select
                    value={projCategory}
                    onChange={(e) => setProjCategory(e.target.value as 'project' | 'personal')}
                  >
                    <option value="project">Dự án công việc</option>
                    <option value="personal">Nhóm việc cá nhân</option>
                  </select>
                </div>
                <div className="field">
                  <label>Màu nhận diện</label>
                  <input
                    type="color"
                    value={projColor}
                    onChange={(e) => setProjColor(e.target.value)}
                    style={{ height: 38, padding: 2 }}
                  />
                </div>
              </div>
              <div className="field">
                <label>Mô tả ngắn</label>
                <textarea
                  value={projDesc}
                  onChange={(e) => setProjDesc(e.target.value)}
                  placeholder="Mục tiêu, vai trò của bạn trong dự án..."
                />
              </div>
              <div className="modal-actions">
                <button type="button" className="btn" onClick={() => setShowProjectModal(false)}>
                  Hủy
                </button>
                <button type="submit" className="btn btn-primary">
                  Tạo dự án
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
            <p style={{ fontSize: 13, color: '#94a3b8' }}>
              <strong>{rescheduleTask.title}</strong>
            </p>
            <div style={{ display: 'flex', gap: 8, marginBottom: 12 }}>
              <button
                className="btn btn-sm"
                onClick={() => setRescheduleDate(addDays(today, 1))}
              >
                Ngày mai
              </button>
              <button
                className="btn btn-sm"
                onClick={() => setRescheduleDate(addDays(today, 3))}
              >
                +3 ngày
              </button>
              <button
                className="btn btn-sm"
                onClick={() => setRescheduleDate(addDays(today, 7))}
              >
                Tuần sau
              </button>
            </div>
            <div className="field">
              <label>Ngày mới</label>
              <input
                type="date"
                value={rescheduleDate}
                onChange={(e) => setRescheduleDate(e.target.value)}
              />
            </div>
            <div className="field">
              <label>Lý do dời lịch (lưu vào lịch sử thực trạng)</label>
              <input
                value={rescheduleReason}
                onChange={(e) => setRescheduleReason(e.target.value)}
                placeholder="Ví dụ: Phát sinh việc ưu tiên cao hơn ở dự án B..."
              />
            </div>
            <div className="modal-actions">
              <button className="btn" onClick={() => setRescheduleTask(null)}>
                Hủy
              </button>
              <button className="btn btn-primary" onClick={handleConfirmReschedule}>
                Xác nhận dời lịch
              </button>
            </div>
          </div>
        </div>
      )}
    </div>
  );
}
