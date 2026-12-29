import { Notification } from 'electron';
import { LocalStorage } from './storage';
import { todayIsoDate } from './syncEngine';

export class DailyReminderScheduler {
  private timer: NodeJS.Timeout | null = null;
  private lastNotifiedDate: string | null = null;

  constructor(
    private readonly storage: LocalStorage,
    private readonly onOpenDailyReview: () => void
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
    if (!ws.settings.dailyReviewEnabled) return;

    const today = todayIsoDate();
    if (this.lastNotifiedDate === today) return;

    const [targetH, targetM] = ws.settings.dailyReviewTime.split(':').map(Number);
    const now = new Date();
    const nowMinutes = now.getHours() * 60 + now.getMinutes();
    const targetMinutes = targetH * 60 + targetM;

    if (nowMinutes >= targetMinutes) {
      this.lastNotifiedDate = today;
      this.sendDailyReviewNotification();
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

    notification.on('click', () => {
      this.onOpenDailyReview();
    });

    notification.show();
  }
}
