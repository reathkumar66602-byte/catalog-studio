import { api } from "../../api/client";
import type {
  AudiencePreview,
  AudienceTargeting,
  GeoCity,
  GeoState,
  InterestCategory,
  MarketingConsent,
  PromoCampaign,
  PromoCampaignAnalytics,
  PromoCopySuggestResult,
  PromoPaymentRow,
  PromoQuote,
  PromoSmsPreview,
  PromoTestSendResult,
  PromoUpsert,
  SmsTemplateShape,
} from "./types";

function data<T>(promise: Promise<{ data: { data: T } }>) {
  return promise.then((res) => res.data.data);
}

export const promoCampaignApi = {
  capabilities: () =>
    data(api.get("/promo-campaigns/capabilities")) as Promise<{ channels: PromoQuote["capabilities"] }>,

  quote: (payload: {
    channels: PromoUpsert["channels"];
    audienceBand: PromoUpsert["audienceBand"];
    recurrenceCount: number;
    intervalClass: string;
    recipientLimit?: number;
  }) => data(api.post("/promo-campaigns/quote", payload)) as Promise<PromoQuote>,

  previewAudience: (payload: AudienceTargeting) =>
    data(api.post("/promo-campaigns/audience/preview", payload)) as Promise<AudiencePreview>,

  testSend: (payload: {
    channels: PromoUpsert["channels"];
    description: string;
    smsTemplateShape?: SmsTemplateShape;
    smsGreeting?: string;
  }) => data(api.post("/promo-campaigns/test-send", payload)) as Promise<PromoTestSendResult>,

  previewSms: (payload: { smsTemplateShape?: SmsTemplateShape; smsGreeting?: string }) =>
    data(api.post("/promo-campaigns/sms/preview", payload)) as Promise<PromoSmsPreview>,

  suggestCopy: (payload: {
    kind?: string;
    draftTitle?: string;
    draftDescription?: string;
    ctaText?: string;
    landingPageUrl?: string;
    hasImage?: boolean;
    hasLink?: boolean;
  }) => data(api.post("/promo-campaigns/copy/suggest", payload)) as Promise<PromoCopySuggestResult>,

  interests: () => data(api.get("/interests")) as Promise<InterestCategory[]>,

  geoStates: (country = "IN") =>
    data(api.get("/geo/states", { params: { country } })) as Promise<GeoState[]>,

  geoCities: (params?: { stateIds?: number[]; states?: string[] }) =>
    data(
      api.get("/geo/cities", {
        params: {
          stateIds: params?.stateIds?.length ? params.stateIds.join(",") : undefined,
          states: params?.states?.length ? params.states.join(",") : undefined,
        },
      }),
    ) as Promise<GeoCity[]>,

  myInterests: () => data(api.get("/me/interests")) as Promise<InterestCategory[]>,

  updateMyInterests: (interestUuids: string[]) =>
    data(api.put("/me/interests", { interestUuids })) as Promise<InterestCategory[]>,

  marketingConsents: () =>
    data(api.get("/me/marketing-consents")) as Promise<MarketingConsent[]>,

  updateMarketingConsent: (channel: MarketingConsent["channel"], status: MarketingConsent["status"]) =>
    data(api.put("/me/marketing-consents", { channel, status })) as Promise<MarketingConsent>,

  listMine: () => data(api.get("/promo-campaigns")) as Promise<PromoCampaign[]>,

  listHistory: (params?: { page?: number; size?: number; status?: string[] }) =>
    data(
      api.get("/promo-campaigns/history", {
        params: {
          page: params?.page ?? 0,
          size: params?.size ?? 20,
          status: params?.status?.length ? params.status.join(",") : undefined,
        },
      }),
    ) as Promise<{
      content: PromoCampaign[];
      page: number;
      size: number;
      totalElements: number;
      totalPages: number;
    }>,

  searchAudienceUsers: (q: string, page = 0, size = 20) =>
    data(api.get("/promo-campaigns/audience/users", { params: { q, page, size } })) as Promise<{
      content: Array<{
        id: number;
        uuid: string;
        name: string;
        email: string;
        mobile?: string | null;
        role: string;
      }>;
      page: number;
      size: number;
      totalElements: number;
    }>,

  resolveAudienceContacts: (lines: string[]) =>
    data(api.post("/promo-campaigns/audience/resolve-contacts", { lines })) as Promise<{
      content: Array<{
        id: number;
        uuid: string;
        name: string;
        email: string;
        mobile?: string | null;
        role: string;
      }>;
      page: number;
      size: number;
      totalElements: number;
    }>,

  analytics: () => data(api.get("/promo-campaigns/analytics")) as Promise<PromoCampaignAnalytics>,

  listPayments: () => data(api.get("/promo-campaigns/payments")) as Promise<PromoPaymentRow[]>,

  get: (id: string) => data(api.get(`/promo-campaigns/${id}`)) as Promise<PromoCampaign>,

  create: (payload: PromoUpsert) =>
    data(api.post("/promo-campaigns", payload)) as Promise<PromoCampaign>,

  update: (id: string, payload: PromoUpsert) =>
    data(api.put(`/promo-campaigns/${id}`, payload)) as Promise<PromoCampaign>,

  submit: (id: string) =>
    data(api.post(`/promo-campaigns/${id}/submit`)) as Promise<PromoCampaign>,

  checkout: (
    id: string,
    payload?: { customerPhone?: string; couponCode?: string },
  ) => data(api.post(`/promo-campaigns/${id}/checkout`, payload || {})) as Promise<PromoCampaign>,

  cancel: (id: string) =>
    data(api.post(`/promo-campaigns/${id}/cancel`)) as Promise<PromoCampaign>,

  uploadImage: async (id: string, file: File) => {
    const form = new FormData();
    form.append("file", file);
    return data(api.post(`/promo-campaigns/${id}/images`, form)) as Promise<PromoCampaign>;
  },

  deleteImage: (id: string, imageId: string) =>
    data(api.delete(`/promo-campaigns/${id}/images/${imageId}`)) as Promise<PromoCampaign>,

  adminList: (status?: string) =>
    data(api.get("/admin/promo-campaigns", { params: status ? { status } : undefined })) as Promise<
      PromoCampaign[]
    >,

  adminGet: (id: string) =>
    data(api.get(`/admin/promo-campaigns/${id}`)) as Promise<PromoCampaign>,

  approve: (id: string) =>
    data(api.post(`/admin/promo-campaigns/${id}/approve`)) as Promise<PromoCampaign>,

  reject: (id: string, reason: string) =>
    data(api.post(`/admin/promo-campaigns/${id}/reject`, { reason })) as Promise<PromoCampaign>,

  requestChanges: (id: string, comment: string) =>
    data(api.post(`/admin/promo-campaigns/${id}/request-changes`, { comment })) as Promise<PromoCampaign>,

  resendPayment: (id: string) =>
    data(api.post(`/admin/promo-campaigns/${id}/resend-payment`)) as Promise<PromoCampaign>,
};
