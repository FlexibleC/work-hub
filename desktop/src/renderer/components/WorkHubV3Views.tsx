import React, { useEffect, useState } from 'react';
import {
  Calendar,
  Clock,
  Copy,
  Download,
  ExternalLink,
  Flag,
  FileText,
  Pause,
  Play,
  Plus,
  Square,
  Trash2,
} from 'lucide-react';
import {
  EisenhowerQuadrant,
  MeetingNoteItem,
  MilestoneItem,
  Project,
  TaskItem,
  TaskStatus,
} from '../../shared/types';

export function addDaysIso(baseIso: string, days: number): string {
  const [y, m, d] = baseIso.split('-').map(Number);
  const dt = new Date(y, m - 1, d);
  dt.setDate(dt.getDate() + days);
  return `${dt.getFullYear()}-${String(dt.getMonth() + 1).padStart(2, '0')}-${String(
    dt.getDate()
  ).padStart(2, '0')}`;
}

export function formatMinutes(mins: number): string {
  if (mins < 60) return `${mins}p`;
  const h = Math.floor(mins / 60);
  const m = mins % 60;
  return m === 0 ? `${h}h` : `${h}h${m}p`;
}

export function KanbanBoardView({
  tasks,
  projectMap,
  onMoveStatus,
  onEditTask,
  onStartFocus,
}: {
  tasks: TaskItem[];
  projectMap: Map<string, Project>;
  onMoveStatus: (taskId: string, status: TaskStatus) => void;
  onEditTask: (task: TaskItem) => void;
  onStartFocus: (task: TaskItem) => void;
}) {
  const columns: Array<{ key: TaskStatus; title: string; color: string }> = [
    { key: 'todo', title: 'Chưa làm', color: '#64748b' },
    { key: 'in_progress', title: 'Đang làm', color: '#2563eb' },
    { key: 'blocked', title: 'Đang vướng', color: '#ef4444' },
    { key: 'done', title: 'Hoàn thành', color: '#10b981' },
  ];

  return (
    <div className="kanban-grid">
      {columns.map((col) => {
        const colTasks = tasks.filter((t) => t.status === col.key);
        return (
          <div key={col.key} className="kanban-col">
            <div className="kanban-col-header" style={{ borderTop: `3px solid ${col.color}` }}>
              <strong>{col.title}</strong>
              <span className="tag">{colTasks.length}</span>
            </div>
            <div className="kanban-col-body">
              {colTasks.map((t) => {
                const proj = t.projectId ? projectMap.get(t.projectId) : undefined;
                return (
                  <div
                    key={t.id}
                    className="kanban-card"
                    style={{ borderLeft: `3px solid ${proj?.color ?? '#2563eb'}` }}
                  >
                    <div
                      style={{ fontWeight: 600, fontSize: 13, cursor: 'pointer', marginBottom: 6 }}
                      onClick={() => onEditTask(t)}
                    >
                      {t.title}
                    </div>
                    <div style={{ display: 'flex', flexWrap: 'wrap', gap: 4, marginBottom: 8 }}>
                      {proj && <span className="tag">{proj.name}</span>}
                      <span className="tag">{formatMinutes(t.estimatedMinutes ?? 30)}</span>
                      {t.timeBlockStart && <span className="tag">⏰ {t.timeBlockStart}</span>}
                    </div>
                    <div style={{ display: 'flex', gap: 4, flexWrap: 'wrap', alignItems: 'center' }}>
                      <select
                        value={t.status}
                        onChange={(e) => onMoveStatus(t.id, e.target.value as TaskStatus)}
                        style={{
                          fontSize: 11,
                          padding: '2px 6px',
                          borderRadius: 6,
                          border: '1px solid var(--border)',
                          background: 'var(--surface)',
                          color: 'var(--text)',
                        }}
                      >
                        <option value="todo">Chưa làm</option>
                        <option value="in_progress">Đang làm</option>
                        <option value="blocked">Đang vướng</option>
                        <option value="done">Hoàn thành</option>
                      </select>
                      {t.status !== 'done' && (
                        <button className="btn btn-sm" onClick={() => onStartFocus(t)} title="Bấm giờ Pomodoro">
                          <Play size={11} />
                        </button>
                      )}
                    </div>
                  </div>
                );
              })}
            </div>
          </div>
        );
      })}
    </div>
  );
}

export function EisenhowerMatrixView({
  tasks,
  projectMap,
  onEditTask,
  onToggleDone,
}: {
  tasks: TaskItem[];
  projectMap: Map<string, Project>;
  onEditTask: (task: TaskItem) => void;
  onToggleDone: (task: TaskItem) => void;
}) {
  const quads: Array<{ key: EisenhowerQuadrant; title: string; subtitle: string; color: string }> = [
    { key: 'do_now', title: '1. Làm ngay', subtitle: 'Quan trọng & Khẩn cấp', color: '#ef4444' },
    { key: 'schedule', title: '2. Lên lịch làm', subtitle: 'Quan trọng, chưa gấp', color: '#2563eb' },
    { key: 'delegate', title: '3. Phối hợp / Ủy quyền', subtitle: 'Gấp nhưng ít quan trọng', color: '#f59e0b' },
    { key: 'eliminate', title: '4. Để sau / Cân nhắc bỏ', subtitle: 'Không gấp, ít quan trọng', color: '#64748b' },
  ];

  const inferQuadrant = (t: TaskItem): EisenhowerQuadrant => {
    if (t.eisenhower) return t.eisenhower;
    if (t.priority === 'urgent') return 'do_now';
    if (t.priority === 'high') return 'schedule';
    if (t.priority === 'medium') return 'delegate';
    return 'eliminate';
  };

  return (
    <div className="eisenhower-grid">
      {quads.map((q) => {
        const items = tasks.filter((t) => t.status !== 'done' && inferQuadrant(t) === q.key);
        return (
          <div key={q.key} className="card" style={{ marginBottom: 0, borderTop: `4px solid ${q.color}` }}>
            <div className="card-header" style={{ marginBottom: 10 }}>
              <div>
                <h3 style={{ color: q.color }}>{q.title}</h3>
                <small style={{ color: 'var(--muted)' }}>{q.subtitle}</small>
              </div>
              <span className="tag">{items.length}</span>
            </div>
            <div className="task-list">
              {items.length === 0 ? (
                <div style={{ fontSize: 12.5, color: 'var(--muted)' }}>Trống</div>
              ) : (
                items.map((t) => {
                  const proj = t.projectId ? projectMap.get(t.projectId) : undefined;
                  return (
                    <div key={t.id} className="kanban-card" style={{ display: 'flex', alignItems: 'center', gap: 8 }}>
                      <input type="checkbox" checked={false} onChange={() => onToggleDone(t)} />
                      <div style={{ flex: 1, cursor: 'pointer' }} onClick={() => onEditTask(t)}>
                        <div style={{ fontWeight: 600, fontSize: 13 }}>{t.title}</div>
                        <div style={{ fontSize: 11, color: 'var(--muted)' }}>
                          {proj?.name ?? 'Cá nhân'} • {t.scheduledDate ?? 'Chưa xếp'} • {formatMinutes(t.estimatedMinutes ?? 30)}
                        </div>
                      </div>
                    </div>
                  );
                })
              )}
            </div>
          </div>
        );
      })}
    </div>
  );
}

export function WeeklyPlannerView({
  today,
  tasks,
  projectMap,
  dailyCapacityMinutes,
  onEditTask,
}: {
  today: string;
  tasks: TaskItem[];
  projectMap: Map<string, Project>;
  dailyCapacityMinutes: number;
  onEditTask: (task: TaskItem) => void;
}) {
  const days = Array.from({ length: 7 }, (_, i) => addDaysIso(today, i));
  const dayNames = ['CN', 'T2', 'T3', 'T4', 'T5', 'T6', 'T7'];

  return (
    <div className="weekly-grid">
      {days.map((dateStr) => {
        const [y, m, d] = dateStr.split('-').map(Number);
        const dow = dayNames[new Date(y, m - 1, d).getDay()];
        const dayTasks = tasks
          .filter((t) => t.scheduledDate === dateStr)
          .sort((a, b) => (a.timeBlockStart ?? '99:99').localeCompare(b.timeBlockStart ?? '99:99'));
        const totalMins = dayTasks
          .filter((t) => t.status !== 'done')
          .reduce((acc, t) => acc + (t.estimatedMinutes ?? 30), 0);
        const overloaded = totalMins > dailyCapacityMinutes;

        return (
          <div key={dateStr} className="kanban-col">
            <div
              className="kanban-col-header"
              style={{ borderTop: `3px solid ${dateStr === today ? '#2563eb' : overloaded ? '#ef4444' : '#cbd5e1'}` }}
            >
              <div>
                <strong>{dow} {d}/{m}</strong>
                <div style={{ fontSize: 11, color: overloaded ? '#ef4444' : 'var(--muted)' }}>
                  {formatMinutes(totalMins)} / {formatMinutes(dailyCapacityMinutes)}
                </div>
              </div>
              <span className="tag">{dayTasks.length}</span>
            </div>
            <div className="kanban-col-body">
              {dayTasks.map((t) => {
                const proj = t.projectId ? projectMap.get(t.projectId) : undefined;
                return (
                  <div
                    key={t.id}
                    className="kanban-card"
                    style={{
                      borderLeft: `3px solid ${proj?.color ?? '#2563eb'}`,
                      opacity: t.status === 'done' ? 0.6 : 1,
                      cursor: 'pointer',
                    }}
                    onClick={() => onEditTask(t)}
                  >
                    {t.timeBlockStart && (
                      <div style={{ fontSize: 11, fontWeight: 700, color: 'var(--primary)' }}>
                        ⏰ {t.timeBlockStart} ({formatMinutes(t.estimatedMinutes ?? 30)})
                      </div>
                    )}
                    <div
                      style={{
                        fontSize: 12.5,
                        fontWeight: 600,
                        textDecoration: t.status === 'done' ? 'line-through' : 'none',
                      }}
                    >
                      {t.title}
                    </div>
                  </div>
                );
              })}
            </div>
          </div>
        );
      })}
    </div>
  );
}

export function FocusTimerBar({
  task,
  defaultMinutes,
  onCompleteSession,
  onClose,
}: {
  task: TaskItem;
  defaultMinutes: number;
  onCompleteSession: (taskId: string, loggedMinutes: number) => void;
  onClose: () => void;
}) {
  const totalSec = Math.max(1, defaultMinutes) * 60;
  const [remaining, setRemaining] = useState(totalSec);
  const [running, setRunning] = useState(true);

  useEffect(() => {
    if (!running) return;
    const id = setInterval(() => {
      setRemaining((prev) => {
        if (prev <= 1) {
          setRunning(false);
          onCompleteSession(task.id, defaultMinutes);
          return 0;
        }
        return prev - 1;
      });
    }, 1000);
    return () => clearInterval(id);
  }, [running, task.id, defaultMinutes, onCompleteSession]);

  const mins = Math.floor(remaining / 60);
  const secs = remaining % 60;
  const elapsedMins = Math.max(1, Math.round((totalSec - remaining) / 60));

  return (
    <div className="focus-bar">
      <Clock size={18} />
      <div style={{ flex: 1, minWidth: 0 }}>
        <div style={{ fontSize: 11, opacity: 0.85 }}>Đang tập trung (Pomodoro)</div>
        <div style={{ fontWeight: 700, fontSize: 13.5, overflow: 'hidden', textOverflow: 'ellipsis', whiteSpace: 'nowrap' }}>
          {task.title}
        </div>
      </div>
      <div style={{ fontSize: 22, fontWeight: 800, fontVariantNumeric: 'tabular-nums' }}>
        {String(mins).padStart(2, '0')}:{String(secs).padStart(2, '0')}
      </div>
      <button className="btn btn-sm" onClick={() => setRunning((r) => !r)}>
        {running ? <Pause size={13} /> : <Play size={13} />}
        {running ? 'Tạm dừng' : 'Tiếp tục'}
      </button>
      <button
        className="btn btn-success btn-sm"
        onClick={() => onCompleteSession(task.id, elapsedMins)}
      >
        <Square size={12} /> Chốt & Ghi {elapsedMins}p
      </button>
      <button className="btn btn-sm" onClick={onClose}>
        Đóng
      </button>
    </div>
  );
}

export function WeeklyReviewModal({
  today,
  projects,
  tasks,
  onClose,
  onFlash,
}: {
  today: string;
  projects: Project[];
  tasks: TaskItem[];
  onClose: () => void;
  onFlash: (msg: string) => void;
}) {
  const weekStart = addDaysIso(today, -6);
  const doneTasks = tasks.filter((t) => t.status === 'done');
  const totalEst = tasks.reduce((a, t) => a + (t.estimatedMinutes ?? 30), 0);
  const totalAct = tasks.reduce((a, t) => a + (t.actualMinutes ?? 0), 0);
  const totalResched = tasks.reduce((a, t) => a + t.rescheduleHistory.length, 0);

  const lines: string[] = [
    `# Báo cáo Tổng kết tuần (${weekStart} → ${today})`,
    '',
    '## 1. Chỉ số tổng quan',
    `- Tổng đầu việc theo dõi: **${tasks.length}**`,
    `- Hoàn thành: **${doneTasks.length}** (${tasks.length ? Math.round((doneTasks.length / tasks.length) * 100) : 0}%)`,
    `- Tổng thời gian dự kiến / thực tế: **${formatMinutes(totalEst)}** / **${formatMinutes(totalAct)}**`,
    `- Tổng số lượt dời lịch: **${totalResched}**`,
    '',
    '## 2. Tiến độ từng dự án & Cá nhân',
    ...projects.map((p) => {
      const pt = tasks.filter((t) => t.projectId === p.id);
      const pd = pt.filter((t) => t.status === 'done').length;
      const pAct = pt.reduce((a, t) => a + (t.actualMinutes ?? 0), 0);
      return `- **${p.name}**: ${pd}/${pt.length} xong • Thực tế: ${formatMinutes(pAct)}`;
    }),
    '',
    '## 3. Đầu việc đã hoàn thành',
    ...(doneTasks.length
      ? doneTasks.map((t) => `- [x] ${t.title} (${formatMinutes(t.actualMinutes ?? 0)})`)
      : ['- (Chưa có)']),
    '',
    '## 4. Điểm nghẽn (Dời lịch nhiều lần)',
    ...tasks
      .filter((t) => t.rescheduleHistory.length > 0)
      .sort((a, b) => b.rescheduleHistory.length - a.rescheduleHistory.length)
      .slice(0, 5)
      .map((t) => `- ${t.title} (dời ${t.rescheduleHistory.length} lần)`),
  ];
  const reportMd = lines.join('\n');

  const copyMd = async () => {
    await navigator.clipboard.writeText(reportMd);
    onFlash('Đã sao chép Báo cáo tuần Markdown vào Clipboard!');
  };

  const downloadMd = () => {
    const blob = new Blob([reportMd], { type: 'text/markdown;charset=utf-8' });
    const url = URL.createObjectURL(blob);
    const a = document.createElement('a');
    a.href = url;
    a.download = `workhub-weekly-report-${today}.md`;
    a.click();
    URL.revokeObjectURL(url);
    onFlash('Đã tải xuống file Báo cáo tuần (.md)!');
  };

  return (
    <div className="modal-backdrop" onClick={onClose}>
      <div className="modal" style={{ width: 660 }} onClick={(e) => e.stopPropagation()}>
        <h3 style={{ marginTop: 0 }}>
          <Calendar size={17} style={{ verticalAlign: 'middle', marginRight: 6 }} />
          Báo cáo Tổng kết tuần ({weekStart} → {today})
        </h3>
        <textarea
          readOnly
          value={reportMd}
          style={{
            width: '100%',
            minHeight: 340,
            fontFamily: 'Consolas, monospace',
            fontSize: 12.5,
            background: 'var(--bg)',
            color: 'var(--text)',
            border: '1px solid var(--border)',
            borderRadius: 10,
            padding: 12,
          }}
        />
        <div className="modal-actions">
          <button className="btn" onClick={copyMd}>
            <Copy size={14} /> Sao chép Markdown
          </button>
          <button className="btn btn-primary" onClick={downloadMd}>
            <Download size={14} /> Xuất file .md
          </button>
          <button className="btn" onClick={onClose}>
            Đóng
          </button>
        </div>
      </div>
    </div>
  );
}

export function ProjectDetailModal({
  project,
  today,
  onSaveProject,
  onClose,
}: {
  project: Project;
  today: string;
  onSaveProject: (updated: Project) => void;
  onClose: () => void;
}) {
  const [milestones, setMilestones] = useState<MilestoneItem[]>(project.milestones ?? []);
  const [notes, setNotes] = useState<MeetingNoteItem[]>(project.meetingNotes ?? []);
  const [msTitle, setMsTitle] = useState('');
  const [msDate, setMsDate] = useState(addDaysIso(today, 7));
  const [mnTitle, setMnTitle] = useState('');
  const [mnContent, setMnContent] = useState('');

  const persist = (nextMs: MilestoneItem[], nextNotes: MeetingNoteItem[]) => {
    setMilestones(nextMs);
    setNotes(nextNotes);
    onSaveProject({
      ...project,
      milestones: nextMs,
      meetingNotes: nextNotes,
      updatedAt: new Date().toISOString(),
    });
  };

  return (
    <div className="modal-backdrop" onClick={onClose}>
      <div className="modal" style={{ width: 660 }} onClick={(e) => e.stopPropagation()}>
        <h3 style={{ marginTop: 0 }}>
          <span
            style={{
              display: 'inline-block',
              width: 11,
              height: 11,
              borderRadius: '50%',
              background: project.color,
              marginRight: 8,
            }}
          />
          {project.name} — Cột mốc & Ghi chú cuộc họp
        </h3>

        <div className="card" style={{ padding: 14 }}>
          <div className="card-header" style={{ marginBottom: 8 }}>
            <h3>
              <Flag size={14} style={{ verticalAlign: 'middle', marginRight: 6 }} />
              Cột mốc dự án (Milestones)
            </h3>
          </div>
          {milestones.map((m) => {
            const diffDays = Math.ceil(
              (Date.parse(m.targetDate) - Date.parse(today)) / 86_400_000
            );
            return (
              <div key={m.id} style={{ display: 'flex', alignItems: 'center', gap: 8, marginBottom: 6 }}>
                <input
                  type="checkbox"
                  checked={m.done}
                  onChange={(e) =>
                    persist(
                      milestones.map((x) => (x.id === m.id ? { ...x, done: e.target.checked } : x)),
                      notes
                    )
                  }
                />
                <span style={{ flex: 1, fontSize: 13, textDecoration: m.done ? 'line-through' : 'none' }}>
                  {m.title}
                </span>
                <span className="tag">
                  {m.targetDate} ({diffDays >= 0 ? `còn ${diffDays} ngày` : `trễ ${-diffDays} ngày`})
                </span>
                <button
                  className="btn btn-sm btn-danger"
                  onClick={() => persist(milestones.filter((x) => x.id !== m.id), notes)}
                >
                  <Trash2 size={12} />
                </button>
              </div>
            );
          })}
          <div style={{ display: 'flex', gap: 8, marginTop: 8 }}>
            <input
              value={msTitle}
              onChange={(e) => setMsTitle(e.target.value)}
              placeholder="Tên cột mốc bàn giao..."
              style={{ flex: 1, padding: '7px 10px', borderRadius: 8, border: '1px solid var(--border)', background: 'var(--bg)', color: 'var(--text)' }}
            />
            <input
              type="date"
              value={msDate}
              onChange={(e) => setMsDate(e.target.value)}
              style={{ padding: '7px 10px', borderRadius: 8, border: '1px solid var(--border)', background: 'var(--bg)', color: 'var(--text)' }}
            />
            <button
              className="btn btn-primary btn-sm"
              onClick={() => {
                if (!msTitle.trim()) return;
                persist(
                  [...milestones, { id: `ms-${Date.now()}`, title: msTitle.trim(), targetDate: msDate, done: false }],
                  notes
                );
                setMsTitle('');
              }}
            >
              <Plus size={13} /> Thêm
            </button>
          </div>
        </div>

        <div className="card" style={{ padding: 14 }}>
          <div className="card-header" style={{ marginBottom: 8 }}>
            <h3>
              <FileText size={14} style={{ verticalAlign: 'middle', marginRight: 6 }} />
              Biên bản họp & Ghi chú dự án ({notes.length})
            </h3>
          </div>
          {notes.map((n) => (
            <div key={n.id} className="kanban-card" style={{ marginBottom: 8 }}>
              <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center' }}>
                <strong style={{ fontSize: 13 }}>{n.date} — {n.title}</strong>
                <button
                  className="btn btn-sm btn-danger"
                  onClick={() => persist(milestones, notes.filter((x) => x.id !== n.id))}
                >
                  <Trash2 size={12} />
                </button>
              </div>
              <div style={{ fontSize: 12.5, color: 'var(--muted)', whiteSpace: 'pre-wrap', marginTop: 4 }}>
                {n.content}
              </div>
            </div>
          ))}
          <div className="field" style={{ marginTop: 8 }}>
            <input
              value={mnTitle}
              onChange={(e) => setMnTitle(e.target.value)}
              placeholder="Tiêu đề cuộc họp / ghi chú..."
            />
          </div>
          <div className="field">
            <textarea
              value={mnContent}
              onChange={(e) => setMnContent(e.target.value)}
              placeholder="Nội dung đã chốt, đầu mối phụ trách, tài liệu liên quan..."
              style={{ minHeight: 70 }}
            />
          </div>
          <button
            className="btn btn-primary btn-sm"
            onClick={() => {
              if (!mnTitle.trim()) return;
              persist(milestones, [
                { id: `mn-${Date.now()}`, date: today, title: mnTitle.trim(), content: mnContent.trim() },
                ...notes,
              ]);
              setMnTitle('');
              setMnContent('');
            }}
          >
            <Plus size={13} /> Lưu biên bản họp
          </button>
        </div>

        <div className="modal-actions">
          <button className="btn" onClick={onClose}>
            Đóng
          </button>
        </div>
      </div>
    </div>
  );
}

export function TaskLinksRow({ links }: { links?: string[] }) {
  if (!links || links.length === 0) return null;
  return (
    <div style={{ display: 'flex', flexWrap: 'wrap', gap: 6, paddingLeft: 24 }}>
      {links.map((url, idx) => (
        <a
          key={idx}
          href={url}
          target="_blank"
          rel="noreferrer"
          className="tag"
          style={{ textDecoration: 'none', color: 'var(--primary)' }}
        >
          <ExternalLink size={11} /> {url.replace(/^https?:\/\//, '').slice(0, 32)}
        </a>
      ))}
    </div>
  );
}
