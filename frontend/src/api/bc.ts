import { api, download } from './client';
import type { Collection, DashboardReceipts, ExportInfo, GroupReceipts, PaymentStatus } from './types';

export interface PaymentUpdate {
  status: PaymentStatus;
  paidDate?: string | null;
  paidToAdminId?: number | null;
  notes?: string | null;
}

export async function updatePayment(id: number, body: PaymentUpdate) {
  return (await api.put(`/payments/${id}`, body)).data;
}

export async function generateNextMonth(groupId: number) {
  return (await api.post<Collection>(`/groups/${groupId}/collections/generate-next`)).data;
}

export async function listExports(groupId: number) {
  return (await api.get<ExportInfo[]>(`/groups/${groupId}/exports`)).data;
}

export async function createExport(collectionId: number) {
  return (await api.post<ExportInfo>(`/collections/${collectionId}/export`)).data;
}

export function downloadExport(groupId: number, collectionId: number) {
  return download(`/groups/${groupId}/exports/${collectionId}/download`);
}

export async function groupReceipts(groupId: number) {
  return (await api.get<GroupReceipts>(`/groups/${groupId}/receipts`)).data;
}

export async function dashboardReceipts() {
  return (await api.get<DashboardReceipts>('/dashboard/receipts')).data;
}
