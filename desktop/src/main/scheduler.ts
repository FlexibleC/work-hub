import { Notification } from 'electron';
import { LocalStorage } from './storage';
import { todayIsoDate } from './syncEngine';

export class DailyReminderScheduler {
  private timer: NodeJS.Timeout | null = null;
  private lastEveningNotifiedDate: string | null = null;
  private lastMorningNotifiedDate: string | null = null;
  private notifiedTaskReminders = new Set<string>();

  constructor(
    private readonly storage: LocalStorage,
    private readonly onOpenTab: (tab: string) => void
  ) {}

  start(): void {
    if (this.timer) clearInterval(this.timer);
    this.timer = setInterval(() => this.checkAndNotify(), 30_000);
  }

  stop(): void {
    if (this.timer) {
      clearInterval(this.timer);
      this.timer = null;
    }
  }

  private checkAndNotify(): void {
    const ws = this.storage.readWorkspace();
    const today = todayIsoDate();
    const now = new Date();
    const nowMinutes = now.getHours() * 60 + now.getMinutes();

    // 1. Morning Planning Ritual notification
    if (ws.settings.dailyReviewEnabled && ws.settings.morningPlanTime) {
      const [mh, mm] = ws.settings.morningPlanTime.split(':').map(Number);
      if (
        !Number.isNaN(mh) &&
        !Number.isNaN(mm) &&
        this.lastMorningNotifiedDate !== today &&
        nowMinutes >= mh * 60 + mm &&
        nowMinutes <= mh * 60 + mm + 5
      ) {
        this.lastMorningNotifiedDate = today;
        const todayCount = ws.tasks.filter(
          (t) => !t.deleted && t.status !== 'done' && t.scheduledDate === today
        ).length;
        const n = new Notification({
          title: 'WorkHub — Lên kế hoạch buổi sáng',
          body: `Hôm nay bạn có ${todayCount} đầu việc dự kiến. Nhấn để kiểm tra quỹ giờ & sắp xếp ưu tiên.`,
        });
        n.on('click', () => this.onOpenTab('tasks'));
        n.show();
      }
    }

    // 2. Evening Daily Shutdown / Review notification
    if (ws.settings.dailyReviewEnabled && this.lastEveningNotifiedDate !== today) {
      const [targetH, targetM] = ws.settings.dailyReviewTime.split(':').map(Number);
      if (!Number.isNaN(targetH) && !Number.isNaN(targetM) && nowMinutes >= targetH * 60 + targetM) {
        this.lastEveningNotifiedDate = today;
        this.sendDailyReviewNotification();
      }
    }

    // 3. Per-task exact reminder notifications (YYYY-MM-DDTHH:mm)
    const nowStamp = `${today}T${String(now.getHours()).padStart(2, '0')}:${String(
      now.getMinutes()
    ).padStart(2, '0')}`;
    for (const task of ws.tasks) {
      if (task.deleted || task.status === 'done' || !task.reminderAt) continue;
      const key = `${task.id}@${task.reminderAt}`;
      if (this.notifiedTaskReminders.has(key)) continue;
      if (task.reminderAt <= nowStamp && task.reminderAt.slice(0, 10) === today) {
        this.notifiedTaskReminders.add(key);
        const n = new Notification({
          title: `WorkHub — Nhắc việc: ${task.title}`,
          body: task.notes || 'Đã đến giờ xử lý đầu việc bạn đã đặt nhắc.',
          urgency: 'critical',
        });
        n.on('click', () => this.onOpenTab('tasks'));
        n.show();
      }
    }
  }

  sendDailyReviewNotification(): void {
    const ws = this.storage.readWorkspace();
    const today = todayIsoDate();
    const pendingToday = ws.tasks.filter(
      (t) => !t.deleted && t.status !== 'done' && t.scheduledDate && t.scheduledDate <= today
    ).length;

    const body =
      pendingToday > 0
        ? `Bạn còn ${pendingToday} đầu việc cần cập nhật thực trạng hoặc dời lịch. Nhấn để chốt ngày & ghi nhật ký ngay.`
        : 'Tất cả việc hôm nay đã hoàn thành! Nhấn để ghi lại nhật ký công việc hôm nay.';

    const notification = new Notification({
      title: 'WorkHub — Đến giờ chốt ngày & ghi nhật ký',
      body,
      urgency: 'critical',
    });

    notification.on('click', () => this.onOpenTab('review'));
    notification.show();
  }
}
