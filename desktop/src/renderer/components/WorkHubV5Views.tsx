import React, { useMemo, useState } from 'react';
import {
  Bot,
  Calendar,
  Download,
  GitFork,
  Plus,
  RefreshCw,
  Send,
  Share2,
  Sparkles,
  Trash2,
  Upload,
  UserPlus,
  Users,
  Wand2,
} from 'lucide-react';
import {
  CalendarEventItem,
  Project,
  Sprint,
  SubtaskItem,
  TaskItem,
  TeamMember,
  TeamRole,
  WhiteboardNode,
  WorkspaceData,
} from '../../shared/types';
import { formatMinutes } from './WorkHubV3Views';

// ============================================================================
// 1. SPRINT BURNDOWN CHART (SVG)
// ============================================================================
export function SprintBurndownChart({
  sprint,
  tasks,
}: {
  sprint: Sprint;
  tasks: TaskItem[];
}) {
  const spTasks = tasks.filter((t) => !t.deleted && t.sprintId === sprint.id);
  const totalPoints = spTasks.reduce((a, t) => a + Math.max(1, t.storyPoints ?? 1), 0);

  const days = useMemo(() => {
    const res: string[] = [];
    const s = new Date(sprint.startDate + 'T00:00:00');
    const e = new Date(sprint.endDate + 'T00:00:00');
    if (isNaN(s.getTime()) || isNaN(e.getTime()) || e < s) return [sprint.startDate];
    const cur = new Date(s);
    let guard = 0;
    while (cur <= e && guard < 31) {
      res.push(
        `${cur.getFullYear()}-${String(cur.getMonth() + 1).padStart(2, '0')}-${String(
          cur.getDate()
        ).padStart(2, '0')}`
      );
      cur.setDate(cur.getDate() + 1);
      guard++;
    }
    return res.length > 0 ? res : [sprint.startDate];
  }, [sprint.startDate, sprint.endDate]);

  if (spTasks.length === 0) return null;

  const w = 540;
  const h = 150;
  const padL = 34;
  const padR = 16;
  const padT = 14;
  const padB = 24;
  const plotW = w - padL - padR;
  const plotH = h - padT - padB;
  const n = Math.max(1, days.length - 1);

  const idealPoints = days.map((_, idx) => {
    const x = padL + (idx / n) * plotW;
    const rem = totalPoints * (1 - idx / n);
    const y = padT + (1 - rem / Math.max(1, totalPoints)) * plotH;
    return `${x.toFixed(1)},${y.toFixed(1)}`;
  });

  const actualPoints = days.map((d, idx) => {
    const doneByDay = spTasks
      .filter((t) => {
        if (t.status !== 'done') return false;
        const doneDate = t.completedAt ?? t.updatedAt.slice(0, 10);
        return doneDate <= d;
      })
      .reduce((a, t) => a + Math.max(1, t.storyPoints ?? 1), 0);
    const rem = Math.max(0, totalPoints - doneByDay);
    const x = padL + (idx / n) * plotW;
    const y = padT + (1 - rem / Math.max(1, totalPoints)) * plotH;
    return `${x.toFixed(1)},${y.toFixed(1)}`;
  });

  return (
    <div style={{ marginBottom: 12, padding: 10, borderRadius: 10, background: 'var(--row-bg)' }}>
      <div style={{ display: 'flex', justifyContent: 'space-between', fontSize: 12, marginBottom: 6 }}>
        <strong>Biểu đồ Burndown ({totalPoints} pts)</strong>
        <span style={{ color: 'var(--muted)' }}>
          <span style={{ color: '#94a3b8' }}>--- Lý tưởng</span> &nbsp;|&nbsp;{' '}
          <span style={{ color: '#2563eb', fontWeight: 700 }}>━━ Thực tế còn lại</span>
        </span>
      </div>
      <svg viewBox={`0 0 ${w} ${h}`} style={{ width: '100%', maxHeight: 160 }}>
        <line x1={padL} y1={padT} x2={padL} y2={h - padB} stroke="var(--border)" strokeWidth="1" />
        <line x1={padL} y1={h - padB} x2={w - padR} y2={h - padB} stroke="var(--border)" strokeWidth="1" />
        <text x={padL - 6} y={padT + 4} textAnchor="end" fontSize="10" fill="var(--muted)">
          {totalPoints}
        </text>
        <text x={padL - 6} y={h - padB} textAnchor="end" fontSize="10" fill="var(--muted)">
          0
        </text>
        <text x={padL} y={h - 6} fontSize="10" fill="var(--muted)">
          {days[0].slice(5)}
        </text>
        <text x={w - padR} y={h - 6} textAnchor="end" fontSize="10" fill="var(--muted)">
          {days[days.length - 1].slice(5)}
        </text>
        <polyline
          fill="none"
          stroke="#94a3b8"
          strokeWidth="2"
          strokeDasharray="5 4"
          points={idealPoints.join(' ')}
        />
        <polyline fill="none" stroke="#2563eb" strokeWidth="2.5" points={actualPoints.join(' ')} />
      </svg>
    </div>
  );
}

// ============================================================================
// 2. GOOGLE CALENDAR TWO-WAY SYNC VIEW
// ============================================================================
function parseIcsEvents(icsText: string): CalendarEventItem[] {
  const events: CalendarEventItem[] = [];
  const blocks = icsText.split('BEGIN:VEVENT').slice(1);
  const now = new Date().toISOString();
  for (const blk of blocks) {
    const getField = (key: string) => {
      const m = blk.match(new RegExp(`${key}(?:;[^:]*)?:([^\\r\\n]+)`));
      return m ? m[1].trim() : '';
    };
    const summary = getField('SUMMARY');
    const dtStart = getField('DTSTART');
    const dtEnd = getField('DTEND');
    const uid = getField('UID') || `ics-${Date.now()}-${events.length}`;
    if (!summary || dtStart.length < 8) continue;
    const date = `${dtStart.slice(0, 4)}-${dtStart.slice(4, 6)}-${dtStart.slice(6, 8)}`;
    const startTime =
      dtStart.length >= 13 ? `${dtStart.slice(9, 11)}:${dtStart.slice(11, 13)}` : '09:00';
    const endTime =
      dtEnd.length >= 13 ? `${dtEnd.slice(9, 11)}:${dtEnd.slice(11, 13)}` : '10:00';
    events.push({
      id: `gcal-${uid.replace(/[^a-zA-Z0-9_-]/g, '').slice(0, 32)}`,
      title: summary,
      date,
      startTime,
      endTime,
      description: getField('DESCRIPTION'),
      source: 'google',
      externalId: uid,
      updatedAt: now,
      deleted: false,
    });
  }
  return events;
}

function buildIcsExport(tasks: TaskItem[], events: CalendarEventItem[]): string {
  const lines = [
    'BEGIN:VCALENDAR',
    'VERSION:2.0',
    'PRODID:-//WorkHub v5.0//Google Calendar Sync//VI',
  ];
  const fmtDt = (iso: string, hhmm: string) =>
    `${iso.replace(/-/g, '')}T${hhmm.replace(':', '')}00`;

  for (const t of tasks.filter((x) => !x.deleted && x.scheduledDate)) {
    const st = t.timeBlockStart || '09:00';
    const [h, m] = st.split(':').map(Number);
    const endMin = (h || 9) * 60 + (m || 0) + (t.estimatedMinutes ?? 30);
    const endStr = `${String(Math.min(23, Math.floor(endMin / 60))).padStart(2, '0')}:${String(
      endMin % 60
    ).padStart(2, '0')}`;
    lines.push(
      'BEGIN:VEVENT',
      `UID:workhub-task-${t.id}@workhub.app`,
      `DTSTART:${fmtDt(t.scheduledDate!, st)}`,
      `DTEND:${fmtDt(t.scheduledDate!, endStr)}`,
      `SUMMARY:[WorkHub] ${t.title.replace(/\r?\n/g, ' ')}`,
      `DESCRIPTION:${(t.notes || '').replace(/\r?\n/g, ' ')}`,
      'END:VEVENT'
    );
  }
  for (const ev of events.filter((e) => !e.deleted)) {
    lines.push(
      'BEGIN:VEVENT',
      `UID:${ev.externalId || ev.id}@workhub.app`,
      `DTSTART:${fmtDt(ev.date, ev.startTime)}`,
      `DTEND:${fmtDt(ev.date, ev.endTime)}`,
      `SUMMARY:${ev.title.replace(/\r?\n/g, ' ')}`,
      'END:VEVENT'
    );
  }
  lines.push('END:VCALENDAR');
  return lines.join('\r\n');
}

export function GoogleCalendarSyncView({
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
  const [icalUrl, setIcalUrl] = useState(workspace.settings.googleCalendarIcalUrl ?? '');
  const [accessToken, setAccessToken] = useState(workspace.settings.googleCalendarAccessToken ?? '');
  const [busy, setBusy] = useState(false);

  // Manual / quick event
  const [evTitle, setEvTitle] = useState('');
  const [evDate, setEvDate] = useState(today);
  const [evStart, setEvStart] = useState('09:00');
  const [evEnd, setEvEnd] = useState('10:00');

  const activeEvents = (workspace.calendarEvents ?? [])
    .filter((e) => !e.deleted)
    .sort((a, b) => `${a.date} ${a.startTime}`.localeCompare(`${b.date} ${b.startTime}`));

  const saveConfig = async () => {
    const now = new Date().toISOString();
    await onSaveWorkspace({
      ...workspace,
      updatedAt: now,
      settings: {
        ...workspace.settings,
        googleCalendarIcalUrl: icalUrl.trim(),
        googleCalendarAccessToken: accessToken.trim(),
        updatedAt: now,
      },
    });
    onFlash('Đã lưu cấu hình kết nối Google Calendar.');
  };

  const syncTwoWayGoogleApi = async () => {
    if (!accessToken.trim() && !icalUrl.trim()) {
      onFlash('Vui lòng nhập Google Calendar OAuth Access Token hoặc link iCal (.ics) trước.');
      return;
    }
    setBusy(true);
    try {
      const now = new Date().toISOString();
      let pulled: CalendarEventItem[] = [];
      let pushedCount = 0;

      if (accessToken.trim()) {
        // 1. Pull from Google Calendar REST API v3
        const timeMin = new Date(Date.now() - 7 * 86400000).toISOString();
        const timeMax = new Date(Date.now() + 30 * 86400000).toISOString();
        const resp = await fetch(
          `https://www.googleapis.com/calendar/v3/calendars/primary/events?singleEvents=true&orderBy=startTime&timeMin=${encodeURIComponent(
            timeMin
          )}&timeMax=${encodeURIComponent(timeMax)}`,
          { headers: { Authorization: `Bearer ${accessToken.trim()}` } }
        );
        if (!resp.ok) throw new Error(`Google Calendar API trả về HTTP ${resp.status}`);
        const json = await resp.json();
        pulled = (json.items ?? []).map((item: any) => {
          const startIso: string = item.start?.dateTime || item.start?.date || today;
          const endIso: string = item.end?.dateTime || item.end?.date || startIso;
          return {
            id: `gcal-${item.id}`,
            title: item.summary || '(Không tiêu đề)',
            date: startIso.slice(0, 10),
            startTime: startIso.length >= 16 ? startIso.slice(11, 16) : '09:00',
            endTime: endIso.length >= 16 ? endIso.slice(11, 16) : '10:00',
            description: item.description || '',
            source: 'google' as const,
            externalId: item.id,
            updatedAt: now,
            deleted: false,
          };
        });

        // 2. Push un-synced WorkHub tasks with scheduledDate + timeBlockStart to Google Calendar
        const updatedTasks = [...workspace.tasks];
        for (let i = 0; i < updatedTasks.length; i++) {
          const t = updatedTasks[i];
          if (t.deleted || t.status === 'done' || !t.scheduledDate || !t.timeBlockStart || t.googleCalendarEventId) {
            continue;
          }
          const [h, m] = t.timeBlockStart.split(':').map(Number);
          const startDt = new Date(`${t.scheduledDate}T${t.timeBlockStart}:00`);
          const endDt = new Date(startDt.getTime() + (t.estimatedMinutes ?? 30) * 60000);
          const pushResp = await fetch(
            'https://www.googleapis.com/calendar/v3/calendars/primary/events',
            {
              method: 'POST',
              headers: {
                Authorization: `Bearer ${accessToken.trim()}`,
                'Content-Type': 'application/json',
              },
              body: JSON.stringify({
                summary: `[WorkHub] ${t.title}`,
                description: t.notes || '',
                start: { dateTime: startDt.toISOString() },
                end: { dateTime: endDt.toISOString() },
              }),
            }
          );
          if (pushResp.ok) {
            const created = await pushResp.json();
            updatedTasks[i] = { ...t, googleCalendarEventId: created.id, updatedAt: now };
            pushedCount++;
          }
        }

        const mergedMap = new Map<string, CalendarEventItem>();
        for (const e of workspace.calendarEvents ?? []) mergedMap.set(e.id, e);
        for (const e of pulled) mergedMap.set(e.id, e);
        await onSaveWorkspace({
          ...workspace,
          updatedAt: now,
          tasks: updatedTasks,
          calendarEvents: Array.from(mergedMap.values()),
        });
        onFlash(`Đồng bộ 2 chiều thành công: kéo ${pulled.length} sự kiện từ Google Calendar & đẩy ${pushedCount} công việc lên!`);
      } else if (icalUrl.trim()) {
        const resp = await fetch(icalUrl.trim());
        if (!resp.ok) throw new Error(`Không tải được iCal URL (HTTP ${resp.status})`);
        const text = await resp.text();
        pulled = parseIcsEvents(text);
        const mergedMap = new Map<string, CalendarEventItem>();
        for (const e of workspace.calendarEvents ?? []) mergedMap.set(e.id, e);
        for (const e of pulled) mergedMap.set(e.id, e);
        await onSaveWorkspace({
          ...workspace,
          updatedAt: now,
          calendarEvents: Array.from(mergedMap.values()),
        });
        onFlash(`Đã kéo ${pulled.length} sự kiện từ Google Calendar (iCal)!`);
      }
    } catch (err) {
      onFlash(`Lỗi đồng bộ Google Calendar: ${err instanceof Error ? err.message : String(err)}`);
    } finally {
      setBusy(false);
    }
  };

  const handleImportIcsFile = async (e: React.ChangeEvent<HTMLInputElement>) => {
    const file = e.target.files?.[0];
    if (!file) return;
    const text = await file.text();
    const parsed = parseIcsEvents(text);
    const now = new Date().toISOString();
    const mergedMap = new Map<string, CalendarEventItem>();
    for (const ev of workspace.calendarEvents ?? []) mergedMap.set(ev.id, ev);
    for (const ev of parsed) mergedMap.set(ev.id, ev);
    await onSaveWorkspace({ ...workspace, updatedAt: now, calendarEvents: Array.from(mergedMap.values()) });
    onFlash(`Đã nhập ${parsed.length} sự kiện từ file .ics!`);
    e.target.value = '';
  };

  const handleExportIcsFile = () => {
    const ics = buildIcsExport(workspace.tasks, workspace.calendarEvents ?? []);
    const blob = new Blob([ics], { type: 'text/calendar;charset=utf-8' });
    const url = URL.createObjectURL(blob);
    const a = document.createElement('a');
    a.href = url;
    a.download = `workhub-calendar-${today}.ics`;
    a.click();
    URL.revokeObjectURL(url);
    onFlash('Đã xuất file lịch .ics để nhập vào Google Calendar!');
  };

  const handleAddManualEvent = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!evTitle.trim()) return;
    const now = new Date().toISOString();
    const ev: CalendarEventItem = {
      id: `ev-${Date.now()}`,
      title: evTitle.trim(),
      date: evDate,
      startTime: evStart,
      endTime: evEnd,
      source: 'workhub',
      updatedAt: now,
      deleted: false,
    };
    await onSaveWorkspace({
      ...workspace,
      updatedAt: now,
      calendarEvents: [ev, ...(workspace.calendarEvents ?? [])],
    });
    setEvTitle('');
    onFlash('Đã thêm sự kiện lịch họp.');
  };

  return (
    <>
      <div className="page-header">
        <div>
          <h2><Calendar size={20} style={{ verticalAlign: 'middle', marginRight: 8 }} />Đồng bộ 2 chiều Google Calendar</h2>
          <p>Kéo lịch họp từ Google Calendar về WorkHub (tự động tránh trùng giờ khi AI lên lịch) và đẩy công việc lên Google Calendar.</p>
        </div>
        <div style={{ display: 'flex', gap: 8 }}>
          <button className="btn" onClick={handleExportIcsFile}><Download size={14} /> Xuất .ics</button>
          <label className="btn" style={{ cursor: 'pointer' }}>
            <Upload size={14} /> Nhập .ics
            <input type="file" accept=".ics,text/calendar" style={{ display: 'none' }} onChange={handleImportIcsFile} />
          </label>
          <button className="btn btn-primary" onClick={syncTwoWayGoogleApi} disabled={busy}>
            <RefreshCw size={14} /> {busy ? 'Đang đồng bộ...' : 'Đồng bộ 2 chiều ngay'}
          </button>
        </div>
      </div>

      <div className="card">
        <div className="form-grid">
          <div className="field">
            <label>Google Calendar Secret iCal URL (.ics — Kéo lịch tự động)</label>
            <input
              value={icalUrl}
              onChange={(e) => setIcalUrl(e.target.value)}
              placeholder="https://calendar.google.com/calendar/ical/.../basic.ics"
            />
          </div>
          <div className="field">
            <label>Google Calendar OAuth2 Access Token (Đồng bộ 2 chiều đọc & đẩy sự kiện)</label>
            <input
              type="password"
              value={accessToken}
              onChange={(e) => setAccessToken(e.target.value)}
              placeholder="ya29.a0..."
            />
          </div>
        </div>
        <button className="btn btn-sm" onClick={saveConfig}>Lưu cấu hình Calendar</button>
      </div>

      <form className="card" onSubmit={handleAddManualEvent}>
        <div className="form-grid">
          <div className="field">
            <label>Thêm sự kiện / Lịch họp nhanh</label>
            <input required value={evTitle} onChange={(e) => setEvTitle(e.target.value)} placeholder="VD: Họp giao ban đầu tuần..." />
          </div>
          <div className="field">
            <label>Ngày</label>
            <input type="date" value={evDate} onChange={(e) => setEvDate(e.target.value)} />
          </div>
          <div className="field">
            <label>Giờ bắt đầu</label>
            <input type="time" value={evStart} onChange={(e) => setEvStart(e.target.value)} />
          </div>
          <div className="field">
            <label>Giờ kết thúc</label>
            <input type="time" value={evEnd} onChange={(e) => setEvEnd(e.target.value)} />
          </div>
        </div>
        <button type="submit" className="btn btn-primary btn-sm"><Plus size={14} /> Thêm sự kiện</button>
      </form>

      <div className="card">
        <div className="card-header"><h3>Lịch sự kiện & Họp ({activeEvents.length})</h3></div>
        <div className="task-list">
          {activeEvents.length === 0 && <p style={{ color: 'var(--muted)' }}>Chưa có sự kiện Google Calendar nào.</p>}
          {activeEvents.map((ev) => (
            <div key={ev.id} style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', padding: 10, borderRadius: 8, background: 'var(--row-bg)' }}>
              <div>
                <strong>{ev.source === 'google' ? '📅 ' : '🗓 '}{ev.title}</strong>
                <div style={{ fontSize: 12, color: 'var(--muted)' }}>
                  {ev.date} • {ev.startTime} – {ev.endTime} ({ev.source === 'google' ? 'Google Calendar' : 'WorkHub'})
                </div>
              </div>
              <button
                className="btn btn-danger btn-sm"
                onClick={() =>
                  onSaveWorkspace({
                    ...workspace,
                    updatedAt: new Date().toISOString(),
                    calendarEvents: (workspace.calendarEvents ?? []).map((x) =>
                      x.id === ev.id ? { ...x, deleted: true, updatedAt: new Date().toISOString() } : x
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
  );
}

// ============================================================================
// 3. WORKHUB AI ASSISTANT (GEMINI API + SMART FALLBACK ENGINE)
// ============================================================================
export function WorkHubAiAssistantView({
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
  const [apiKey, setApiKey] = useState(workspace.settings.geminiApiKey ?? '');
  const [selectedTaskId, setSelectedTaskId] = useState(
    workspace.tasks.find((t) => !t.deleted && t.status !== 'done')?.id ?? ''
  );
  const [aiOutput, setAiOutput] = useState('');
  const [suggestedSubtasks, setSuggestedSubtasks] = useState<string[]>([]);
  const [schedulePlan, setSchedulePlan] = useState<Array<{ taskId: string; title: string; timeBlockStart: string }>>([]);
  const [busy, setBusy] = useState(false);

  const activeTasks = workspace.tasks.filter((t) => !t.deleted);
  const openTasks = activeTasks.filter((t) => t.status !== 'done');
  const todayEvents = (workspace.calendarEvents ?? []).filter((e) => !e.deleted && e.date === today);

  const callGemini = async (prompt: string): Promise<string | null> => {
    const key = apiKey.trim();
    if (!key) return null;
    const resp = await fetch(
      `https://generativelanguage.googleapis.com/v1beta/models/gemini-2.0-flash:generateContent?key=${encodeURIComponent(
        key
      )}`,
      {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({
          contents: [{ parts: [{ text: prompt }] }],
        }),
      }
    );
    if (!resp.ok) throw new Error(`Gemini API HTTP ${resp.status}`);
    const data = await resp.json();
    return data?.candidates?.[0]?.content?.parts?.[0]?.text ?? null;
  };

  const saveApiKey = async () => {
    const now = new Date().toISOString();
    await onSaveWorkspace({
      ...workspace,
      updatedAt: now,
      settings: { ...workspace.settings, geminiApiKey: apiKey.trim(), updatedAt: now },
    });
    onFlash('Đã lưu Gemini API Key.');
  };

  const runBreakdown = async () => {
    const target = activeTasks.find((t) => t.id === selectedTaskId);
    if (!target) return;
    setBusy(true);
    try {
      let lines: string[] = [];
      if (apiKey.trim()) {
        const text = await callGemini(
          `Hãy phân rã công việc sau thành đúng 5 việc con (subtasks) ngắn gọn, cụ thể bằng tiếng Việt. Chỉ trả về mỗi dòng 1 việc con, không đánh số:\nCông việc: ${target.title}\nGhi chú: ${target.notes}`
        );
        if (text) {
          lines = text
            .split('\n')
            .map((s) => s.replace(/^[-*•\d.)\s]+/, '').trim())
            .filter(Boolean)
            .slice(0, 6);
        }
      }
      if (lines.length === 0) {
        // Smart local fallback engine
        lines = [
          `Xác định yêu cầu đầu ra & phạm vi cho "${target.title}"`,
          'Chuẩn bị tài liệu, dữ liệu đầu vào và các bên liên quan',
          `Triển khai thực hiện phần lõi của "${target.title}"`,
          'Tự kiểm tra chất lượng, rà soát lỗi & đối chiếu tiêu chí',
          'Bàn giao kết quả, cập nhật tiến độ & lưu biên bản',
        ];
      }
      setSuggestedSubtasks(lines);
      setAiOutput(
        `✨ Đã phân rã "${target.title}" thành ${lines.length} việc con (${
          apiKey.trim() ? 'Gemini AI' : 'Smart Engine nội bộ'
        }). Bấm "Áp dụng vào Task" để chèn ngay!`
      );
    } catch (err) {
      onFlash(`Lỗi AI: ${err instanceof Error ? err.message : String(err)}`);
    } finally {
      setBusy(false);
    }
  };

  const applySubtasks = async () => {
    const target = activeTasks.find((t) => t.id === selectedTaskId);
    if (!target || suggestedSubtasks.length === 0) return;
    const now = new Date().toISOString();
    const additions: SubtaskItem[] = suggestedSubtasks.map((s, idx) => ({
      id: `sub-ai-${Date.now()}-${idx}`,
      title: s,
      done: false,
    }));
    await onSaveWorkspace({
      ...workspace,
      updatedAt: now,
      tasks: workspace.tasks.map((t) =>
        t.id === target.id ? { ...t, subtasks: [...(t.subtasks ?? []), ...additions], updatedAt: now } : t
      ),
    });
    setSuggestedSubtasks([]);
    onFlash(`Đã thêm ${additions.length} việc con vào "${target.title}"!`);
  };

  const runAutoSchedule = () => {
    // Smart time-blocking avoiding Google Calendar meetings
    const prioScore: Record<string, number> = { urgent: 0, high: 1, medium: 2, low: 3 };
    const candidates = openTasks
      .filter((t) => !t.scheduledDate || t.scheduledDate <= today)
      .sort((a, b) => prioScore[a.priority] - prioScore[b.priority])
      .slice(0, 8);

    const busyRanges = todayEvents.map((ev) => {
      const [sh, sm] = ev.startTime.split(':').map(Number);
      const [eh, em] = ev.endTime.split(':').map(Number);
      return { start: (sh || 9) * 60 + (sm || 0), end: (eh || 10) * 60 + (em || 0) };
    });

    let cursor = 8 * 60 + 30; // 08:30
    const plan: Array<{ taskId: string; title: string; timeBlockStart: string }> = [];
    for (const t of candidates) {
      const dur = Math.max(15, t.estimatedMinutes ?? 30);
      // Avoid lunch 12:00-13:30 and calendar meetings
      let guard = 0;
      while (guard < 20) {
        if (cursor >= 12 * 60 && cursor < 13 * 60 + 30) {
          cursor = 13 * 60 + 30;
        }
        const conflict = busyRanges.find((r) => cursor < r.end && cursor + dur > r.start);
        if (conflict) {
          cursor = conflict.end + 5;
        } else {
          break;
        }
        guard++;
      }
      if (cursor + dur > 18 * 60) break;
      const hhmm = `${String(Math.floor(cursor / 60)).padStart(2, '0')}:${String(cursor % 60).padStart(2, '0')}`;
      plan.push({ taskId: t.id, title: t.title, timeBlockStart: hhmm });
      cursor += dur + 10;
    }
    setSchedulePlan(plan);
    setAiOutput(
      `🗓 AI đã tự động xếp lịch ${plan.length} công việc ưu tiên cho hôm nay (${today}), tự động tránh giờ nghỉ trưa và ${todayEvents.length} lịch họp Google Calendar!`
    );
  };

  const applySchedulePlan = async () => {
    if (schedulePlan.length === 0) return;
    const now = new Date().toISOString();
    const map = new Map(schedulePlan.map((p) => [p.taskId, p.timeBlockStart]));
    await onSaveWorkspace({
      ...workspace,
      updatedAt: now,
      tasks: workspace.tasks.map((t) =>
        map.has(t.id) ? { ...t, scheduledDate: today, timeBlockStart: map.get(t.id)!, isInbox: false, updatedAt: now } : t
      ),
    });
    setSchedulePlan([]);
    onFlash('Đã áp dụng lịch trình AI cho hôm nay!');
  };

  const runWeeklySummary = async () => {
    setBusy(true);
    try {
      const done = activeTasks.filter((t) => t.status === 'done');
      const blocked = activeTasks.filter((t) => t.status === 'blocked');
      const overdue = activeTasks.filter((t) => t.status !== 'done' && t.dueDate && t.dueDate < today);
      const totalMin = activeTasks.reduce((a, t) => a + (t.actualMinutes ?? 0), 0);

      let summaryText: string | null = null;
      if (apiKey.trim()) {
        summaryText = await callGemini(
          `Hãy viết báo cáo tóm tắt hiệu suất tuần ngắn gọn bằng tiếng Việt (gồm: Thành tựu, Điểm nghẽn cần gỡ, 3 hành động ưu tiên tuần tới) dựa trên dữ liệu:\n- Hoàn thành: ${done.length}/${activeTasks.length} việc\n- Đang vướng: ${blocked.map((b) => b.title).join('; ') || 'Không'}\n- Quá hạn: ${overdue.map((o) => o.title).join('; ') || 'Không'}\n- Tổng thời gian thực tế: ${formatMinutes(totalMin)}`
        );
      }
      if (!summaryText) {
        summaryText = [
          `# Báo cáo phân tích AI — Tuần ${today}`,
          `• **Hiệu suất hoàn thành:** ${done.length}/${activeTasks.length} công việc (${activeTasks.length ? Math.round((done.length / activeTasks.length) * 100) : 0}%), tổng thời gian tập trung: ${formatMinutes(totalMin)}.`,
          `• **Cảnh báo điểm nghẽn:** ${blocked.length} việc đang vướng, ${overdue.length} việc quá hạn.${blocked.length ? ` Ưu tiên gỡ ngay: ${blocked.slice(0, 3).map((b) => `"${b.title}"`).join(', ')}.` : ' Không có điểm nghẽn lớn.'}`,
          `• **Đề xuất tuần tới:** Tập trung xử lý nhóm việc Khẩn cấp & Quan trọng trước 11h sáng, giới hạn tối đa 3 mục tiêu trọng tâm mỗi ngày.`,
        ].join('\n\n');
      }
      setAiOutput(summaryText);
    } catch (err) {
      onFlash(`Lỗi AI: ${err instanceof Error ? err.message : String(err)}`);
    } finally {
      setBusy(false);
    }
  };

  return (
    <>
      <div className="page-header">
        <div>
          <h2><Bot size={20} style={{ verticalAlign: 'middle', marginRight: 8 }} />Trợ lý AI (WorkHub AI & Gemini)</h2>
          <p>Phân rã công việc con tự động, xếp lịch ngày thông minh tránh lịch họp Google Calendar, và tóm tắt báo cáo tuần.</p>
        </div>
      </div>

      <div className="card">
        <div style={{ display: 'flex', gap: 10, alignItems: 'flex-end', flexWrap: 'wrap' }}>
          <div className="field" style={{ flex: 1, minWidth: 240, marginBottom: 0 }}>
            <label>Google Gemini API Key (tùy chọn — để trống sẽ dùng Smart Engine nội bộ miễn phí)</label>
            <input
              type="password"
              value={apiKey}
              onChange={(e) => setApiKey(e.target.value)}
              placeholder="AIzaSy... (lấy miễn phí tại aistudio.google.com)"
            />
          </div>
          <button className="btn btn-sm" onClick={saveApiKey}>Lưu Key</button>
        </div>
      </div>

      <div className="projects-grid">
        <div className="card">
          <div className="card-header"><h3>1. AI Phân rã công việc con</h3></div>
          <div className="field">
            <label>Chọn công việc cần phân rã</label>
            <select value={selectedTaskId} onChange={(e) => setSelectedTaskId(e.target.value)}>
              {openTasks.map((t) => (
                <option key={t.id} value={t.id}>{t.title}</option>
              ))}
            </select>
          </div>
          <button className="btn btn-primary btn-sm" onClick={runBreakdown} disabled={busy || !selectedTaskId}>
            <Wand2 size={14} /> {busy ? 'Đang suy luận...' : 'Phân rã Subtasks'}
          </button>
          {suggestedSubtasks.length > 0 && (
            <div style={{ marginTop: 10 }}>
              {suggestedSubtasks.map((s, i) => (
                <div key={i} style={{ fontSize: 13, padding: '4px 0' }}>• {s}</div>
              ))}
              <button className="btn btn-primary btn-sm" style={{ marginTop: 8 }} onClick={applySubtasks}>
                + Áp dụng vào Task ngay
              </button>
            </div>
          )}
        </div>

        <div className="card">
          <div className="card-header"><h3>2. AI Tự động lên lịch ngày</h3></div>
          <p style={{ fontSize: 13, color: 'var(--muted)' }}>
            Tự xếp các việc ưu tiên vào khung giờ trống 08:30–17:30, né giờ nghỉ trưa và {todayEvents.length} lịch họp Google Calendar hôm nay.
          </p>
          <div style={{ display: 'flex', gap: 8 }}>
            <button className="btn btn-primary btn-sm" onClick={runAutoSchedule}>
              <Sparkles size={14} /> Gợi ý lịch hôm nay
            </button>
            <button className="btn btn-sm" onClick={runWeeklySummary} disabled={busy}>
              <Send size={14} /> AI Tóm tắt tuần
            </button>
          </div>
          {schedulePlan.length > 0 && (
            <div style={{ marginTop: 10 }}>
              {schedulePlan.map((p) => (
                <div key={p.taskId} style={{ fontSize: 13, padding: '4px 0' }}>
                  <strong>⏰ {p.timeBlockStart}</strong> — {p.title}
                </div>
              ))}
              <button className="btn btn-primary btn-sm" style={{ marginTop: 8 }} onClick={applySchedulePlan}>
                ✓ Áp dụng lịch này
              </button>
            </div>
          )}
        </div>
      </div>

      {aiOutput && (
        <div className="card" style={{ whiteSpace: 'pre-wrap', lineHeight: 1.6, fontSize: 13.5 }}>
          {aiOutput}
        </div>
      )}
    </>
  );
}

// ============================================================================
// 4. TEAM COLLABORATION & WORKLOAD VIEW
// ============================================================================
export function TeamCollaborationView({
  workspace,
  onSaveWorkspace,
  onFlash,
}: {
  workspace: WorkspaceData;
  onSaveWorkspace: (next: WorkspaceData) => Promise<void>;
  onFlash: (msg: string) => void;
}) {
  const [name, setName] = useState('');
  const [email, setEmail] = useState('');
  const [role, setRole] = useState<TeamRole>('editor');
  const [shareProjId, setShareProjId] = useState(workspace.projects.find((p) => !p.deleted)?.id ?? '');

  const members = (workspace.teamMembers ?? []).filter((m) => !m.deleted);
  const activeTasks = workspace.tasks.filter((t) => !t.deleted);
  const activeProjects = workspace.projects.filter((p) => !p.deleted);

  const addMember = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!name.trim() || !email.trim()) return;
    const now = new Date().toISOString();
    const m: TeamMember = {
      id: `mem-${Date.now()}`,
      name: name.trim(),
      email: email.trim().toLowerCase(),
      role,
      color: ['#2563EB', '#10B981', '#7C3AED', '#F59E0B', '#EC4899'][members.length % 5],
      updatedAt: now,
      deleted: false,
    };
    await onSaveWorkspace({ ...workspace, updatedAt: now, teamMembers: [...(workspace.teamMembers ?? []), m] });
    setName('');
    setEmail('');
    onFlash(`Đã thêm thành viên ${m.name}.`);
  };

  const exportProjectBundle = () => {
    const proj = activeProjects.find((p) => p.id === shareProjId);
    if (!proj) return;
    const bundle = {
      type: 'workhub-shared-project-v5',
      exportedAt: new Date().toISOString(),
      project: proj,
      tasks: activeTasks.filter((t) => t.projectId === proj.id),
      members,
    };
    const blob = new Blob([JSON.stringify(bundle, null, 2)], { type: 'application/json' });
    const url = URL.createObjectURL(blob);
    const a = document.createElement('a');
    a.href = url;
    a.download = `workhub-share-${proj.name.replace(/\s+/g, '-')}.json`;
    a.click();
    URL.revokeObjectURL(url);
    onFlash(`Đã xuất gói chia sẻ dự án "${proj.name}" cho thành viên nhóm!`);
  };

  const importProjectBundle = async (e: React.ChangeEvent<HTMLInputElement>) => {
    const file = e.target.files?.[0];
    if (!file) return;
    try {
      const parsed = JSON.parse(await file.text());
      if (!parsed?.project || !Array.isArray(parsed.tasks)) throw new Error('File không đúng chuẩn WorkHub Share.');
      const now = new Date().toISOString();
      const projMap = new Map(workspace.projects.map((p) => [p.id, p]));
      projMap.set(parsed.project.id, { ...parsed.project, updatedAt: now });
      const taskMap = new Map(workspace.tasks.map((t) => [t.id, t]));
      for (const t of parsed.tasks) taskMap.set(t.id, { ...t, updatedAt: now });
      await onSaveWorkspace({
        ...workspace,
        updatedAt: now,
        projects: Array.from(projMap.values()),
        tasks: Array.from(taskMap.values()),
      });
      onFlash(`Đã nhập dự án chia sẻ "${parsed.project.name}" (${parsed.tasks.length} công việc)!`);
    } catch (err) {
      onFlash(`Lỗi nhập gói chia sẻ: ${err instanceof Error ? err.message : String(err)}`);
    }
    e.target.value = '';
  };

  return (
    <>
      <div className="page-header">
        <div>
          <h2><Users size={20} style={{ verticalAlign: 'middle', marginRight: 8 }} />Cộng tác nhóm, Phân công & Workload</h2>
          <p>Quản lý thành viên, theo dõi tải công việc (Workload) từng người và chia sẻ dự án giữa các thành viên.</p>
        </div>
      </div>

      <form className="card" onSubmit={addMember}>
        <div className="form-grid">
          <div className="field">
            <label>Họ tên thành viên</label>
            <input required value={name} onChange={(e) => setName(e.target.value)} placeholder="VD: Nguyễn Văn A" />
          </div>
          <div className="field">
            <label>Email Google</label>
            <input required type="email" value={email} onChange={(e) => setEmail(e.target.value)} placeholder="member@gmail.com" />
          </div>
          <div className="field">
            <label>Vai trò phân quyền</label>
            <select value={role} onChange={(e) => setRole(e.target.value as TeamRole)}>
              <option value="owner">Chủ dự án (Owner)</option>
              <option value="editor">Biên tập / Thực hiện (Editor)</option>
              <option value="viewer">Chỉ xem (Viewer)</option>
            </select>
          </div>
        </div>
        <button type="submit" className="btn btn-primary btn-sm"><UserPlus size={14} /> Thêm thành viên</button>
      </form>

      <div className="card">
        <div className="card-header"><h3>Biểu đồ Tải công việc nhóm (Team Workload)</h3></div>
        <div className="task-list">
          {members.length === 0 && (
            <p style={{ color: 'var(--muted)' }}>Chưa có thành viên nào. Hãy thêm thành viên ở trên rồi phân công trong cửa sổ Sửa công việc.</p>
          )}
          {members.map((m) => {
            const assigned = activeTasks.filter((t) => t.status !== 'done' && t.assigneeEmail === m.email);
            const totalMin = assigned.reduce((a, t) => a + (t.estimatedMinutes ?? 30), 0);
            const totalPts = assigned.reduce((a, t) => a + (t.storyPoints ?? 0), 0);
            const overload = totalMin > 480;
            return (
              <div key={m.id} style={{ padding: 10, borderRadius: 8, background: 'var(--row-bg)' }}>
                <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: 6 }}>
                  <div>
                    <span style={{ display: 'inline-block', width: 10, height: 10, borderRadius: '50%', background: m.color, marginRight: 8 }} />
                    <strong>{m.name}</strong> <span style={{ fontSize: 12, color: 'var(--muted)' }}>({m.email} • {m.role})</span>
                  </div>
                  <div style={{ display: 'flex', alignItems: 'center', gap: 8 }}>
                    <span className="tag" style={{ color: overload ? '#ef4444' : 'var(--primary)' }}>
                      {assigned.length} việc • {formatMinutes(totalMin)} • {totalPts} pts
                    </span>
                    <button
                      className="btn btn-danger btn-sm"
                      onClick={() =>
                        onSaveWorkspace({
                          ...workspace,
                          updatedAt: new Date().toISOString(),
                          teamMembers: (workspace.teamMembers ?? []).map((x) =>
                            x.id === m.id ? { ...x, deleted: true, updatedAt: new Date().toISOString() } : x
                          ),
                        })
                      }
                    >
                      <Trash2 size={12} />
                    </button>
                  </div>
                </div>
                <div className="progress-bar">
                  <div
                    className="progress-fill"
                    style={{
                      width: `${Math.min(100, Math.round((totalMin / 480) * 100))}%`,
                      background: overload ? '#ef4444' : m.color,
                    }}
                  />
                </div>
              </div>
            );
          })}
        </div>
      </div>

      <div className="card">
        <div className="card-header"><h3><Share2 size={16} style={{ verticalAlign: 'middle', marginRight: 6 }} />Chia sẻ & Nhập Dự án nhóm</h3></div>
        <div style={{ display: 'flex', gap: 10, flexWrap: 'wrap', alignItems: 'center' }}>
          <select value={shareProjId} onChange={(e) => setShareProjId(e.target.value)}>
            {activeProjects.map((p) => (
              <option key={p.id} value={p.id}>{p.name}</option>
            ))}
          </select>
          <button className="btn btn-primary btn-sm" onClick={exportProjectBundle}>
            <Download size={14} /> Xuất gói chia sẻ dự án
          </button>
          <label className="btn btn-sm" style={{ cursor: 'pointer' }}>
            <Upload size={14} /> Nhập dự án từ đồng nghiệp
            <input type="file" accept=".json,application/json" style={{ display: 'none' }} onChange={importProjectBundle} />
          </label>
        </div>
      </div>
    </>
  );
}

// ============================================================================
// 5. MIND MAP & INTERACTIVE WHITEBOARD VIEW
// ============================================================================
export function MindMapWhiteboardView({
  today,
  workspace,
  onSaveWorkspace,
  onEditTask,
  onFlash,
}: {
  today: string;
  workspace: WorkspaceData;
  onSaveWorkspace: (next: WorkspaceData) => Promise<void>;
  onEditTask: (task: TaskItem) => void;
  onFlash: (msg: string) => void;
}) {
  const [mode, setMode] = useState<'mindmap' | 'whiteboard'>('mindmap');
  const [nodeLabel, setNodeLabel] = useState('');
  const [parentId, setParentId] = useState('');

  const activeProjects = workspace.projects.filter((p) => !p.deleted);
  const activeTasks = workspace.tasks.filter((t) => !t.deleted);
  const nodes = (workspace.whiteboardNodes ?? []).filter((n) => !n.deleted);

  const addWhiteboardNode = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!nodeLabel.trim()) return;
    const now = new Date().toISOString();
    const idx = nodes.length;
    const node: WhiteboardNode = {
      id: `wb-${Date.now()}`,
      label: nodeLabel.trim(),
      x: 110 + (idx % 4) * 180,
      y: 70 + Math.floor(idx / 4) * 100,
      color: ['#7C3AED', '#2563EB', '#10B981', '#F59E0B'][idx % 4],
      parentId: parentId || null,
      updatedAt: now,
      deleted: false,
    };
    await onSaveWorkspace({
      ...workspace,
      updatedAt: now,
      whiteboardNodes: [...(workspace.whiteboardNodes ?? []), node],
    });
    setNodeLabel('');
    onFlash('Đã thêm nút ý tưởng lên Bảng trắng.');
  };

  const convertNodeToTask = async (node: WhiteboardNode) => {
    const now = new Date().toISOString();
    const task: TaskItem = {
      id: `task-wb-${Date.now()}`,
      projectId: activeProjects[0]?.id ?? 'personal',
      title: node.label,
      notes: 'Tạo từ Bảng trắng ý tưởng (Whiteboard)',
      status: 'todo',
      priority: 'medium',
      progress: 0,
      startDate: today,
      scheduledDate: today,
      dueDate: null,
      estimatedMinutes: 30,
      actualMinutes: 0,
      rescheduleHistory: [],
      createdAt: now,
      updatedAt: now,
      deleted: false,
    };
    await onSaveWorkspace({
      ...workspace,
      updatedAt: now,
      tasks: [task, ...workspace.tasks],
      whiteboardNodes: (workspace.whiteboardNodes ?? []).map((n) =>
        n.id === node.id ? { ...n, linkedTaskId: task.id, updatedAt: now } : n
      ),
    });
    onFlash(`Đã chuyển ý tưởng "${node.label}" thành công việc mới!`);
  };

  return (
    <>
      <div className="page-header">
        <div>
          <h2><GitFork size={20} style={{ verticalAlign: 'middle', marginRight: 8 }} />Sơ đồ tư duy (Mind Map) & Bảng trắng (Whiteboard)</h2>
          <p>Trực quan hóa cây Dự án → Công việc hoặc lên ý tưởng tự do và chuyển 1 chạm thành đầu việc thực thi.</p>
        </div>
        <div style={{ display: 'flex', gap: 6 }}>
          <button className={`chip ${mode === 'mindmap' ? 'active' : ''}`} onClick={() => setMode('mindmap')}>
            🌳 Mind Map Dự án
          </button>
          <button className={`chip ${mode === 'whiteboard' ? 'active' : ''}`} onClick={() => setMode('whiteboard')}>
            🎨 Bảng trắng ý tưởng ({nodes.length})
          </button>
        </div>
      </div>

      {mode === 'mindmap' ? (
        <div className="card" style={{ overflowX: 'auto' }}>
          <div style={{ display: 'flex', alignItems: 'center', gap: 28, padding: 12, minWidth: 680 }}>
            <div style={{ padding: '14px 18px', borderRadius: 12, background: 'var(--primary)', color: '#fff', fontWeight: 700, flexShrink: 0 }}>
              WorkHub ({activeProjects.length} dự án)
            </div>
            <div style={{ display: 'flex', flexDirection: 'column', gap: 14, flex: 1 }}>
              {activeProjects.map((p) => {
                const pTasks = activeTasks.filter((t) => t.projectId === p.id).slice(0, 6);
                return (
                  <div key={p.id} style={{ display: 'flex', alignItems: 'center', gap: 16 }}>
                    <div
                      style={{
                        padding: '10px 14px',
                        borderRadius: 10,
                        border: `2px solid ${p.color}`,
                        background: 'var(--row-bg)',
                        fontWeight: 700,
                        minWidth: 160,
                        flexShrink: 0,
                      }}
                    >
                      {p.name} ({pTasks.length})
                    </div>
                    <div style={{ display: 'flex', flexWrap: 'wrap', gap: 8 }}>
                      {pTasks.map((t) => (
                        <button
                          key={t.id}
                          className="chip"
                          style={{ borderLeft: `3px solid ${t.status === 'done' ? '#10b981' : p.color}` }}
                          onClick={() => onEditTask(t)}
                        >
                          {t.status === 'done' ? '✅ ' : '○ '}
                          {t.title}
                        </button>
                      ))}
                      {pTasks.length === 0 && <span style={{ fontSize: 12, color: 'var(--muted)' }}>(Chưa có việc)</span>}
                    </div>
                  </div>
                );
              })}
            </div>
          </div>
        </div>
      ) : (
        <>
          <form className="card" onSubmit={addWhiteboardNode}>
            <div className="form-grid">
              <div className="field">
                <label>Nội dung ý tưởng / Nhánh mới</label>
                <input required value={nodeLabel} onChange={(e) => setNodeLabel(e.target.value)} placeholder="VD: Tối ưu trang thanh toán..." />
              </div>
              <div className="field">
                <label>Nối từ nút cha (tùy chọn)</label>
                <select value={parentId} onChange={(e) => setParentId(e.target.value)}>
                  <option value="">Nút gốc độc lập</option>
                  {nodes.map((n) => (
                    <option key={n.id} value={n.id}>{n.label}</option>
                  ))}
                </select>
              </div>
            </div>
            <button type="submit" className="btn btn-primary btn-sm"><Plus size={14} /> Thêm lên Bảng trắng</button>
          </form>

          <div className="card" style={{ overflowX: 'auto' }}>
            <svg width="820" height="360" style={{ background: 'var(--row-bg)', borderRadius: 10, display: 'block' }}>
              {nodes.map((n) => {
                const parent = nodes.find((p) => p.id === n.parentId);
                if (!parent) return null;
                return (
                  <line
                    key={`edge-${n.id}`}
                    x1={parent.x + 70}
                    y1={parent.y + 22}
                    x2={n.x + 70}
                    y2={n.y + 22}
                    stroke="#94a3b8"
                    strokeWidth="2"
                  />
                );
              })}
              {nodes.map((n) => (
                <g key={n.id} transform={`translate(${n.x}, ${n.y})`}>
                  <rect width="150" height="44" rx="10" fill={n.color} opacity="0.92" />
                  <text x="75" y="26" textAnchor="middle" fill="#fff" fontSize="12" fontWeight="600">
                    {n.label.length > 18 ? `${n.label.slice(0, 17)}…` : n.label}
                  </text>
                </g>
              ))}
            </svg>

            <div className="task-list" style={{ marginTop: 12 }}>
              {nodes.map((n) => (
                <div key={n.id} style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', padding: 8, borderRadius: 8, background: 'var(--row-bg)' }}>
                  <span>
                    <strong style={{ color: n.color }}>●</strong> {n.label}{' '}
                    {n.linkedTaskId && <span className="tag" style={{ color: '#10b981' }}>Đã chuyển thành Task</span>}
                  </span>
                  <div style={{ display: 'flex', gap: 6 }}>
                    {!n.linkedTaskId && (
                      <button className="btn btn-primary btn-sm" onClick={() => convertNodeToTask(n)}>
                        → Biến thành Task
                      </button>
                    )}
                    <button
                      className="btn btn-danger btn-sm"
                      onClick={() =>
                        onSaveWorkspace({
                          ...workspace,
                          updatedAt: new Date().toISOString(),
                          whiteboardNodes: (workspace.whiteboardNodes ?? []).map((x) =>
                            x.id === n.id ? { ...x, deleted: true, updatedAt: new Date().toISOString() } : x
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
    </>
  );
}
