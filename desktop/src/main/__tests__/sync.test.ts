import test from 'node:test';
import assert from 'node:assert/strict';
import {
  createDefaultWorkspace,
  mergeDailyLogs,
  mergeWorkspaces,
  parseDailyLogMarkdown,
  serializeDailyLogMarkdown,
} from '../syncEngine';
import { DailyLog, WorkspaceData } from '../../shared/types';

test('mergeWorkspaces keeps newer task updates and merges reschedule history', () => {
  const base = createDefaultWorkspace();
  const local: WorkspaceData = structuredClone(base);
  const remote: WorkspaceData = structuredClone(base);

  local.tasks[0].progress = 50;
  local.tasks[0].updatedAt = '2026-12-28T10:00:00.000Z';
  local.tasks[0].rescheduleHistory = [
    {
      fromDate: '2026-12-27',
      toDate: '2026-12-28',
      reason: 'Chờ khách hàng',
      at: '2026-12-27T17:00:00.000Z',
    },
  ];

  remote.tasks[0].progress = 85;
  remote.tasks[0].updatedAt = '2026-12-28T12:00:00.000Z';
  remote.tasks[0].rescheduleHistory = [
    {
      fromDate: '2026-12-28',
      toDate: '2026-12-29',
      reason: 'Bổ sung test trên Android',
      at: '2026-12-28T11:59:00.000Z',
    },
  ];

  const merged = mergeWorkspaces(local, remote);
  const task = merged.tasks.find((t) => t.id === base.tasks[0].id);
  assert.ok(task);
  assert.equal(task.progress, 85);
  assert.equal(task.rescheduleHistory.length, 2);
});

test('daily log markdown roundtrip and LWW merge', () => {
  const log: DailyLog = {
    date: '2026-12-28',
    updatedAt: '2026-12-28T17:35:00.000Z',
    device: 'windows-desktop',
    doneSection: '- Hoàn thành thiết kế schema\n- Cài đặt thông báo Windows',
    statusSection: '- Còn chờ cấu hình OAuth Client ID',
    planSection: '- Test đồng bộ thực tế trên điện thoại Android',
  };

  const md = serializeDailyLogMarkdown(log);
  const parsed = parseDailyLogMarkdown('2026-12-28', md);

  assert.equal(parsed.date, log.date);
  assert.equal(parsed.updatedAt, log.updatedAt);
  assert.equal(parsed.doneSection, log.doneSection);
  assert.equal(parsed.statusSection, log.statusSection);
  assert.equal(parsed.planSection, log.planSection);

  const newerRemote: DailyLog = {
    ...parsed,
    updatedAt: '2026-12-28T18:00:00.000Z',
    device: 'android',
    doneSection: '- Đã bổ sung ghi chú từ Android',
  };

  const winner = mergeDailyLogs(parsed, newerRemote);
  assert.equal(winner?.device, 'android');
  assert.equal(winner?.doneSection, '- Đã bổ sung ghi chú từ Android');
});
