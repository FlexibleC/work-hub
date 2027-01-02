import React, { useMemo, useState } from 'react';
import {
  BookMarked,
  Calendar,
  CheckCircle2,
  Clock,
  Copy,
  FilePlus2,
  GitBranch,
  Layers,
  Pin,
  Play,
  Plus,
  Search,
  Sliders,
  Sparkles,
  Target,
  Trash2,
  Zap,
} from 'lucide-react';
import {
  AutomationAction,
  AutomationRule,
  AutomationTrigger,
  CustomFieldDef,
  CustomFieldType,
  DocPage,
  Goal,
  GoalTarget,
  GoalTargetType,
  Project,
  Space,
  Sprint,
  SprintStatus,
  TaskItem,
  TaskPriority,
  TaskStatus,
  TaskTemplate,
  TimeEntry,
  WorkspaceData,
} from '../../shared/types';
import { formatMinutes } from './WorkHubV3Views';
import { SprintBurndownChart } from './WorkHubV5Views';

// ============================================================================
// 1. CLICKUP AUTOMATION ENGINE
// ============================================================================
export function applyAutomationRules(
  prevTask: TaskItem | null,
  nextTask: TaskItem,
  rules: AutomationRule[] | undefined
): { task: TaskItem; triggeredNames: string[] } {
  if (!rules || rules.length === 0) return { task: nextTask, triggeredNames: [] };
  let task = { ...nextTask };
  const triggeredNames: string[] = [];
  const now = new Date().toISOString();

  for (const rule of rules) {
    if (rule.deleted || !rule.enabled) continue;
    let matched = false;

    if (rule.trigger === 'task_created' && !prevTask) {
      matched = true;
    } else if (
      rule.trigger === 'status_changed' &&
      prevTask &&
      prevTask.status !== task.status &&
      task.status === rule.triggerValue
    ) {
      matched = true;
    } else if (
      rule.trigger === 'priority_changed' &&
      prevTask &&
      prevTask.priority !== task.priority &&
      task.priority === rule.triggerValue
    ) {
      matched = true;
    } else if (rule.trigger === 'all_subtasks_done') {
      const subs = task.subtasks ?? [];
      const prevSubs = prevTask?.subtasks ?? [];
      const nowAllDone = subs.length > 0 && subs.every((s) => s.done);
      const prevAllDone = prevSubs.length > 0 && prevSubs.every((s) => s.done);
      if (nowAllDone && !prevAllDone && task.status !== 'done') {
        matched = true;
      }
    }

    if (!matched) continue;
    triggeredNames.push(rule.name);

    if (rule.action === 'set_priority' && ['low', 'medium', 'high', 'urgent'].includes(rule.actionValue)) {
      task.priority = rule.actionValue as TaskPriority;
    } else if (rule.action === 'set_status' && ['todo', 'in_progress', 'blocked', 'done'].includes(rule.actionValue)) {
      task.status = rule.actionValue as TaskStatus;
      if (task.status === 'done') task.progress = 100;
    } else if (rule.action === 'add_tag' && rule.actionValue.trim()) {
      const tag = rule.actionValue.trim().startsWith('#')
        ? rule.actionValue.trim()
        : `#${rule.actionValue.trim()}`;
      const existing = task.tags ?? [];
      if (!existing.includes(tag)) task.tags = [...existing, tag];
    } else if (rule.action === 'add_comment' && rule.actionValue.trim()) {
      task.comments = [
        ...(task.comments ?? []),
        {
          id: `cmt-auto-${Date.now()}-${Math.random().toString(36).slice(2, 6)}`,
          text: `[Automation] ${rule.actionValue.trim()}`,
          author: 'Hệ thống',
          createdAt: now,
          isSystem: true,
        },
      ];
    }
  }

  return { task, triggeredNames };
}

// ============================================================================
// 2. CLICKUP TABLE VIEW (SPREADSHEET)
// ============================================================================
export function TableView({
  tasks,
  allTasks,
  projectMap,
  customFields,
  onUpdateTask,
  onEditTask,
}: {
  tasks: TaskItem[];
  allTasks: TaskItem[];
  projectMap: Map<string, Project>;
  customFields: CustomFieldDef[];
  onUpdateTask: (id: string, patch: Partial<TaskItem>) => void;
  onEditTask: (task: TaskItem) => void;
}) {
  const [sortBy, setSortBy] = useState<'title' | 'priority' | 'dueDate' | 'storyPoints' | 'status'>('dueDate');
  const [sortAsc, setSortAsc] = useState(true);

  const activeFields = customFields.filter((f) => !f.deleted).slice(0, 3);
  const taskById = useMemo(() => new Map(allTasks.map((t) => [t.id, t])), [allTasks]);

  const priorityRank: Record<TaskPriority, number> = { urgent: 0, high: 1, medium: 2, low: 3 };
  const sorted = useMemo(() => {
    const arr = [...tasks];
    arr.sort((a, b) => {
      let cmp = 0;
      if (sortBy === 'title') cmp = a.title.localeCompare(b.title);
      else if (sortBy === 'priority') cmp = priorityRank[a.priority] - priorityRank[b.priority];
      else if (sortBy === 'dueDate') cmp = (a.dueDate ?? '9999-99-99').localeCompare(b.dueDate ?? '9999-99-99');
      else if (sortBy === 'storyPoints') cmp = (b.storyPoints ?? 0) - (a.storyPoints ?? 0);
      else if (sortBy === 'status') cmp = a.status.localeCompare(b.status);
      return sortAsc ? cmp : -cmp;
    });
    return arr;
  }, [tasks, sortBy, sortAsc]);

  const toggleSort = (col: typeof sortBy) => {
    if (sortBy === col) setSortAsc(!sortAsc);
    else {
      setSortBy(col);
      setSortAsc(true);
    }
  };

  return (
    <div className="card" style={{ overflowX: 'auto', padding: 12 }}>
      <table className="cu-table">
        <thead>
          <tr>
            <th onClick={() => toggleSort('title')} style={{ cursor: 'pointer' }}>
              Công việc {sortBy === 'title' ? (sortAsc ? '↑' : '↓') : ''}
            </th>
            <th>Dự án / List</th>
            <th onClick={() => toggleSort('status')} style={{ cursor: 'pointer' }}>
              Trạng thái {sortBy === 'status' ? (sortAsc ? '↑' : '↓') : ''}
            </th>
            <th onClick={() => toggleSort('priority')} style={{ cursor: 'pointer' }}>
              Ưu tiên {sortBy === 'priority' ? (sortAsc ? '↑' : '↓') : ''}
            </th>
            <th onClick={() => toggleSort('dueDate')} style={{ cursor: 'pointer' }}>
              Lịch / Hạn chót {sortBy === 'dueDate' ? (sortAsc ? '↑' : '↓') : ''}
            </th>
            <th onClick={() => toggleSort('storyPoints')} style={{ cursor: 'pointer' }}>
              Points {sortBy === 'storyPoints' ? (sortAsc ? '↑' : '↓') : ''}
            </th>
            <th>Thời gian</th>
            <th>Phụ thuộc</th>
            {activeFields.map((cf) => (
              <th key={cf.id}>{cf.name}</th>
            ))}
          </tr>
        </thead>
        <tbody>
          {sorted.length === 0 && (
            <tr>
              <td colSpan={8 + activeFields.length} style={{ textAlign: 'center', color: 'var(--muted)', padding: 20 }}>
                Không có công việc nào khớp bộ lọc.
              </td>
            </tr>
          )}
          {sorted.map((t) => {
            const proj = t.projectId ? projectMap.get(t.projectId) : undefined;
            const openBlockers = (t.blockedBy ?? [])
              .map((bid) => taskById.get(bid))
              .filter((bt): bt is TaskItem => Boolean(bt && !bt.deleted && bt.status !== 'done'));
            return (
              <tr key={t.id}>
                <td>
                  <button
                    className="cu-link-btn"
                    onClick={() => onEditTask(t)}
                    style={{ textDecoration: t.status === 'done' ? 'line-through' : 'none' }}
                  >
                    {t.title}
                  </button>
                </td>
                <td>
                  {proj && (
                    <span className="tag" style={{ borderLeft: `3px solid ${proj.color}` }}>
                      {proj.name}
                      {t.listName ? ` / ${t.listName}` : ''}
                    </span>
                  )}
                </td>
                <td>
                  <select
                    className="cu-inline-select"
                    value={t.status}
                    onChange={(e) => onUpdateTask(t.id, { status: e.target.value as TaskStatus })}
                  >
                    <option value="todo">Chưa làm</option>
                    <option value="in_progress">Đang làm</option>
                    <option value="blocked">Đang vướng</option>
                    <option value="done">Hoàn thành</option>
                  </select>
                </td>
                <td>
                  <select
                    className="cu-inline-select"
                    value={t.priority}
                    onChange={(e) => onUpdateTask(t.id, { priority: e.target.value as TaskPriority })}
                  >
                    <option value="urgent">Khẩn cấp</option>
                    <option value="high">Cao</option>
                    <option value="medium">Trung bình</option>
                    <option value="low">Thấp</option>
                  </select>
                </td>
                <td style={{ fontSize: 12, whiteSpace: 'nowrap' }}>
                  {t.startDate ? `${t.startDate} → ` : ''}
                  {t.dueDate ?? t.scheduledDate ?? '—'}
                </td>
                <td style={{ textAlign: 'center', fontWeight: 600 }}>{t.storyPoints ?? 0}</td>
                <td style={{ fontSize: 12, whiteSpace: 'nowrap' }}>
                  {formatMinutes(t.actualMinutes ?? 0)} / {formatMinutes(t.estimatedMinutes ?? 30)}
                </td>
                <td style={{ fontSize: 12 }}>
                  {openBlockers.length > 0 ? (
                    <span className="tag" style={{ color: '#ef4444', borderColor: '#ef4444' }}>
                      🔒 Chặn ({openBlockers.length})
                    </span>
                  ) : (t.blockedBy?.length ?? 0) > 0 ? (
                    <span className="tag" style={{ color: '#10b981' }}>✓ Đã gỡ</span>
                  ) : (
                    '—'
                  )}
                </td>
                {activeFields.map((cf) => (
                  <td key={cf.id} style={{ fontSize: 12 }}>
                    {t.customFields?.[cf.id] || '—'}
                  </td>
                ))}
              </tr>
            );
          })}
        </tbody>
      </table>
    </div>
  );
}

// ============================================================================
// 3. CLICKUP GANTT / TIMELINE VIEW
// ============================================================================
export function GanttView({
  today,
  tasks,
  allTasks,
  projectMap,
  onEditTask,
}: {
  today: string;
  tasks: TaskItem[];
  allTasks: TaskItem[];
  projectMap: Map<string, Project>;
  onEditTask: (task: TaskItem) => void;
}) {
  const [offsetDays, setOffsetDays] = useState(-2);
  const windowDays = 14;
  const taskById = useMemo(() => new Map(allTasks.map((t) => [t.id, t])), [allTasks]);

  const addDaysIso = (base: string, d: number): string => {
    const [y, m, day] = base.split('-').map(Number);
    const dt = new Date(y, m - 1, day);
    dt.setDate(dt.getDate() + d);
    return `${dt.getFullYear()}-${String(dt.getMonth() + 1).padStart(2, '0')}-${String(dt.getDate()).padStart(2, '0')}`;
  };

  const days = useMemo(
    () => Array.from({ length: windowDays }, (_, i) => addDaysIso(today, offsetDays + i)),
    [today, offsetDays]
  );

  const scheduled = tasks.filter((t) => t.startDate || t.scheduledDate || t.dueDate);

  return (
    <div className="card" style={{ overflowX: 'auto' }}>
      <div className="card-header" style={{ marginBottom: 12 }}>
        <h3>Biểu đồ Gantt & Tiến độ ({days[0]} → {days[days.length - 1]})</h3>
        <div style={{ display: 'flex', gap: 6 }}>
          <button className="btn btn-sm" onClick={() => setOffsetDays((v) => v - 7)}>← Tuần trước</button>
          <button className="btn btn-sm" onClick={() => setOffsetDays(-2)}>Hôm nay</button>
          <button className="btn btn-sm" onClick={() => setOffsetDays((v) => v + 7)}>Tuần sau →</button>
        </div>
      </div>

      <div className="gantt-grid" style={{ gridTemplateColumns: `220px repeat(${windowDays}, minmax(44px, 1fr))` }}>
        <div className="gantt-head gantt-sticky">Công việc</div>
        {days.map((d) => (
          <div key={d} className={`gantt-head ${d === today ? 'today' : ''}`}>
            {d.slice(5)}
          </div>
        ))}

        {scheduled.length === 0 && (
          <div style={{ gridColumn: `1 / span ${windowDays + 1}`, padding: 20, color: 'var(--muted)' }}>
            Chưa có công việc nào được gán ngày bắt đầu/hạn chót để hiển thị trên Gantt.
          </div>
        )}

        {scheduled.map((t) => {
          const proj = t.projectId ? projectMap.get(t.projectId) : undefined;
          const start = t.startDate ?? t.scheduledDate ?? t.dueDate!;
          const end = t.dueDate ?? t.scheduledDate ?? start;
          const normStart = start <= end ? start : end;
          const normEnd = end >= start ? end : start;
          const hasBlocker = (t.blockedBy ?? []).some((bid) => {
            const bt = taskById.get(bid);
            return bt && !bt.deleted && bt.status !== 'done';
          });

          return (
            <React.Fragment key={t.id}>
              <div className="gantt-label gantt-sticky" onClick={() => onEditTask(t)} title={t.title}>
                <span
                  style={{
                    width: 8,
                    height: 8,
                    borderRadius: '50%',
                    background: proj?.color ?? '#2563eb',
                    flexShrink: 0,
                  }}
                />
                <span style={{ overflow: 'hidden', textOverflow: 'ellipsis', whiteSpace: 'nowrap' }}>
                  {hasBlocker ? '🔒 ' : ''}
                  {t.title}
                </span>
              </div>
              {days.map((d) => {
                const inRange = d >= normStart && d <= normEnd;
                const isStart = d === normStart;
                const isEnd = d === normEnd;
                return (
                  <div key={d} className={`gantt-cell ${d === today ? 'today' : ''}`}>
                    {inRange && (
                      <div
                        className="gantt-bar"
                        onClick={() => onEditTask(t)}
                        title={`${t.title} (${normStart} → ${normEnd}, ${t.progress}%)`}
                        style={{
                          background:
                            t.status === 'done'
                              ? '#10b981'
                              : hasBlocker || t.status === 'blocked'
                              ? '#ef4444'
                              : proj?.color ?? '#2563eb',
                          borderRadius: `${isStart ? 6 : 0}px ${isEnd ? 6 : 0}px ${isEnd ? 6 : 0}px ${isStart ? 6 : 0}px`,
                        }}
                      >
                        {isStart ? `${t.progress}%` : ''}
                      </div>
                    )}
                  </div>
                );
              })}
            </React.Fragment>
          );
        })}
      </div>
    </div>
  );
}

// ============================================================================
// 4. CLICKUP CALENDAR MONTH VIEW
// ============================================================================
export function CalendarMonthView({
  today,
  tasks,
  projectMap,
  onEditTask,
}: {
  today: string;
  tasks: TaskItem[];
  projectMap: Map<string, Project>;
  onEditTask: (task: TaskItem) => void;
}) {
  const [yearMonth, setYearMonth] = useState(() => {
    const [y, m] = today.split('-').map(Number);
    return { y, m };
  });

  const shiftMonth = (delta: number) => {
    setYearMonth(({ y, m }) => {
      const dt = new Date(y, m - 1 + delta, 1);
      return { y: dt.getFullYear(), m: dt.getMonth() + 1 };
    });
  };

  const cells = useMemo(() => {
    const first = new Date(yearMonth.y, yearMonth.m - 1, 1);
    const startWeekday = (first.getDay() + 6) % 7; // Mon=0..Sun=6
    const daysInMonth = new Date(yearMonth.y, yearMonth.m, 0).getDate();
    const list: Array<{ iso: string | null; day: number | null }> = [];
    for (let i = 0; i < startWeekday; i++) list.push({ iso: null, day: null });
    for (let d = 1; d <= daysInMonth; d++) {
      const iso = `${yearMonth.y}-${String(yearMonth.m).padStart(2, '0')}-${String(d).padStart(2, '0')}`;
      list.push({ iso, day: d });
    }
    return list;
  }, [yearMonth]);

  return (
    <div className="card">
      <div className="card-header">
        <h3>
          <Calendar size={16} style={{ verticalAlign: 'middle', marginRight: 6 }} />
          Lịch tháng {yearMonth.m}/{yearMonth.y}
        </h3>
        <div style={{ display: 'flex', gap: 6 }}>
          <button className="btn btn-sm" onClick={() => shiftMonth(-1)}>← Tháng trước</button>
          <button
            className="btn btn-sm"
            onClick={() => {
              const [y, m] = today.split('-').map(Number);
              setYearMonth({ y, m });
            }}
          >
            Tháng này
          </button>
          <button className="btn btn-sm" onClick={() => shiftMonth(1)}>Tháng sau →</button>
        </div>
      </div>

      <div className="cal-grid">
        {['T2', 'T3', 'T4', 'T5', 'T6', 'T7', 'CN'].map((w) => (
          <div key={w} className="cal-dow">{w}</div>
        ))}
        {cells.map((cell, idx) => {
          if (!cell.iso) return <div key={idx} className="cal-cell empty" />;
          const dayTasks = tasks.filter((t) => t.dueDate === cell.iso || t.scheduledDate === cell.iso);
          return (
            <div key={cell.iso} className={`cal-cell ${cell.iso === today ? 'today' : ''}`}>
              <div className="cal-day-num">{cell.day}</div>
              <div className="cal-items">
                {dayTasks.slice(0, 4).map((t) => {
                  const proj = t.projectId ? projectMap.get(t.projectId) : undefined;
                  return (
                    <div
                      key={t.id}
                      className="cal-pill"
                      style={{
                        borderLeftColor: t.status === 'done' ? '#10b981' : proj?.color ?? '#2563eb',
                        opacity: t.status === 'done' ? 0.6 : 1,
                      }}
                      onClick={() => onEditTask(t)}
                      title={t.title}
                    >
                      {t.title}
                    </div>
                  );
                })}
                {dayTasks.length > 4 && (
                  <div style={{ fontSize: 11, color: 'var(--muted)' }}>+{dayTasks.length - 4} việc nữa</div>
                )}
              </div>
            </div>
          );
        })}
      </div>
    </div>
  );
}

// ============================================================================
// 5. CLICKUP GOALS & OKRs VIEW
// ============================================================================
export function GoalsOkrsView({
  workspace,
  onSaveWorkspace,
  onFlash,
}: {
  workspace: WorkspaceData;
  onSaveWorkspace: (next: WorkspaceData) => Promise<void>;
  onFlash: (msg: string) => void;
}) {
  const [title, setTitle] = useState('');
  const [desc, setDesc] = useState('');
  const [dueDate, setDueDate] = useState('');
  const [spaceId, setSpaceId] = useState('');
  const [targetTitle, setTargetTitle] = useState<Record<string, string>>({});
  const [targetVal, setTargetVal] = useState<Record<string, string>>({});
  const [targetType, setTargetType] = useState<Record<string, GoalTargetType>>({});

  const activeGoals = (workspace.goals ?? []).filter((g) => !g.deleted);
  const activeSpaces = (workspace.spaces ?? []).filter((s) => !s.deleted);
  const activeTasks = workspace.tasks.filter((t) => !t.deleted);

  const computeTargetPct = (tg: GoalTarget): number => {
    if (tg.type === 'tasks') {
      const linked = (tg.linkedTaskIds ?? [])
        .map((id) => activeTasks.find((t) => t.id === id))
        .filter((t): t is TaskItem => Boolean(t));
      if (linked.length === 0) return 0;
      return Math.round((linked.filter((t) => t.status === 'done').length / linked.length) * 100);
    }
    if (tg.type === 'boolean') return tg.currentValue >= 1 ? 100 : 0;
    return Math.min(100, Math.round((tg.currentValue / Math.max(1, tg.targetValue)) * 100));
  };

  const handleAddGoal = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!title.trim()) return;
    const now = new Date().toISOString();
    const g: Goal = {
      id: `goal-${Date.now()}`,
      title: title.trim(),
      description: desc.trim(),
      spaceId: spaceId || null,
      dueDate: dueDate || null,
      color: '#7C3AED',
      targets: [],
      updatedAt: now,
      deleted: false,
    };
    await onSaveWorkspace({ ...workspace, updatedAt: now, goals: [g, ...(workspace.goals ?? [])] });
    setTitle('');
    setDesc('');
    setDueDate('');
    onFlash('Đã tạo Mục tiêu OKR mới.');
  };

  const handleAddTarget = async (goalId: string) => {
    const tName = (targetTitle[goalId] ?? '').trim();
    if (!tName) return;
    const type = targetType[goalId] ?? 'number';
    const maxVal = Number(targetVal[goalId]) || (type === 'boolean' ? 1 : 100);
    const now = new Date().toISOString();
    const newTarget: GoalTarget = {
      id: `kr-${Date.now()}`,
      title: tName,
      type,
      currentValue: 0,
      targetValue: maxVal,
      unit: type === 'currency' ? 'VNĐ' : '',
      linkedTaskIds: [],
    };
    await onSaveWorkspace({
      ...workspace,
      updatedAt: now,
      goals: (workspace.goals ?? []).map((g) =>
        g.id === goalId ? { ...g, targets: [...g.targets, newTarget], updatedAt: now } : g
      ),
    });
    setTargetTitle((p) => ({ ...p, [goalId]: '' }));
    onFlash('Đã thêm chỉ số Key Result.');
  };

  const updateTargetValue = async (goalId: string, tgId: string, currentValue: number) => {
    const now = new Date().toISOString();
    await onSaveWorkspace({
      ...workspace,
      updatedAt: now,
      goals: (workspace.goals ?? []).map((g) =>
        g.id === goalId
          ? {
              ...g,
              targets: g.targets.map((tg) => (tg.id === tgId ? { ...tg, currentValue } : tg)),
              updatedAt: now,
            }
          : g
      ),
    });
  };

  const deleteGoal = async (goalId: string) => {
    const now = new Date().toISOString();
    await onSaveWorkspace({
      ...workspace,
      updatedAt: now,
      goals: (workspace.goals ?? []).map((g) => (g.id === goalId ? { ...g, deleted: true, updatedAt: now } : g)),
    });
    onFlash('Đã xóa mục tiêu.');
  };

  return (
    <>
      <div className="page-header">
        <div>
          <h2><Target size={20} style={{ verticalAlign: 'middle', marginRight: 8 }} />Mục tiêu & OKRs (ClickUp Goals)</h2>
          <p>Thiết lập mục tiêu quý/năm, theo dõi các chỉ số then chốt (Key Results) và tự động tổng hợp tiến độ.</p>
        </div>
      </div>

      <form className="card" onSubmit={handleAddGoal}>
        <div className="form-grid">
          <div className="field">
            <label>Tên Mục tiêu (Objective)</label>
            <input required value={title} onChange={(e) => setTitle(e.target.value)} placeholder="VD: Hoàn thành bàn giao hệ thống ERP Q1" />
          </div>
          <div className="field">
            <label>Không gian (Space)</label>
            <select value={spaceId} onChange={(e) => setSpaceId(e.target.value)}>
              <option value="">Toàn bộ Workspace</option>
              {activeSpaces.map((s) => (
                <option key={s.id} value={s.id}>{s.icon} {s.name}</option>
              ))}
            </select>
          </div>
          <div className="field">
            <label>Hạn mục tiêu</label>
            <input type="date" value={dueDate} onChange={(e) => setDueDate(e.target.value)} />
          </div>
          <div className="field">
            <label>Mô tả ngắn</label>
            <input value={desc} onChange={(e) => setDesc(e.target.value)} placeholder="Tiêu chí thành công..." />
          </div>
        </div>
        <button type="submit" className="btn btn-primary btn-sm"><Plus size={14} /> Tạo Mục tiêu</button>
      </form>

      <div className="projects-grid">
        {activeGoals.length === 0 && (
          <div className="card"><p style={{ color: 'var(--muted)' }}>Chưa có Mục tiêu OKR nào. Hãy tạo mục tiêu đầu tiên ở trên!</p></div>
        )}
        {activeGoals.map((g) => {
          const avgPct =
            g.targets.length === 0
              ? 0
              : Math.round(g.targets.reduce((acc, tg) => acc + computeTargetPct(tg), 0) / g.targets.length);
          return (
            <div key={g.id} className="card" style={{ borderTop: `4px solid ${g.color}` }}>
              <div className="card-header">
                <div>
                  <h3 style={{ margin: 0 }}>{g.title}</h3>
                  {g.description && <div style={{ fontSize: 12.5, color: 'var(--muted)' }}>{g.description}</div>}
                  {g.dueDate && <div style={{ fontSize: 12, color: 'var(--primary)' }}>Hạn: {g.dueDate}</div>}
                </div>
                <div style={{ display: 'flex', alignItems: 'center', gap: 8 }}>
                  <strong style={{ fontSize: 18, color: avgPct >= 100 ? '#10b981' : 'var(--primary)' }}>{avgPct}%</strong>
                  <button className="btn btn-danger btn-sm" onClick={() => deleteGoal(g.id)}><Trash2 size={12} /></button>
                </div>
              </div>

              <div className="progress-bar" style={{ marginBottom: 12 }}>
                <div className="progress-fill" style={{ width: `${avgPct}%`, background: avgPct >= 100 ? '#10b981' : g.color }} />
              </div>

              <div style={{ display: 'flex', flexDirection: 'column', gap: 8, marginBottom: 12 }}>
                {g.targets.map((tg) => {
                  const pct = computeTargetPct(tg);
                  return (
                    <div key={tg.id} style={{ padding: 8, borderRadius: 8, background: 'var(--row-bg)' }}>
                      <div style={{ display: 'flex', justifyContent: 'space-between', fontSize: 13, marginBottom: 4 }}>
                        <strong>{tg.title}</strong>
                        <span>{pct}%</span>
                      </div>
                      <div style={{ display: 'flex', alignItems: 'center', gap: 8, fontSize: 12 }}>
                        {tg.type === 'boolean' ? (
                          <label style={{ display: 'flex', alignItems: 'center', gap: 6 }}>
                            <input
                              type="checkbox"
                              checked={tg.currentValue >= 1}
                              onChange={(e) => updateTargetValue(g.id, tg.id, e.target.checked ? 1 : 0)}
                            />
                            Đã đạt mục tiêu
                          </label>
                        ) : (
                          <>
                            <input
                              type="number"
                              style={{ width: 90, padding: '3px 6px' }}
                              value={tg.currentValue}
                              onChange={(e) => updateTargetValue(g.id, tg.id, Number(e.target.value) || 0)}
                            />
                            <span>/ {tg.targetValue} {tg.unit}</span>
                          </>
                        )}
                      </div>
                    </div>
                  );
                })}
              </div>

              <div style={{ display: 'flex', gap: 6, flexWrap: 'wrap' }}>
                <input
                  style={{ flex: 1, minWidth: 140 }}
                  placeholder="Thêm Key Result..."
                  value={targetTitle[g.id] ?? ''}
                  onChange={(e) => setTargetTitle((p) => ({ ...p, [g.id]: e.target.value }))}
                />
                <select
                  value={targetType[g.id] ?? 'number'}
                  onChange={(e) => setTargetType((p) => ({ ...p, [g.id]: e.target.value as GoalTargetType }))}
                >
                  <option value="number">Số lượng</option>
                  <option value="currency">Tiền (VNĐ)</option>
                  <option value="boolean">Đạt / Chưa</option>
                </select>
                <input
                  type="number"
                  style={{ width: 80 }}
                  placeholder="Đích"
                  value={targetVal[g.id] ?? '100'}
                  onChange={(e) => setTargetVal((p) => ({ ...p, [g.id]: e.target.value }))}
                />
                <button type="button" className="btn btn-sm" onClick={() => handleAddTarget(g.id)}>+ KR</button>
              </div>
            </div>
          );
        })}
      </div>
    </>
  );
}

// ============================================================================
// 6. CLICKUP DOCS / WIKI VIEW
// ============================================================================
export function DocsWikiView({
  workspace,
  onSaveWorkspace,
  onFlash,
}: {
  workspace: WorkspaceData;
  onSaveWorkspace: (next: WorkspaceData) => Promise<void>;
  onFlash: (msg: string) => void;
}) {
  const activeDocs = (workspace.docs ?? [])
    .filter((d) => !d.deleted)
    .sort((a, b) => Number(Boolean(b.pinned)) - Number(Boolean(a.pinned)) || b.updatedAt.localeCompare(a.updatedAt));
  const activeProjects = workspace.projects.filter((p) => !p.deleted);

  const [selectedId, setSelectedId] = useState<string | null>(activeDocs[0]?.id ?? null);
  const [search, setSearch] = useState('');

  const filteredDocs = activeDocs.filter(
    (d) =>
      !search.trim() ||
      d.title.toLowerCase().includes(search.toLowerCase()) ||
      d.content.toLowerCase().includes(search.toLowerCase())
  );

  const current = activeDocs.find((d) => d.id === selectedId) ?? filteredDocs[0] ?? null;

  const createDoc = async () => {
    const now = new Date().toISOString();
    const doc: DocPage = {
      id: `doc-${Date.now()}`,
      title: 'Tài liệu mới (SOP / Wiki)',
      content: '# Tiêu đề tài liệu\n\n- Mục tiêu:\n- Quy trình thực hiện:\n- Ghi chú quan trọng:\n',
      projectId: null,
      pinned: false,
      tags: [],
      updatedAt: now,
      deleted: false,
    };
    await onSaveWorkspace({ ...workspace, updatedAt: now, docs: [doc, ...(workspace.docs ?? [])] });
    setSelectedId(doc.id);
    onFlash('Đã tạo trang tài liệu Wiki mới.');
  };

  const updateDoc = async (id: string, patch: Partial<DocPage>) => {
    const now = new Date().toISOString();
    await onSaveWorkspace({
      ...workspace,
      updatedAt: now,
      docs: (workspace.docs ?? []).map((d) => (d.id === id ? { ...d, ...patch, updatedAt: now } : d)),
    });
  };

  return (
    <>
      <div className="page-header">
        <div>
          <h2><BookMarked size={20} style={{ verticalAlign: 'middle', marginRight: 8 }} />Kho tài liệu & Wiki (ClickUp Docs)</h2>
          <p>Lưu trữ SOP, kiến thức dự án, ghi chú dài hạn dạng Markdown — đồng bộ Cloud-First trên Windows & Android.</p>
        </div>
        <button className="btn btn-primary" onClick={createDoc}><FilePlus2 size={15} /> Tạo tài liệu mới</button>
      </div>

      <div className="docs-layout">
        <div className="card docs-sidebar">
          <div style={{ display: 'flex', alignItems: 'center', gap: 6, marginBottom: 10 }}>
            <Search size={14} />
            <input
              placeholder="Tìm tài liệu..."
              value={search}
              onChange={(e) => setSearch(e.target.value)}
              style={{ width: '100%' }}
            />
          </div>
          {filteredDocs.length === 0 && <p style={{ fontSize: 13, color: 'var(--muted)' }}>Chưa có tài liệu nào.</p>}
          {filteredDocs.map((d) => (
            <div
              key={d.id}
              className={`doc-item ${current?.id === d.id ? 'active' : ''}`}
              onClick={() => setSelectedId(d.id)}
            >
              <div style={{ fontWeight: 600, fontSize: 13.5 }}>
                {d.pinned ? '📌 ' : ''}
                {d.title}
              </div>
              <div style={{ fontSize: 11, color: 'var(--muted)' }}>
                {new Date(d.updatedAt).toLocaleDateString('vi-VN')}
              </div>
            </div>
          ))}
        </div>

        <div className="card" style={{ flex: 1 }}>
          {!current ? (
            <p style={{ color: 'var(--muted)' }}>Chọn một tài liệu bên trái hoặc bấm "Tạo tài liệu mới".</p>
          ) : (
            <div style={{ display: 'flex', flexDirection: 'column', gap: 10 }}>
              <div style={{ display: 'flex', gap: 8, alignItems: 'center' }}>
                <input
                  style={{ flex: 1, fontSize: 18, fontWeight: 700 }}
                  value={current.title}
                  onChange={(e) => updateDoc(current.id, { title: e.target.value })}
                />
                <select
                  value={current.projectId ?? ''}
                  onChange={(e) => updateDoc(current.id, { projectId: e.target.value || null })}
                >
                  <option value="">Tài liệu chung</option>
                  {activeProjects.map((p) => (
                    <option key={p.id} value={p.id}>{p.name}</option>
                  ))}
                </select>
                <button
                  className={`btn btn-sm ${current.pinned ? 'btn-primary' : ''}`}
                  onClick={() => updateDoc(current.id, { pinned: !current.pinned })}
                >
                  <Pin size={13} /> {current.pinned ? 'Đã ghim' : 'Ghim'}
                </button>
                <button
                  className="btn btn-danger btn-sm"
                  onClick={() => {
                    updateDoc(current.id, { deleted: true });
                    setSelectedId(null);
                    onFlash('Đã xóa tài liệu.');
                  }}
                >
                  <Trash2 size={13} />
                </button>
              </div>
              <textarea
                style={{ minHeight: 420, fontFamily: 'monospace', fontSize: 13.5, lineHeight: 1.6 }}
                value={current.content}
                onChange={(e) => updateDoc(current.id, { content: e.target.value })}
                placeholder="Viết nội dung Markdown tại đây..."
              />
            </div>
          )}
        </div>
      </div>
    </>
  );
}

// ============================================================================
// 7. CLICKUP SPRINTS & STORY POINTS VIEW
// ============================================================================
export function SprintsView({
  today,
  workspace,
  projectMap,
  onSaveWorkspace,
  onEditTask,
  onFlash,
}: {
  today: string;
  workspace: WorkspaceData;
  projectMap: Map<string, Project>;
  onSaveWorkspace: (next: WorkspaceData) => Promise<void>;
  onEditTask: (task: TaskItem) => void;
  onFlash: (msg: string) => void;
}) {
  const [name, setName] = useState('');
  const [goal, setGoal] = useState('');
  const [startDate, setStartDate] = useState(today);
  const [endDate, setEndDate] = useState(today);

  const activeSprints = (workspace.sprints ?? []).filter((s) => !s.deleted);
  const activeTasks = workspace.tasks.filter((t) => !t.deleted);

  const createSprint = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!name.trim()) return;
    const now = new Date().toISOString();
    const sp: Sprint = {
      id: `sprint-${Date.now()}`,
      name: name.trim(),
      goal: goal.trim(),
      startDate,
      endDate,
      status: 'active',
      updatedAt: now,
      deleted: false,
    };
    await onSaveWorkspace({ ...workspace, updatedAt: now, sprints: [sp, ...(workspace.sprints ?? [])] });
    setName('');
    setGoal('');
    onFlash('Đã tạo Sprint mới.');
  };

  const setSprintStatus = async (id: string, status: SprintStatus) => {
    const now = new Date().toISOString();
    await onSaveWorkspace({
      ...workspace,
      updatedAt: now,
      sprints: (workspace.sprints ?? []).map((s) => (s.id === id ? { ...s, status, updatedAt: now } : s)),
    });
  };

  return (
    <>
      <div className="page-header">
        <div>
          <h2><GitBranch size={20} style={{ verticalAlign: 'middle', marginRight: 8 }} />Quản lý Sprint & Story Points</h2>
          <p>Chia chu kỳ làm việc theo Sprint (1–2 tuần), đo vận tốc hoàn thành (Velocity) theo điểm Story Points.</p>
        </div>
      </div>

      <form className="card" onSubmit={createSprint}>
        <div className="form-grid">
          <div className="field">
            <label>Tên Sprint</label>
            <input required value={name} onChange={(e) => setName(e.target.value)} placeholder="VD: Sprint 12 — Hoàn thiện Module Báo cáo" />
          </div>
          <div className="field">
            <label>Mục tiêu Sprint</label>
            <input value={goal} onChange={(e) => setGoal(e.target.value)} placeholder="Kết quả bàn giao cuối Sprint..." />
          </div>
          <div className="field">
            <label>Ngày bắt đầu</label>
            <input type="date" value={startDate} onChange={(e) => setStartDate(e.target.value)} />
          </div>
          <div className="field">
            <label>Ngày kết thúc</label>
            <input type="date" value={endDate} onChange={(e) => setEndDate(e.target.value)} />
          </div>
        </div>
        <button type="submit" className="btn btn-primary btn-sm"><Plus size={14} /> Tạo Sprint</button>
      </form>

      <div className="task-list">
        {activeSprints.length === 0 && (
          <div className="card"><p style={{ color: 'var(--muted)' }}>Chưa có Sprint nào. Tạo Sprint mới rồi gán công việc vào Sprint trong cửa sổ Sửa công việc.</p></div>
        )}
        {activeSprints.map((sp) => {
          const spTasks = activeTasks.filter((t) => t.sprintId === sp.id);
          const totalPts = spTasks.reduce((a, t) => a + (t.storyPoints ?? 0), 0);
          const donePts = spTasks.filter((t) => t.status === 'done').reduce((a, t) => a + (t.storyPoints ?? 0), 0);
          const pct = totalPts > 0 ? Math.round((donePts / totalPts) * 100) : spTasks.length > 0 ? Math.round((spTasks.filter((t) => t.status === 'done').length / spTasks.length) * 100) : 0;

          return (
            <div key={sp.id} className="card">
              <div className="card-header">
                <div>
                  <h3 style={{ margin: 0 }}>{sp.name}</h3>
                  <div style={{ fontSize: 12.5, color: 'var(--muted)' }}>
                    {sp.startDate} → {sp.endDate} {sp.goal ? `• ${sp.goal}` : ''}
                  </div>
                </div>
                <div style={{ display: 'flex', alignItems: 'center', gap: 8 }}>
                  <span className="tag" style={{ color: 'var(--primary)', fontWeight: 700 }}>
                    ⚡ {donePts}/{totalPts} pts ({pct}%)
                  </span>
                  <select value={sp.status} onChange={(e) => setSprintStatus(sp.id, e.target.value as SprintStatus)}>
                    <option value="planned">Kế hoạch</option>
                    <option value="active">Đang chạy</option>
                    <option value="completed">Đã kết thúc</option>
                  </select>
                </div>
              </div>
              <div className="progress-bar" style={{ marginBottom: 10 }}>
                <div className="progress-fill" style={{ width: `${pct}%`, background: '#2563eb' }} />
              </div>
              <SprintBurndownChart sprint={sp} tasks={activeTasks} />
              {spTasks.length === 0 ? (
                <div style={{ fontSize: 13, color: 'var(--muted)' }}>Chưa có công việc nào được gán vào Sprint này.</div>
              ) : (
                <div className="task-list">
                  {spTasks.map((t) => {
                    const proj = t.projectId ? projectMap.get(t.projectId) : undefined;
                    return (
                      <div
                        key={t.id}
                        style={{
                          display: 'flex',
                          alignItems: 'center',
                          justifyContent: 'space-between',
                          padding: '8px 10px',
                          borderRadius: 8,
                          background: 'var(--row-bg)',
                          cursor: 'pointer',
                        }}
                        onClick={() => onEditTask(t)}
                      >
                        <span>
                          {t.status === 'done' ? '✅ ' : '⬜ '}
                          {t.title}
                        </span>
                        <div style={{ display: 'flex', gap: 6 }}>
                          {proj && <span className="tag">{proj.name}</span>}
                          <span className="tag">{t.storyPoints ?? 0} pts</span>
                        </div>
                      </div>
                    );
                  })}
                </div>
              )}
            </div>
          );
        })}
      </div>
    </>
  );
}

// ============================================================================
// 8. CLICKUP AUTOMATIONS, TEMPLATES, SPACES & CUSTOM FIELDS HUB
// ============================================================================
export function ClickUpAutomationHub({
  today,
  workspace,
  onSaveWorkspace,
  onFlash,
}: {
  today: string;
  workspace: WorkspaceData;
  onSaveWorkspace: (next: WorkspaceData) => Promise<void>;
  onFlash: (msg: string) => void;
}) {
  const [subTab, setSubTab] = useState<'automations' | 'templates' | 'spaces' | 'fields' | 'timesheet'>('automations');

  // Automation form
  const [autoName, setAutoName] = useState('');
  const [autoTrigger, setAutoTrigger] = useState<AutomationTrigger>('status_changed');
  const [autoTriggerVal, setAutoTriggerVal] = useState('blocked');
  const [autoAction, setAutoAction] = useState<AutomationAction>('add_tag');
  const [autoActionVal, setAutoActionVal] = useState('#cần-gỡ-vướng');

  // Template form
  const [tplName, setTplName] = useState('');
  const [tplTitle, setTplTitle] = useState('');
  const [tplSubtasks, setTplSubtasks] = useState('');
  const [tplMin, setTplMin] = useState(45);

  // Space form
  const [spName, setSpName] = useState('');
  const [spIcon, setSpIcon] = useState('💼');
  const [spColor, setSpColor] = useState('#2563EB');

  // Custom field form
  const [cfName, setCfName] = useState('');
  const [cfType, setCfType] = useState<CustomFieldType>('text');
  const [cfOptions, setCfOptions] = useState('');

  // Manual time entry form
  const [teTaskId, setTeTaskId] = useState(workspace.tasks.find((t) => !t.deleted)?.id ?? '');
  const [teMinutes, setTeMinutes] = useState(30);
  const [teNote, setTeNote] = useState('');

  const activeAutomations = (workspace.automations ?? []).filter((a) => !a.deleted);
  const activeTemplates = (workspace.templates ?? []).filter((t) => !t.deleted);
  const activeSpaces = (workspace.spaces ?? []).filter((s) => !s.deleted);
  const activeFields = (workspace.customFields ?? []).filter((f) => !f.deleted);
  const activeTasks = workspace.tasks.filter((t) => !t.deleted);
  const timeEntries = workspace.timeEntries ?? [];

  const addAutomation = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!autoName.trim()) return;
    const now = new Date().toISOString();
    const rule: AutomationRule = {
      id: `auto-${Date.now()}`,
      name: autoName.trim(),
      enabled: true,
      trigger: autoTrigger,
      triggerValue: autoTriggerVal,
      action: autoAction,
      actionValue: autoActionVal,
      updatedAt: now,
      deleted: false,
    };
    await onSaveWorkspace({ ...workspace, updatedAt: now, automations: [rule, ...(workspace.automations ?? [])] });
    setAutoName('');
    onFlash('Đã thêm quy tắc tự động hóa mới.');
  };

  const addTemplate = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!tplName.trim() || !tplTitle.trim()) return;
    const now = new Date().toISOString();
    const tpl: TaskTemplate = {
      id: `tpl-${Date.now()}`,
      name: tplName.trim(),
      defaultTitle: tplTitle.trim(),
      defaultNotes: '',
      defaultPriority: 'medium',
      defaultEstimatedMinutes: tplMin,
      defaultStoryPoints: 2,
      defaultTags: [],
      defaultSubtasks: tplSubtasks.split('\n').map((s) => s.trim()).filter(Boolean),
      updatedAt: now,
      deleted: false,
    };
    await onSaveWorkspace({ ...workspace, updatedAt: now, templates: [tpl, ...(workspace.templates ?? [])] });
    setTplName('');
    setTplTitle('');
    setTplSubtasks('');
    onFlash('Đã lưu mẫu công việc mới.');
  };

  const spawnFromTemplate = async (tpl: TaskTemplate) => {
    const now = new Date().toISOString();
    const task: TaskItem = {
      id: `task-${Date.now()}`,
      projectId: workspace.projects.find((p) => !p.deleted)?.id ?? 'personal',
      title: tpl.defaultTitle,
      notes: tpl.defaultNotes,
      status: 'todo',
      priority: tpl.defaultPriority,
      progress: 0,
      startDate: today,
      scheduledDate: today,
      dueDate: null,
      estimatedMinutes: tpl.defaultEstimatedMinutes,
      actualMinutes: 0,
      storyPoints: tpl.defaultStoryPoints ?? 0,
      tags: tpl.defaultTags,
      subtasks: tpl.defaultSubtasks.map((s, idx) => ({ id: `sub-${Date.now()}-${idx}`, title: s, done: false })),
      rescheduleHistory: [],
      createdAt: now,
      updatedAt: now,
      deleted: false,
    };
    await onSaveWorkspace({ ...workspace, updatedAt: now, tasks: [task, ...workspace.tasks] });
    onFlash(`Đã tạo công việc từ mẫu "${tpl.name}"!`);
  };

  const addSpace = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!spName.trim()) return;
    const now = new Date().toISOString();
    const sp: Space = {
      id: `space-${Date.now()}`,
      name: spName.trim(),
      icon: spIcon || '📁',
      color: spColor,
      description: '',
      updatedAt: now,
      deleted: false,
    };
    await onSaveWorkspace({ ...workspace, updatedAt: now, spaces: [...(workspace.spaces ?? []), sp] });
    setSpName('');
    onFlash('Đã tạo Space mới.');
  };

  const addCustomField = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!cfName.trim()) return;
    const now = new Date().toISOString();
    const cf: CustomFieldDef = {
      id: `cf-${Date.now()}`,
      name: cfName.trim(),
      type: cfType,
      options: cfType === 'dropdown' ? cfOptions.split(',').map((s) => s.trim()).filter(Boolean) : undefined,
      projectId: null,
      updatedAt: now,
      deleted: false,
    };
    await onSaveWorkspace({ ...workspace, updatedAt: now, customFields: [...(workspace.customFields ?? []), cf] });
    setCfName('');
    setCfOptions('');
    onFlash('Đã thêm Trường tùy chỉnh mới.');
  };

  const addTimeEntry = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!teTaskId || teMinutes <= 0) return;
    const now = new Date().toISOString();
    const entry: TimeEntry = {
      id: `te-${Date.now()}`,
      taskId: teTaskId,
      date: today,
      minutes: teMinutes,
      note: teNote.trim(),
      createdAt: now,
    };
    await onSaveWorkspace({
      ...workspace,
      updatedAt: now,
      timeEntries: [entry, ...timeEntries],
      tasks: workspace.tasks.map((t) =>
        t.id === teTaskId ? { ...t, actualMinutes: (t.actualMinutes ?? 0) + teMinutes, updatedAt: now } : t
      ),
    });
    setTeNote('');
    onFlash(`Đã chấm công ${teMinutes} phút.`);
  };

  return (
    <>
      <div className="page-header">
        <div>
          <h2><Sparkles size={20} style={{ verticalAlign: 'middle', marginRight: 8 }} />ClickUp Hub — Tự động hóa, Mẫu, Spaces & Timesheet</h2>
          <p>Quản trị đầy đủ hệ sinh thái mở rộng: Automations, Templates, Không gian (Spaces), Trường tùy chỉnh & Bảng chấm công.</p>
        </div>
      </div>

      <div className="toolbar" style={{ marginBottom: 14 }}>
        {([
          ['automations', `⚡ Tự động hóa (${activeAutomations.length})`],
          ['templates', `📋 Mẫu việc (${activeTemplates.length})`],
          ['spaces', `🗂 Spaces (${activeSpaces.length})`],
          ['fields', `🧩 Trường tùy chỉnh (${activeFields.length})`],
          ['timesheet', `⏱ Timesheet (${timeEntries.length})`],
        ] as const).map(([key, label]) => (
          <button key={key} className={`chip ${subTab === key ? 'active' : ''}`} onClick={() => setSubTab(key)}>
            {label}
          </button>
        ))}
      </div>

      {subTab === 'automations' && (
        <>
          <form className="card" onSubmit={addAutomation}>
            <div className="form-grid">
              <div className="field">
                <label>Tên quy tắc</label>
                <input required value={autoName} onChange={(e) => setAutoName(e.target.value)} placeholder="VD: Khi ưu tiên Khẩn cấp → gắn tag #ưu-tiên" />
              </div>
              <div className="field">
                <label>Khi (Trigger)</label>
                <select value={autoTrigger} onChange={(e) => setAutoTrigger(e.target.value as AutomationTrigger)}>
                  <option value="status_changed">Trạng thái đổi sang...</option>
                  <option value="priority_changed">Ưu tiên đổi sang...</option>
                  <option value="all_subtasks_done">Hoàn thành tất cả việc con</option>
                  <option value="task_created">Khi tạo công việc mới</option>
                </select>
              </div>
              <div className="field">
                <label>Giá trị điều kiện</label>
                <input value={autoTriggerVal} onChange={(e) => setAutoTriggerVal(e.target.value)} placeholder="blocked / done / urgent..." />
              </div>
              <div className="field">
                <label>Thì thực hiện (Action)</label>
                <select value={autoAction} onChange={(e) => setAutoAction(e.target.value as AutomationAction)}>
                  <option value="add_tag">Gắn thẻ #tag</option>
                  <option value="set_priority">Đổi mức ưu tiên</option>
                  <option value="set_status">Đổi trạng thái</option>
                  <option value="add_comment">Ghi nhật ký bình luận</option>
                </select>
              </div>
              <div className="field">
                <label>Giá trị hành động</label>
                <input value={autoActionVal} onChange={(e) => setAutoActionVal(e.target.value)} placeholder="#cần-gỡ-vướng / urgent / done..." />
              </div>
            </div>
            <button type="submit" className="btn btn-primary btn-sm"><Zap size={14} /> Thêm quy tắc</button>
          </form>

          <div className="card">
            <div className="task-list">
              {activeAutomations.map((a) => (
                <div key={a.id} style={{ display: 'flex', alignItems: 'center', justifyContent: 'space-between', padding: 10, borderRadius: 8, background: 'var(--row-bg)' }}>
                  <div>
                    <strong>{a.name}</strong>
                    <div style={{ fontSize: 12, color: 'var(--muted)' }}>
                      IF <code>{a.trigger}</code> = <code>{a.triggerValue}</code> → THEN <code>{a.action}</code> (<code>{a.actionValue}</code>)
                    </div>
                  </div>
                  <div style={{ display: 'flex', gap: 8, alignItems: 'center' }}>
                    <label style={{ fontSize: 12.5 }}>
                      <input
                        type="checkbox"
                        checked={a.enabled}
                        onChange={(e) =>
                          onSaveWorkspace({
                            ...workspace,
                            updatedAt: new Date().toISOString(),
                            automations: (workspace.automations ?? []).map((x) =>
                              x.id === a.id ? { ...x, enabled: e.target.checked, updatedAt: new Date().toISOString() } : x
                            ),
                          })
                        }
                      />{' '}
                      Bật
                    </label>
                    <button
                      className="btn btn-danger btn-sm"
                      onClick={() =>
                        onSaveWorkspace({
                          ...workspace,
                          updatedAt: new Date().toISOString(),
                          automations: (workspace.automations ?? []).map((x) =>
                            x.id === a.id ? { ...x, deleted: true, updatedAt: new Date().toISOString() } : x
                          ),
                        })
                      }
                    >
                      <Trash2 size={12} />
                    </button>
                  </div>
                </div>
              ))}
            </div>
          </div>
        </>
      )}

      {subTab === 'templates' && (
        <>
          <form className="card" onSubmit={addTemplate}>
            <div className="form-grid">
              <div className="field">
                <label>Tên mẫu (Template)</label>
                <input required value={tplName} onChange={(e) => setTplName(e.target.value)} placeholder="VD: Quy trình Deploy bản phát hành" />
              </div>
              <div className="field">
                <label>Tiêu đề công việc mặc định</label>
                <input required value={tplTitle} onChange={(e) => setTplTitle(e.target.value)} placeholder="VD: Triển khai phát hành v..." />
              </div>
              <div className="field">
                <label>Thời lượng dự kiến (phút)</label>
                <input type="number" min={5} value={tplMin} onChange={(e) => setTplMin(Number(e.target.value) || 30)} />
              </div>
            </div>
            <div className="field">
              <label>Checklist việc con mặc định (mỗi dòng 1 mục)</label>
              <textarea value={tplSubtasks} onChange={(e) => setTplSubtasks(e.target.value)} placeholder="Chạy test tự động&#10;Build gói cài đặt&#10;Cập nhật tài liệu" />
            </div>
            <button type="submit" className="btn btn-primary btn-sm"><Plus size={14} /> Lưu mẫu</button>
          </form>

          <div className="projects-grid">
            {activeTemplates.map((tpl) => (
              <div key={tpl.id} className="card">
                <div className="card-header">
                  <strong>{tpl.name}</strong>
                  <button className="btn btn-primary btn-sm" onClick={() => spawnFromTemplate(tpl)}>
                    <Copy size={12} /> Dùng mẫu ngay
                  </button>
                </div>
                <div style={{ fontSize: 13, marginBottom: 6 }}>{tpl.defaultTitle}</div>
                <div style={{ fontSize: 12, color: 'var(--muted)' }}>
                  ⏱ {tpl.defaultEstimatedMinutes}p • {tpl.defaultSubtasks.length} việc con
                </div>
              </div>
            ))}
          </div>
        </>
      )}

      {subTab === 'spaces' && (
        <>
          <form className="card" onSubmit={addSpace}>
            <div className="form-grid">
              <div className="field">
                <label>Tên Không gian (Space)</label>
                <input required value={spName} onChange={(e) => setSpName(e.target.value)} placeholder="VD: Kinh doanh & Đối tác" />
              </div>
              <div className="field">
                <label>Biểu tượng</label>
                <input value={spIcon} onChange={(e) => setSpIcon(e.target.value)} />
              </div>
              <div className="field">
                <label>Màu đại diện</label>
                <input type="color" value={spColor} onChange={(e) => setSpColor(e.target.value)} style={{ height: 38 }} />
              </div>
            </div>
            <button type="submit" className="btn btn-primary btn-sm"><Layers size={14} /> Tạo Space</button>
          </form>

          <div className="projects-grid">
            {activeSpaces.map((s) => {
              const cnt = workspace.projects.filter((p) => !p.deleted && p.spaceId === s.id).length;
              return (
                <div key={s.id} className="card" style={{ borderLeft: `4px solid ${s.color}` }}>
                  <div className="card-header">
                    <strong>{s.icon} {s.name}</strong>
                    <span className="tag">{cnt} dự án</span>
                  </div>
                  <div style={{ fontSize: 12.5, color: 'var(--muted)' }}>{s.description || 'Không gian phân nhóm dự án.'}</div>
                </div>
              );
            })}
          </div>
        </>
      )}

      {subTab === 'fields' && (
        <>
          <form className="card" onSubmit={addCustomField}>
            <div className="form-grid">
              <div className="field">
                <label>Tên trường tùy chỉnh</label>
                <input required value={cfName} onChange={(e) => setCfName(e.target.value)} placeholder="VD: Mã hợp đồng / Mức độ rủi ro" />
              </div>
              <div className="field">
                <label>Kiểu dữ liệu</label>
                <select value={cfType} onChange={(e) => setCfType(e.target.value as CustomFieldType)}>
                  <option value="text">Văn bản (Text)</option>
                  <option value="number">Số (Number)</option>
                  <option value="currency">Tiền tệ (VNĐ)</option>
                  <option value="dropdown">Danh sách chọn (Dropdown)</option>
                  <option value="checkbox">Đánh dấu (Checkbox)</option>
                  <option value="url">Liên kết (URL)</option>
                </select>
              </div>
              {cfType === 'dropdown' && (
                <div className="field">
                  <label>Các lựa chọn (cách nhau dấu phẩy)</label>
                  <input value={cfOptions} onChange={(e) => setCfOptions(e.target.value)} placeholder="Thấp, Vừa, Cao" />
                </div>
              )}
            </div>
            <button type="submit" className="btn btn-primary btn-sm"><Sliders size={14} /> Thêm trường</button>
          </form>

          <div className="card">
            <div className="task-list">
              {activeFields.map((f) => (
                <div key={f.id} style={{ display: 'flex', justifyContent: 'space-between', padding: 10, borderRadius: 8, background: 'var(--row-bg)' }}>
                  <div>
                    <strong>{f.name}</strong> <span className="tag">{f.type}</span>
                    {f.options && <span style={{ fontSize: 12, color: 'var(--muted)', marginLeft: 8 }}>({f.options.join(', ')})</span>}
                  </div>
                  <button
                    className="btn btn-danger btn-sm"
                    onClick={() =>
                      onSaveWorkspace({
                        ...workspace,
                        updatedAt: new Date().toISOString(),
                        customFields: (workspace.customFields ?? []).map((x) =>
                          x.id === f.id ? { ...x, deleted: true, updatedAt: new Date().toISOString() } : x
                        ),
                      })
                    }
                  >
                    <Trash2 size={12} />
                  </button>
                </div>
              ))}
            </div>
          </div>
        </>
      )}

      {subTab === 'timesheet' && (
        <>
          <form className="card" onSubmit={addTimeEntry}>
            <div className="form-grid">
              <div className="field">
                <label>Công việc</label>
                <select value={teTaskId} onChange={(e) => setTeTaskId(e.target.value)}>
                  {activeTasks.map((t) => (
                    <option key={t.id} value={t.id}>{t.title}</option>
                  ))}
                </select>
              </div>
              <div className="field">
                <label>Số phút thực hiện</label>
                <input type="number" min={5} step={5} value={teMinutes} onChange={(e) => setTeMinutes(Number(e.target.value) || 15)} />
              </div>
              <div className="field">
                <label>Ghi chú phiên làm việc</label>
                <input value={teNote} onChange={(e) => setTeNote(e.target.value)} placeholder="Đã xử lý phần..." />
              </div>
            </div>
            <button type="submit" className="btn btn-primary btn-sm"><Clock size={14} /> Ghi nhận thời gian</button>
          </form>

          <div className="card">
            <div className="card-header">
              <h3>Nhật ký chấm công (Timesheet)</h3>
              <strong>Tổng: {formatMinutes(timeEntries.reduce((a, e) => a + e.minutes, 0))}</strong>
            </div>
            <div className="task-list">
              {timeEntries.length === 0 && <p style={{ color: 'var(--muted)' }}>Chưa có bản ghi thời gian nào.</p>}
              {timeEntries.map((te) => {
                const task = activeTasks.find((t) => t.id === te.taskId);
                return (
                  <div key={te.id} style={{ display: 'flex', justifyContent: 'space-between', padding: 8, borderRadius: 8, background: 'var(--row-bg)', fontSize: 13 }}>
                    <div>
                      <strong>{task?.title ?? te.taskId}</strong>
                      {te.note && <div style={{ fontSize: 12, color: 'var(--muted)' }}>{te.note}</div>}
                    </div>
                    <div style={{ textAlign: 'right' }}>
                      <strong style={{ color: 'var(--primary)' }}>{formatMinutes(te.minutes)}</strong>
                      <div style={{ fontSize: 11, color: 'var(--muted)' }}>{te.date}</div>
                    </div>
                  </div>
                );
              })}
            </div>
          </div>
        </>
      )}
    </>
  );
}
