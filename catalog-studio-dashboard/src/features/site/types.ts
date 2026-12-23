export type SiteBranding = {
  siteName: string;
  tagline?: string;
  heroTitle: string;
  heroSubtitle?: string;
  logoUrl?: string;
  primaryColor?: string;
  accentColor?: string;
  heroBackground?: string;
  footerText?: string;
};

export type SitePublic = {
  branding: SiteBranding;
  support: { email: string; phone?: string; whatsapp?: string };
  enquiry: { enabled: boolean; intro?: string; successMessage?: string };
};

export type EnquiryAdminItem = {
  id: string;
  name: string;
  email: string;
  phone?: string;
  storeName?: string;
  subject?: string;
  message: string;
  status: string;
  replyBody?: string | null;
  repliedAt?: string | null;
  createdAt: string;
};

export type EnquiryInboxPage = {
  content: EnquiryAdminItem[];
  number: number;
  size: number;
  totalElements: number;
  totalPages: number;
  counts: {
    all: number;
    newCount: number;
    readCount: number;
    repliedCount: number;
    archivedCount: number;
  };
};

export type AdminSiteBundle = {
  settings: SiteBranding & {
    supportEmail: string;
    mailFromEmail?: string;
    mailFromName?: string;
    supportPhone?: string;
    enquiryEnabled: boolean;
    enquiryIntro?: string;
    enquirySuccessMessage?: string;
  };
  enquiries: EnquiryAdminItem[];
};

export const FALLBACK_SITE: SitePublic = {
  branding: {
    siteName: "Catalog Studio",
    tagline: "Seller tools for listings, labels, and growth",
    heroTitle: "Crop labels, estimate profit, and fill listings faster",
    heroSubtitle:
      "Catalog Studio crops Flipkart and Meesho shipping labels in your browser, estimates Meesho margins, and pairs a Chrome extension that fills GST and HSN. You always submit the listing yourself.",
    logoUrl: "/logo.svg",
    primaryColor: "#0f766e",
    accentColor: "#38bdf8",
    heroBackground: "#07111f",
    footerText:
      "Catalog Studio helps sellers crop shipping labels, estimate profit, and autofill marketplace listings. You always submit the listing yourself.",
  },
  support: { email: "support@catalogstudio.in", whatsapp: "917290942427" },
  enquiry: {
    enabled: true,
    intro: "Ask Catalog Studio about label crop, the profit calculator, wholesale live stock, or the Chrome extension.",
    successMessage: "Thanks. We received your enquiry and will reply from the support email on file.",
  },
};
