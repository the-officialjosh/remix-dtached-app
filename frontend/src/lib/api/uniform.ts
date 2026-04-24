import { request, downloadFile } from './client';

export type UniformStatus =
  | 'DRAFT'
  | 'PENDING'
  | 'QUOTED'
  | 'PAID'
  | 'IN_PRODUCTION'
  | 'SHIPPED'
  | 'DELIVERED'
  | 'CANCELLED'
  | 'QUOTE_DECLINED';

export type UniformDesignPath = 'STANDARD' | 'CUSTOM';

export interface UniformRequestDraftBody {
  shippingStreet?: string;
  shippingApt?: string;
  shippingCity?: string;
  shippingProvince?: string;
  shippingPostal?: string;
  neededByDate?: string;
  firstEventDate?: string;
  primaryColor?: string;
  secondaryColor?: string;
  designPath?: UniformDesignPath;
  templateId?: number;
  fontChoice?: string;
  namesOnBack?: boolean;
  designNotes?: string;
  roster?: Array<{
    playerId?: number | null;
    playerName: string;
    jerseyNumber?: number | null;
    jerseySize?: string;
    shortsSize?: string;
  }>;
}

export interface UniformRosterItemDto {
  id: number;
  playerId: number | null;
  playerName: string;
  jerseyNumber: number | null;
  jerseySize: string | null;
  shortsSize: string | null;
}

export interface UniformRequestDto {
  id: number;
  teamId: number;
  teamName: string;
  status: UniformStatus;
  shippingStreet: string | null;
  shippingApt: string | null;
  shippingCity: string | null;
  shippingProvince: string | null;
  shippingPostal: string | null;
  neededByDate: string | null;
  firstEventDate: string | null;
  designPath: UniformDesignPath | null;
  templateId: number | null;
  primaryColor: string | null;
  secondaryColor: string | null;
  fontChoice: string | null;
  namesOnBack: boolean | null;
  designNotes: string | null;
  quoteAmountCents: number | null;
  quoteCurrency: string | null;
  quoteNotes: string | null;
  submittedAt: string | null;
  quotedAt: string | null;
  roster: UniformRosterItemDto[];
  files?: Array<{
    id: number;
    kind: 'LOGO' | 'DESIGN_REFERENCE';
    originalFilename: string;
    sizeBytes: number;
    downloadUrl: string;
  }>;
}

export interface UniformTemplateDto {
  id: number;
  code: string;
  displayName: string;
  previewUrl: string;
  displayOrder: number;
}

export const uniformsApi = {
  // Coach
  getOrCreateDraft: (teamId: number) =>
    request<UniformRequestDto>('POST', `/coach/uniform-requests/teams/${teamId}/draft`),
  get: (id: number) => request<UniformRequestDto>('GET', `/coach/uniform-requests/${id}`),
  saveDraft: (id: number, body: UniformRequestDraftBody) =>
    request<UniformRequestDto>('PUT', `/coach/uniform-requests/${id}`, {
      body: body as Record<string, unknown>,
    }),
  submit: (id: number) =>
    request<UniformRequestDto>('POST', `/coach/uniform-requests/${id}/submit`),
  listTemplates: () =>
    request<UniformTemplateDto[]>('GET', '/coach/uniform-requests/templates'),
  uploadFile: (id: number, file: File, kind: 'LOGO' | 'DESIGN_REFERENCE') => {
    const fd = new FormData();
    fd.append('file', file);
    fd.append('kind', kind);
    return request<{ id: number; downloadUrl: string }>(
      'POST',
      `/coach/uniform-requests/${id}/files`,
      { formData: fd },
    );
  },
  deleteFile: (id: number, fileId: number) =>
    request<void>('DELETE', `/coach/uniform-requests/${id}/files/${fileId}`),
  teamHistory: (teamId: number) =>
    request<UniformRequestDto[]>('GET', `/coach/uniform-requests/teams/${teamId}/history`),

  // Admin
  adminList: (status?: UniformStatus) =>
    request<UniformRequestDto[]>('GET', '/admin/uniform-requests', { params: { status } }),
  adminGet: (id: number) =>
    request<UniformRequestDto>('GET', `/admin/uniform-requests/${id}`),
  sendQuote: (
    id: number,
    body: { amountCents: number; currency: string; quoteNotes?: string },
  ) =>
    request<UniformRequestDto>('POST', `/admin/uniform-requests/${id}/quote`, {
      body: body as unknown as Record<string, unknown>,
    }),
  adminDownloadFactoryPdf: (id: number) =>
    downloadFile(`/admin/uniform-requests/${id}/factory-pdf`, `uniform-request-${id}.pdf`),
  adminDownloadRosterCsv: (id: number) =>
    downloadFile(`/admin/uniform-requests/${id}/roster.csv`, `uniform-roster-${id}.csv`),
};
