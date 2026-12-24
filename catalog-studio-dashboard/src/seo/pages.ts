export const SITE_ORIGIN = "https://www.catalogstudio.in";
export const SITE_NAME = "Catalog Studio";
export const DEFAULT_OG_IMAGE = `${SITE_ORIGIN}/logo.svg`;

export type SeoFaq = { question: string; answer: string };

export type SeoPage = {
  path: string;
  title: string;
  description: string;
  h1: string;
  index: boolean;
  faqs?: SeoFaq[];
  howTo?: string[];
};

export const PUBLIC_SEO_PAGES: SeoPage[] = [
  {
    path: "/",
    title: "Catalog Studio — Meesho & Flipkart seller tools, label crop, calculator",
    description:
      "Free Meesho and Flipkart label crop, profit calculator, Live Stock wholesale, inventory, GST billing, trending products, AI photo analysis, OMS, and Chrome autofill for Indian sellers.",
    h1: "Crop labels, estimate profit, and fill listings faster",
    index: true,
  },
  {
    path: "/meesho-shipping-label-crop",
    title: "Meesho shipping label crop — 4x6 thermal PDF | Catalog Studio",
    description:
      "Crop Meesho shipping labels online. Remove the invoice, print 4x6 thermal or A4, and download a print-ready PDF. Free tool for Meesho sellers.",
    h1: "Meesho shipping label crop",
    index: true,
    howTo: [
      "Download the shipping label PDF from the Meesho supplier panel.",
      "Upload the PDF on this page.",
      "Choose Label Printer for 4x6 thermal, or A4 Printer for a normal printer.",
      "Download or print at 100% / Actual size so the barcode scans.",
    ],
    faqs: [
      {
        question: "Do I need an account to crop Meesho labels?",
        answer: "No. You can crop Meesho shipping labels on this page without logging in.",
      },
      {
        question: "Does this remove the Meesho tax invoice?",
        answer: "Yes. The crop keeps the shipping label and drops the invoice portion so thermal printers get a clean sticker.",
      },
      {
        question: "Which print size should I use?",
        answer: "Most Meesho sellers print 4x6 inch (100x150 mm) thermal labels. Use A4 if you print on a regular printer.",
      },
    ],
  },
  {
    path: "/shipping-label-crop",
    title: "Flipkart shipping label crop — thermal or A4 | Catalog Studio",
    description:
      "Crop Flipkart shipping labels online. Detect label size, drop the invoice, and download thermal or A4 print-ready PDFs. Free Flipkart seller tool.",
    h1: "Flipkart shipping label crop",
    index: true,
    howTo: [
      "Download the label PDF from Flipkart Seller Hub.",
      "Upload the PDF on this page.",
      "Choose a thermal label printer or A4 sheet.",
      "Print at 100% so Ekart and courier barcodes stay scannable.",
    ],
    faqs: [
      {
        question: "Can I crop Flipkart labels without logging in?",
        answer: "Yes. The Flipkart label crop tool on this page works without an account.",
      },
      {
        question: "Does it separate the Flipkart tax invoice?",
        answer: "Yes. Catalog Studio crops the shipping label and leaves the invoice off the thermal sticker.",
      },
    ],
  },
  {
    path: "/amazon-shipping-label-crop",
    title: "Amazon shipping label crop — 4x6 thermal | Catalog Studio",
    description:
      "Crop Amazon shipping labels for thermal or A4 printers. Upload the PDF, crop, and download a print-ready file. Free tool for Amazon India sellers.",
    h1: "Amazon shipping label crop",
    index: true,
    howTo: [
      "Download the shipping label PDF from Amazon Seller Central.",
      "Upload the PDF on this page.",
      "Choose Label Printer or A4 Printer.",
      "Download and print at Actual size.",
    ],
    faqs: [
      {
        question: "Is Amazon label crop free to try?",
        answer: "Yes. You can crop Amazon shipping labels on this page without creating an account.",
      },
    ],
  },
  {
    path: "/calculator",
    title: "Meesho profit calculator — GST, RTO, margin | Catalog Studio",
    description:
      "Free Meesho profit calculator. Estimate GST, shipping, returns, RTO, packing, and monthly margin before you list a product.",
    h1: "Meesho profit calculator",
    index: true,
    howTo: [
      "Pick your Meesho category so shipping fills in.",
      "Enter selling price, product cost, GST, packing, returns, and RTO.",
      "Read profit per order and monthly estimate before you list.",
    ],
    faqs: [
      {
        question: "Does the Meesho calculator include GST and RTO?",
        answer: "Yes. It uses settlement math for GST, returns, packing, ads, and RTO so you can see real margin.",
      },
      {
        question: "Do I need to log in to use the calculator?",
        answer: "No. The profit calculator on this page works without an account.",
      },
    ],
  },
  {
    path: "/merge-pdf",
    title: "Merge shipping label PDFs | Catalog Studio",
    description:
      "Merge multiple cropped shipping label PDFs into one print-ready file. Free PDF merge for Meesho, Flipkart, and Amazon sellers.",
    h1: "Merge shipping label PDFs",
    index: true,
    howTo: [
      "Choose two or more cropped label PDF files.",
      "Merge them into one print-ready PDF.",
      "Download and print the combined file.",
    ],
  },
  {
    path: "/chrome-extension",
    title: "Meesho GST HSN Chrome extension autofill | Catalog Studio",
    description:
      "Catalog Studio Autofill fills GST, HSN, manufacturer, and packer fields on Meesho Add Single Catalog. You review and submit the listing yourself.",
    h1: "Catalog Studio Chrome extension",
    index: true,
    faqs: [
      {
        question: "Does the extension submit Meesho listings automatically?",
        answer: "No. It fills catalog fields. You always review and submit the listing yourself.",
      },
    ],
  },
  {
    path: "/wholesale-live-stock",
    title: "Wholesale live stock catalog for retailers | Catalog Studio",
    description:
      "Browse wholesale live stock, book sizes and colors, apply coupons, and download GST tax invoices. Catalog Studio Live Stock for Indian retailers and sellers.",
    h1: "Wholesale live stock for sellers",
    index: true,
    howTo: [
      "Create a Catalog Studio account or sign in.",
      "Open Live Stock and browse supplier catalogs by category.",
      "Book sizes and colors, apply a coupon if you have one, and place the order.",
      "Download the GST tax invoice from your bill history.",
    ],
    faqs: [
      {
        question: "Can I browse wholesale live stock without an account?",
        answer: "You can read how Live Stock works on this page. Catalog browsing and booking open after you sign in.",
      },
      {
        question: "Does Live Stock include GST invoices?",
        answer: "Yes. After a wholesale order is billed, you can download the GST tax invoice from Catalog Studio.",
      },
    ],
  },
  {
    path: "/inventory-management",
    title: "Inventory management for Meesho Flipkart Amazon sellers | Catalog Studio",
    description:
      "Manage seller inventory by SKU, size, and color. Track on-hand, reserved, and available stock for marketplace orders in Catalog Studio.",
    h1: "Inventory management for marketplace sellers",
    index: true,
    howTo: [
      "Sign in to your Catalog Studio workspace.",
      "Open Inventory and search by SKU, product, size, or color.",
      "Update on-hand quantity when stock arrives or is corrected.",
      "Use available stock before you list, pack, or dispatch orders.",
    ],
    faqs: [
      {
        question: "Does inventory show reserved and available quantity?",
        answer: "Yes. Catalog Studio inventory shows on-hand, reserved, and available units for each SKU variant.",
      },
      {
        question: "Is inventory management public?",
        answer: "This page explains the product. Your stock numbers stay private in the signed-in workspace.",
      },
    ],
  },
  {
    path: "/gst-billing",
    title: "GST billing and tax invoices for sellers | Catalog Studio",
    description:
      "GST billing for Indian sellers: save billing address, pay Catalog Studio plans, and download wholesale GST tax invoices from Live Stock orders.",
    h1: "GST billing and tax invoices",
    index: true,
    howTo: [
      "Create an account and save your GST billing address.",
      "Use Live Stock or supplier billing to generate GST tax invoices.",
      "Open bills or transactions to download invoices and review payments.",
    ],
    faqs: [
      {
        question: "Can Catalog Studio create GST tax invoices?",
        answer: "Yes. Wholesale Live Stock orders can produce GST tax invoices that buyers and suppliers can download.",
      },
      {
        question: "Where do I save GST billing details?",
        answer: "Sign in and open billing address in settings. Those details are used on invoices and payments.",
      },
    ],
  },
  {
    path: "/trending-products",
    title: "Trending products on Meesho Flipkart Amazon | Catalog Studio",
    description:
      "Research trending products on Flipkart, Amazon, and Meesho by category. Check price, rating, and listing signals before you source or list.",
    h1: "Trending products for marketplace sellers",
    index: true,
    howTo: [
      "Sign in to Catalog Studio.",
      "Open Trending products and pick Flipkart, Amazon, or Meesho.",
      "Choose a category and review bestsellers, prices, and ratings.",
      "Use the research before you buy stock or create a listing.",
    ],
    faqs: [
      {
        question: "Which marketplaces does trending research cover?",
        answer: "Catalog Studio trending research covers Flipkart, Amazon, and Meesho categories.",
      },
      {
        question: "Do I need an account to see live trending lists?",
        answer: "Yes. This page explains the product. Live category lists open in the signed-in workspace.",
      },
    ],
  },
  {
    path: "/ai-product-analysis",
    title: "AI product analysis for marketplace listings | Catalog Studio",
    description:
      "Upload product photos and get AI titles, attributes, and marketplace fields for Meesho, Flipkart, and Amazon. You review every field before listing.",
    h1: "AI product analysis from photos",
    index: true,
    howTo: [
      "Sign in and open AI photo analyze.",
      "Upload or capture product photos and choose the marketplace.",
      "Review the drafted title, attributes, and listing fields.",
      "Use the reviewed details yourself. Catalog Studio does not submit the listing for you.",
    ],
    faqs: [
      {
        question: "Does AI product analysis submit my Meesho listing?",
        answer: "No. It drafts listing fields from photos. You review the result and submit on the marketplace yourself.",
      },
      {
        question: "Can I analyze products without logging in?",
        answer: "This page explains the product. Photo analysis runs in the signed-in workspace because it uses your account quota.",
      },
    ],
  },
  {
    path: "/contact",
    title: "Contact Catalog Studio support",
    description:
      "Contact Catalog Studio for Meesho, Flipkart, and Amazon seller tools, Live Stock, inventory, GST billing, trending research, AI analysis, and label crop help.",
    h1: "Contact and support",
    index: true,
    howTo: [
      "Send the enquiry form with your name, email, and question.",
      "Or email support@catalogstudio.in.",
      "For formal complaints, use the Grievance Officer page.",
    ],
    faqs: [
      {
        question: "How fast does Catalog Studio support reply?",
        answer: "The team aims to reply within 1 business day for seller onboarding, tools, OMS, wholesale, and billing questions.",
      },
    ],
  },
  {
    path: "/privacy",
    title: "Privacy policy | Catalog Studio",
    description: "How Catalog Studio collects and uses seller account, listing, and tool data.",
    h1: "Privacy policy",
    index: true,
  },
  {
    path: "/terms",
    title: "Terms of Service | Catalog Studio",
    description: "Terms of Service for the Catalog Studio seller workspace and Chrome extension.",
    h1: "Terms of Service",
    index: true,
  },
  {
    path: "/refund-policy",
    title: "Refund policy | Catalog Studio",
    description: "Refund policy for Catalog Studio subscriptions and paid seller tools.",
    h1: "Refund Policy",
    index: true,
  },
  {
    path: "/grievance",
    title: "Grievance officer | Catalog Studio",
    description: "Grievance officer contact for Catalog Studio under Indian IT rules.",
    h1: "Grievance Officer",
    index: true,
  },
];

const PUBLIC_BY_PATH = new Map(PUBLIC_SEO_PAGES.map((page) => [page.path, page]));

const PRIVATE_PREFIXES = [
  "/dashboard",
  "/admin",
  "/tools",
  "/orders",
  "/products",
  "/inventory",
  "/subscription",
  "/settings",
  "/support",
  "/live-stock",
  "/supplier",
  "/promo-campaigns",
  "/referrals",
  "/transactions",
  "/analytics",
  "/trending",
  "/shoot",
  "/analysis",
  "/templates",
  "/profiles",
  "/marketplaces",
  "/extension",
  "/app-guide",
  "/tutorials",
  "/tips",
  "/billing-address",
  "/login",
  "/register",
  "/forgot-password",
  "/reset-password",
];

export function seoPageForPath(pathname: string): SeoPage {
  const exact = PUBLIC_BY_PATH.get(pathname);
  if (exact) return exact;
  const isPrivate = PRIVATE_PREFIXES.some((prefix) => pathname === prefix || pathname.startsWith(`${prefix}/`));
  const authTitle =
    pathname === "/login"
      ? `Sign in | ${SITE_NAME}`
      : pathname === "/register"
        ? `Create account | ${SITE_NAME}`
        : `${SITE_NAME} workspace`;
  return {
    path: pathname,
    title: isPrivate ? authTitle : SITE_NAME,
    description: "Catalog Studio seller workspace for Meesho, Flipkart, and Amazon.",
    h1: SITE_NAME,
    index: false,
  };
}

export function canonicalUrl(path: string) {
  if (path === "/") return `${SITE_ORIGIN}/`;
  return `${SITE_ORIGIN}${path}`;
}

export function escapeHtml(value: string) {
  return value
    .replaceAll("&", "&amp;")
    .replaceAll("<", "&lt;")
    .replaceAll(">", "&gt;")
    .replaceAll('"', "&quot;");
}
