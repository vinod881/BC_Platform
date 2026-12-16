export type AdminRole = 'SUPER_ADMIN' | 'ADMIN';
export type GroupStatus = 'ACTIVE' | 'CLOSED' | 'ARCHIVED';
export type MemberStatus = 'ACTIVE' | 'INACTIVE';
export type PaymentStatus = 'PENDING' | 'PAID';
export type CollectionStatus = 'OPEN' | 'LOCKED';
export type NotificationKind = 'BEFORE_BC' | 'ON_BC' | 'AFTER_BC' | 'OVERDUE';
export type NotificationStatus = 'PENDING' | 'SENT' | 'DISMISSED';

export interface PageResponse<T> {
  content: T[];
  page: number;
  size: number;
  totalElements: number;
  totalPages: number;
}

export interface Me {
  id: number;
  username: string;
  fullName: string;
  role: AdminRole;
  mustChangePassword: boolean;
}

export interface TokenResponse {
  accessToken: string;
  expiresInSeconds: number;
  admin: Me;
}

export interface Group {
  id: number;
  name: string;
  monthlyAmount: number;
  seats: number;
  durationMonths: number;
  startMonth: string;
  endMonth: string;
  bcDay: number;
  dueDay: number;
  status: GroupStatus;
  notes: string | null;
  memberCount: number;
  createdAt: string;
  closedAt: string | null;
}

export interface GroupOption {
  id: number;
  name: string;
  status: GroupStatus;
}

export interface GroupSummary {
  groupId: number;
  name: string;
  totalCollected: number;
  pendingToDate: number;
  monthsGenerated: number;
  monthsTotal: number;
  winnersCount: number;
  activeMembers: number;
  seats: number;
}

export interface GroupForm {
  name: string;
  monthlyAmount: number;
  seats: number;
  durationMonths: number;
  startMonth: string;
  bcDay: number;
  dueDay: number;
  notes: string;
}

export interface Member {
  id: number;
  groupId: number;
  groupName: string;
  seatNo: number;
  name: string;
  phone: string | null;
  email: string | null;
  language: string | null;
  details: string | null;
  monthlyAmount: number;
  joiningDate: string | null;
  status: MemberStatus;
  hasWon: boolean;
  createdAt: string;
}

export interface ImportResult {
  created: number;
  warnings: string[];
  errors: string[];
}

export interface Collection {
  id: number;
  groupId: number;
  groupName: string;
  month: string;
  bcDate: string;
  dueDate: string;
  status: CollectionStatus;
  paidCount: number;
  pendingCount: number;
  collectedAmount: number;
  pendingAmount: number;
  winnerMemberId: number | null;
  winnerName: string | null;
  winnerSeatNo: number | null;
}

export interface Payment {
  id: number;
  collectionId: number;
  month: string;
  dueDate: string;
  collectionStatus: CollectionStatus;
  groupId: number;
  groupName: string;
  memberId: number;
  seatNo: number;
  memberName: string;
  memberPhone: string | null;
  amountDue: number;
  fineAmount: number;
  amountPaid: number;
  status: PaymentStatus;
  paidDate: string | null;
  paidToAdminId: number | null;
  paidToName: string | null;
  receiptNo: string | null;
  notes: string | null;
  late: boolean;
  overdue: boolean;
  updatedAt: string;
}

export interface Winner {
  id: number;
  groupId: number;
  collectionId: number;
  month: string;
  memberId: number;
  seatNo: number;
  memberName: string;
  memberPhone: string | null;
  payoutAmount: number;
  totalPaidByMember: number;
  selectedBy: string;
  notes: string | null;
  selectedAt: string;
}

export interface EligibleMember {
  memberId: number;
  seatNo: number;
  name: string;
  paidThisMonth: boolean;
  alreadyWon: boolean;
}

export interface AuditLog {
  id: number;
  adminUsername: string | null;
  action: string;
  entityType: string | null;
  entityId: string | null;
  details: string | null;
  ipAddress: string | null;
  createdAt: string;
}

export interface ReceiverCard {
  configured: boolean;
  adminId: number | null;
  name: string;
  monthAmount: number;
  monthCount: number;
  totalAmount: number;
}

export interface DashboardGroup {
  groupId: number;
  groupName: string;
  monthlyAmount: number;
  seats: number;
  durationMonths: number;
  monthNumber: number;
  collected: number;
  pending: number;
  paidCount: number;
  pendingCount: number;
}

export interface Dashboard {
  month: string;
  totalGroups: number;
  activeMembers: number;
  monthlyCollection: number;
  pendingAmount: number;
  expectedAmount: number;
  fineCollected: number;
  finePending: number;
  pendingMembers: number;
  paidToAjay: ReceiverCard;
  paidToAkash: ReceiverCard;
  todaysPaymentsCount: number;
  todaysPaymentsAmount: number;
  upcomingWinners: { groupId: number; groupName: string; collectionId: number; bcDate: string; daysLeft: number; winnerSelected: boolean }[];
  monthlyTrend: { month: string; collected: number; pending: number }[];
  groupBreakdown: DashboardGroup[];
  receivedBy: { adminId: number | null; name: string; amount: number; count: number }[];
  recentActivities: AuditLog[];
}

export interface NotificationItem {
  id: number;
  kind: NotificationKind;
  groupId: number;
  groupName: string;
  memberId: number;
  seatNo: number;
  memberName: string;
  memberPhone: string | null;
  notificationDate: string;
  message: string;
  status: NotificationStatus;
  whatsappUrl: string | null;
  handledAt: string | null;
  handledBy: string | null;
}

export interface Admin {
  id: number;
  username: string;
  fullName: string;
  role: AdminRole;
  enabled: boolean;
  mustChangePassword: boolean;
  lastLoginAt: string | null;
  createdAt: string;
}

export interface AdminLookup {
  id: number;
  fullName: string;
}

export interface BackupInfo {
  filename: string;
  sizeBytes: number;
  createdAt: string;
  kind: 'auto' | 'manual' | 'prerestore';
}

export interface ExportInfo {
  collectionId: number;
  month: string;
  fileName: string;
  path: string;
  sizeBytes: number;
  generatedAt: string;
}

export type MessageStatus = 'QUEUED' | 'SENDING' | 'SENT' | 'DELIVERED' | 'FAILED';
export type MessageChannel = 'WHATSAPP' | 'EMAIL';

export interface MessageLog {
  id: number;
  type: string;
  channel: MessageChannel;
  provider: string | null;
  memberId: number | null;
  memberName: string;
  phone: string | null;
  email: string | null;
  groupId: number | null;
  groupName: string | null;
  language: string;
  subject: string | null;
  message: string;
  status: MessageStatus;
  retries: number;
  maxRetries: number;
  sentAt: string | null;
  createdAt: string;
  error: string | null;
  createdBy: string;
}

export interface MessagingStats {
  total: number;
  sent: number;
  delivered: number;
  failed: number;
  pending: number;
  retries: number;
  scheduled: number;
}

export interface ChannelStatus {
  channel: MessageChannel;
  enabled: boolean;
  provider: string | null;
  configured: boolean;
  hint: string;
  providers: string[];
}

export interface MessagingStatus {
  channels: ChannelStatus[];
  timezone: string;
  reminderTime: string;
  lastRunDate: string | null;
  lastRunStatus: string | null;
  lastRunDetails: string | null;
}

export interface MessageTemplate {
  id: number;
  code: string;
  description: string;
  language: string;
  subject: string;
  body: string;
  updatedBy: string | null;
  updatedAt: string | null;
}

export interface TemplateList {
  codes: Record<string, string>;
  placeholders: string[];
  templates: MessageTemplate[];
}

export type CampaignKind = 'GREETING' | 'BROADCAST';
export type CampaignAudience = 'ALL' | 'GROUP' | 'MEMBERS';

export interface Campaign {
  id: number;
  kind: CampaignKind;
  occasion: string;
  title: string;
  subject: string | null;
  body: string | null;
  audience: CampaignAudience;
  groupId: number | null;
  groupName: string | null;
  selectedMembers: number;
  whatsapp: boolean;
  email: boolean;
  scheduledAt: string;
  state: 'SCHEDULED' | 'PROCESSING' | 'DONE' | 'CANCELLED' | 'FAILED';
  recipients: number;
  createdBy: string;
  processedAt: string | null;
  errorMessage: string | null;
}

export interface ReceiverAmount {
  adminId: number;
  name: string;
  count: number;
  amount: number;
}

export interface MonthReceipts {
  collectionId: number;
  month: string;
  status: string;
  receivers: ReceiverAmount[];
  unassignedCount: number;
  unassignedAmount: number;
}

export interface GroupReceipts {
  groupId: number;
  groupName: string;
  totals: ReceiverAmount[];
  months: MonthReceipts[];
}

export interface BcReceipt {
  groupId: number;
  groupName: string;
  monthCount: number;
  monthAmount: number;
  totalCount: number;
  totalAmount: number;
}

export interface ReceiverBlock {
  adminId: number;
  name: string;
  monthCount: number;
  monthAmount: number;
  totalCount: number;
  totalAmount: number;
  groups: BcReceipt[];
}

export interface DashboardReceipts {
  month: string;
  receivers: ReceiverBlock[];
  unassignedCount: number;
  unassignedAmount: number;
}
