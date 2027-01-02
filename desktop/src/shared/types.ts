export type ProjectCategory = 'project' | 'personal';
export type ProjectStatus = 'active' | 'on_hold' | 'completed' | 'archived';
export type TaskStatus = 'todo' | 'in_progress' | 'blocked' | 'done';
export type TaskPriority = 'low' | 'medium' | 'high' | 'urgent';
export type RecurrenceType = 'none' | 'daily' | 'weekly' | 'monthly';
export type EisenhowerQuadrant = 'do_now' | 'schedule' | 'delegate' | 'eliminate';

export type CustomFieldType = 'text' | 'number' | 'currency' | 'dropdown' | 'checkbox' | 'url';
export type GoalTargetType = 'number' | 'currency' | 'boolean' | 'tasks';
export type SprintStatus = 'planned' | 'active' | 'completed';
export type AutomationTrigger = 'status_changed' | 'priority_changed' | 'all_subtasks_done' | 'task_created';
export type AutomationAction = 'add_tag' | 'set_priority' | 'set_status' | 'add_comment';

export interface Space {
  id: string;
  name: string;
  icon: string;
  color: string;
  description: string;
  updatedAt: string;
  deleted: boolean;
}

export interface CustomFieldDef {
  id: string;
  name: string;
  type: CustomFieldType;
  options?: string[];
  projectId?: string | null;
  updatedAt: string;
  deleted: boolean;
}

export interface GoalTarget {
  id: string;
  title: string;
  type: GoalTargetType;
  currentValue: number;
  targetValue: number;
  unit?: string;
  linkedTaskIds?: string[];
}

export interface Goal {
  id: string;
  title: string;
  description: string;
  spaceId?: string | null;
  dueDate?: string | null; // YYYY-MM-DD
  color: string;
  targets: GoalTarget[];
  updatedAt: string;
  deleted: boolean;
}

export interface DocPage {
  id: string;
  title: string;
  content: string; // Markdown
  spaceId?: string | null;
  projectId?: string | null;
  pinned?: boolean;
  tags?: string[];
  updatedAt: string;
  deleted: boolean;
}

export interface Sprint {
  id: string;
  name: string;
  goal: string;
  startDate: string; // YYYY-MM-DD
  endDate: string;   // YYYY-MM-DD
  status: SprintStatus;
  updatedAt: string;
  deleted: boolean;
}

export interface TaskTemplate {
  id: string;
  name: string;
  defaultTitle: string;
  defaultNotes: string;
  defaultPriority: TaskPriority;
  defaultEstimatedMinutes: number;
  defaultStoryPoints?: number;
  defaultTags: string[];
  defaultSubtasks: string[];
  updatedAt: string;
  deleted: boolean;
}

export interface AutomationRule {
  id: string;
  name: string;
  enabled: boolean;
  trigger: AutomationTrigger;
  triggerValue: string;
  action: AutomationAction;
  actionValue: string;
  updatedAt: string;
  deleted: boolean;
}

export interface TimeEntry {
  id: string;
  taskId: string;
  date: string; // YYYY-MM-DD
  minutes: number;
  note: string;
  createdAt: string;
}

export interface TaskComment {
  id: string;
  text: string;
  author: string;
  createdAt: string;
  isSystem?: boolean;
}

export interface SubtaskItem {
  id: string;
  title: string;
  done: boolean;
}

export interface MilestoneItem {
  id: string;
  title: string;
  targetDate: string; // YYYY-MM-DD
  done: boolean;
}

export interface MeetingNoteItem {
  id: string;
  date: string; // YYYY-MM-DD
  title: string;
  content: string;
}

export interface Project {
  id: string;
  spaceId?: string | null;
  name: string;
  description: string;
  color: string;
  category: ProjectCategory;
  status: ProjectStatus;
  lists?: string[];
  milestones?: MilestoneItem[];
  meetingNotes?: MeetingNoteItem[];
  updatedAt: string;
  deleted: boolean;
}

export interface RescheduleEntry {
  fromDate: string | null;
  toDate: string;
  reason: string;
  at: string;
}

export interface TaskItem {
  id: string;
  projectId: string | null;
  listName?: string | null;
  sprintId?: string | null;
  title: string;
  notes: string;
  status: TaskStatus;
  priority: TaskPriority;
  progress: number;
  startDate?: string | null;      // YYYY-MM-DD (for Gantt/Timeline)
  scheduledDate: string | null;
  dueDate: string | null;
  isInbox?: boolean;
  estimatedMinutes?: number;
  actualMinutes?: number;
  storyPoints?: number;
  timeBlockStart?: string | null; // HH:mm
  reminderAt?: string | null;     // YYYY-MM-DDTHH:mm
  recurrence?: RecurrenceType;
  tags?: string[];
  eisenhower?: EisenhowerQuadrant;
  links?: string[];
  subtasks?: SubtaskItem[];
  blockedBy?: string[];           // IDs of prerequisite tasks
  customFields?: Record<string, string>;
  comments?: TaskComment[];
  assigneeEmail?: string | null;
  assigneeName?: string | null;
  googleCalendarEventId?: string | null;
  completedAt?: string | null;    // YYYY-MM-DD (for Sprint Burndown Chart)
  rescheduleHistory: RescheduleEntry[];
  createdAt: string;
  updatedAt: string;
  deleted: boolean;
}

export interface CalendarEventItem {
  id: string;
  title: string;
  date: string;       // YYYY-MM-DD
  startTime: string;  // HH:mm
  endTime: string;    // HH:mm
  description?: string;
  source: 'google' | 'workhub';
  externalId?: string | null;
  linkedTaskId?: string | null;
  updatedAt: string;
  deleted: boolean;
}

export type TeamRole = 'owner' | 'editor' | 'viewer';

export interface TeamMember {
  id: string;
  name: string;
  email: string;
  role: TeamRole;
  color: string;
  updatedAt: string;
  deleted: boolean;
}

export interface WhiteboardNode {
  id: string;
  label: string;
  x: number;
  y: number;
  color: string;
  parentId?: string | null;
  linkedTaskId?: string | null;
  updatedAt: string;
  deleted: boolean;
}

export interface WorkspaceSettings {
  dailyReviewEnabled: boolean;
  dailyReviewTime: string; // HH:mm (24h)
  morningPlanTime?: string; // HH:mm (24h)
  dailyCapacityMinutes?: number; // default 480 (8h)
  pomodoroMinutes?: number;      // default 25
  autoSyncIntervalMinutes: number;
  theme?: 'light' | 'dark';
  geminiApiKey?: string;
  googleCalendarIcalUrl?: string;
  googleCalendarAccessToken?: string;
  updatedAt: string;
}

export interface WorkspaceData {
  schemaVersion: 1;
  updatedAt: string;
  spaces?: Space[];
  projects: Project[];
  tasks: TaskItem[];
  customFields?: CustomFieldDef[];
  goals?: Goal[];
  docs?: DocPage[];
  sprints?: Sprint[];
  templates?: TaskTemplate[];
  automations?: AutomationRule[];
  timeEntries?: TimeEntry[];
  calendarEvents?: CalendarEventItem[];
  teamMembers?: TeamMember[];
  whiteboardNodes?: WhiteboardNode[];
  settings: WorkspaceSettings;
}

export interface DailyLog {
  date: string; // YYYY-MM-DD
  updatedAt: string;
  device: string;
  doneSection: string;
  statusSection: string;
  planSection: string;
  rawMarkdown?: string;
}

export interface OAuthConfig {
  clientId: string;
  clientSecret: string;
}

export interface DriveSyncStatus {
  connected: boolean;
  accountEmail?: string;
  lastSyncedAt?: string;
  syncing: boolean;
  pendingSync?: boolean;
  error?: string;
  folderName: string;
}
