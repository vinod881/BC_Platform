import { api, download } from './client';
import type { Campaign, CampaignAudience, CampaignKind, MessageLog, MessagingStats, MessagingStatus, PageResponse, TemplateList } from './types';

export interface HistoryFilter {
  from?: string;
  to?: string;
  groupId?: number | '';
  memberId?: number | '';
  type?: string;
  status?: string;
  channel?: string;
  q?: string;
}

function clean(filter: HistoryFilter): Record<string, string | number> {
  const out: Record<string, string | number> = {};
  Object.entries(filter).forEach(([k, v]) => {
    if (v !== undefined && v !== '' && v !== null) out[k] = v as string | number;
  });
  return out;
}

export const getStatus = async () => (await api.get<MessagingStatus>('/messaging/status')).data;
export const getStats = async (f: HistoryFilter) => (await api.get<MessagingStats>('/messaging/stats', { params: clean({ ...f, status: undefined, q: undefined }) })).data;
export const getHistory = async (f: HistoryFilter, page: number, size: number) =>
  (await api.get<PageResponse<MessageLog>>('/messaging/history', { params: { ...clean(f), page, size } })).data;
export const exportHistory = (f: HistoryFilter) => download('/messaging/history/export', clean(f));
export const retryMessage = async (id: number) => (await api.post<MessageLog>(`/messaging/history/${id}/retry`)).data;
export const getTemplates = async () => (await api.get<TemplateList>('/messaging/templates')).data;
export const saveTemplate = async (t: { code: string; language: string; subject: string; body: string }) => (await api.put('/messaging/templates', t)).data;
export const deleteTemplate = async (code: string, language: string) => (await api.delete(`/messaging/templates/${code}/${language}`)).data;
export const getCampaignOptions = async () => (await api.get<{ occasions: Record<string, string>; topics: Record<string, string> }>('/messaging/campaigns/options')).data;
export const getCampaigns = async () => (await api.get<Campaign[]>('/messaging/campaigns')).data;
export const cancelCampaign = async (id: number) => (await api.post<Campaign>(`/messaging/campaigns/${id}/cancel`)).data;
export const sendTest = async (channel: string, to: string) => (await api.post<{ queued: number; detail: string }>('/messaging/test', { channel, to })).data;

export interface CampaignInput {
  kind: CampaignKind;
  occasion: string;
  title: string;
  subject: string | null;
  body: string | null;
  audience: CampaignAudience;
  groupId: number | null;
  memberIds: number[];
  whatsapp: boolean;
  email: boolean;
  scheduledAt: string | null;
}
export const createCampaign = async (c: CampaignInput) => (await api.post<Campaign>('/messaging/campaigns', c)).data;

export interface ManualWhatsAppItem {
  id: number;
  type: string;
  memberName: string;
  phone: string;
  groupName: string | null;
  message: string;
  createdAt: string;
}

export const getWhatsAppQueue = async () => (await api.get<ManualWhatsAppItem[]>('/messaging/whatsapp-queue')).data;
export const markWhatsAppSent = async (id: number) => (await api.post(`/messaging/whatsapp-queue/${id}/sent`)).data;
export const skipWhatsApp = async (id: number) => (await api.post(`/messaging/whatsapp-queue/${id}/skip`)).data;

export type WhatsAppKind = 'BC_REMINDER' | 'BC_DAY' | 'WINNER' | 'PENDING_PAYMENT';
export const composeWhatsApp = async (paymentId: number, kind: WhatsAppKind) =>
  (await api.post<{ phone: string; text: string }>('/messaging/whatsapp-compose', { paymentId, kind })).data;
