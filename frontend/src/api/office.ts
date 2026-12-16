import { api } from './client';

export interface AdminMoney { adminId: number; adminName: string; received: number; paidOut: number; holding: number }
export interface OfficeSummary {
  totalGroups: number; activeGroups: number; completedGroups: number;
  totalCollected: number; totalPaidToWinners: number; totalFines: number; finePending: number; officeSaving: number;
  deposits: number; withdrawals: number; expenses: number; officeBalance: number;
  pendingPayouts: number; byAdmin: AdminMoney[];
}
export interface OfficeWinnerRow {
  winnerId: number; collectionId: number; groupId: number; groupName: string; monthStart: string; memberName: string; seatNo: number;
  collected: number; fines: number; amountPaid: number | null; saving: number | null;
  paidOn: string | null; paidByAdminId: number | null; paidByName: string | null; notes: string | null;
}
export type EntryType = 'DEPOSIT' | 'WITHDRAWAL' | 'EXPENSE';
export interface OfficeEntry {
  id: number; entryType: EntryType; amount: number; entryDate: string;
  handledByAdminId: number | null; handledByName: string | null; notes: string; createdAt: string;
}
export interface OfficeFilter { groupId?: number | ''; year?: number | ''; month?: number | '' }

function clean(f: OfficeFilter) {
  const p: Record<string, number> = {};
  if (f.groupId) p.groupId = f.groupId;
  if (f.year) p.year = f.year;
  if (f.month) p.month = f.month;
  return p;
}

export const officeSummary = async (f: OfficeFilter = {}) => (await api.get<OfficeSummary>('/office/summary', { params: clean(f) })).data;
export const officeWinners = async (f: OfficeFilter = {}) => (await api.get<OfficeWinnerRow[]>('/office/winners', { params: clean(f) })).data;
export const officeEntries = async (f: OfficeFilter = {}) => (await api.get<OfficeEntry[]>('/office/entries', { params: { ...clean({ year: f.year, month: f.month }) } })).data;
export const savePayout = async (winnerId: number, body: { amountPaid: number; paidOn: string; paidByAdminId?: number | null; notes?: string }) =>
  (await api.put<OfficeWinnerRow>(`/office/winners/${winnerId}/payout`, body)).data;
export const removePayout = async (winnerId: number) => (await api.delete(`/office/winners/${winnerId}/payout`)).data;
export const addEntry = async (body: { entryType: EntryType; amount: number; entryDate: string; handledByAdminId?: number | null; notes: string }) =>
  (await api.post('/office/entries', body)).data;
export const deleteEntry = async (id: number) => (await api.delete(`/office/entries/${id}`)).data;
export const collectedForMonth = async (collectionId: number) =>
  (await api.get<{ collected: number; fines: number }>(`/office/collections/${collectionId}/collected`)).data;
