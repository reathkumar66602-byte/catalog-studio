import { BrowserRouter, Navigate, Route, Routes } from "react-router-dom";
import { QueryClient, QueryClientProvider } from "@tanstack/react-query";
import { AuthProvider } from "./store/auth";
import { LanguageProvider } from "./i18n/LanguageProvider";
import { ProtectedRoute } from "./routes/ProtectedRoute";
import { AdminRoute } from "./routes/AdminRoute";
import { SuperAdminRoute } from "./routes/SuperAdminRoute";
import { FeatureRoute } from "./routes/FeatureRoute";
import { AppLayout } from "./layout/AppLayout";
import { LoginPage } from "./features/auth/LoginPage";
import { RegisterPage } from "./features/auth/RegisterPage";
import { ForgotPasswordPage } from "./features/auth/ForgotPasswordPage";
import { ResetPasswordPage } from "./features/auth/ResetPasswordPage";
import { DashboardPage } from "./pages/DashboardPage";
import { AnalyzePage } from "./features/analysis/AnalyzePage";
import { ReviewPage } from "./features/analysis/ReviewPage";
import { ProductsPage } from "./features/products/ProductsPage";
import { TemplatesPage, ProfilesPage } from "./features/templates/TemplatesPage";
import { MarketplacesPage } from "./features/marketplaces/MarketplacesPage";
import { AmazonOAuthLoginPage } from "./features/marketplaces/AmazonOAuthLoginPage";
import { OrderManagerPage } from "./features/oms/OrderManagerPage";
import { AnalysisHistoryPage } from "./features/analysis/AnalysisHistoryPage";
import { ExtensionPage } from "./features/extension/ExtensionPage";
import { ExtensionBridge } from "./features/extension/ExtensionBridge";
import { SubscriptionPage } from "./features/subscription/SubscriptionPage";
import { SubscriptionPaymentPage } from "./features/subscription/SubscriptionPaymentPage";
import { SubscriptionPaymentResultPage } from "./features/subscription/SubscriptionPaymentResultPage";
import { SettingsPage } from "./features/settings/SettingsPage";
import { SecurityExplainPage } from "./features/settings/SecurityExplainPage";
import { BillingAddressPage } from "./features/settings/BillingAddressPage";
import { EmailTemplatesPage } from "./features/settings/EmailTemplatesPage";
import { ShoppingInterestsPage } from "./features/settings/ShoppingInterestsPage";
import { LabelsHubPage } from "./features/labels/LabelsHubPage";
import { MergePdfPage } from "./features/labels/MergePdfPage";
import { MeeshoCropPage } from "./features/labels/MeeshoCropPage";
import { FlipkartCropPage } from "./features/labels/FlipkartCropPage";
import { AmazonCropPage } from "./features/labels/AmazonCropPage";
import { MeeshoCalculatorPage } from "./features/calculator/MeeshoCalculatorPage";
import { ShootPage } from "./features/shoot/ShootPage";
import { TrendingPage } from "./features/trending/TrendingPage";
import { TipsPage } from "./features/tips/TipsPage";
import { AppGuidePage } from "./features/tips/AppGuidePage";
import { TutorialsPage } from "./features/tips/TutorialsPage";
import { TipsAdminPage } from "./features/admin/TipsAdminPage";
import { PromoCampaignsAdminPage } from "./features/admin/PromoCampaignsAdminPage";
import { PromoCampaignsPage } from "./features/promocampaigns/PromoCampaignsPage";
import { PromoCampaignDetailPage } from "./features/promocampaigns/PromoCampaignDetailPage";
import { PromoCampaignPaymentResultPage } from "./features/promocampaigns/PromoCampaignPaymentResultPage";
import { PromoCampaignHistoryPage } from "./features/promocampaigns/PromoCampaignHistoryPage";
import { PromoCampaignPaymentsPage } from "./features/promocampaigns/PromoCampaignPaymentsPage";
import { PromoCampaignAnalyticsPage } from "./features/promocampaigns/PromoCampaignAnalyticsPage";
import { InventoryPage } from "./features/inventory/InventoryPage";
import { SalesAnalyticsPage } from "./features/analytics/SalesAnalyticsPage";
import { TermsOfServicePage, RefundPolicyPage, GrievanceOfficerPage } from "./features/site/LegalPages";
import { AuditLogsAdminPage } from "./features/admin/AuditLogsAdminPage";
import { SystemHealthAdminPage } from "./features/admin/SystemHealthAdminPage";
import { LiveStockPage } from "./features/wholesale/LiveStockPage";
import { WholesaleProductDetailPage } from "./features/wholesale/WholesaleProductDetailPage";
import { BuyerOrdersPage } from "./features/wholesale/BuyerOrdersPage";
import { BuyerBillHistoryPage, SupplierBillHistoryPage } from "./features/wholesale/BillHistoryPage";
import { SupplierStorePage } from "./features/wholesale/SupplierStorePage";
import { SupplierInventoryPage } from "./features/wholesale/SupplierInventoryPage";
import { SupplierKhataLedgerPage } from "./features/wholesale/SupplierKhataLedgerPage";
import { SupplierOrdersPage } from "./features/wholesale/SupplierOrdersPage";
import { SupplierCouponsPage } from "./features/wholesale/SupplierCouponsPage";
import { SupplierTeamPage } from "./features/wholesale/SupplierTeamPage";
import { StoreSeatPayPage } from "./features/wholesale/StoreSeatPayPage";
import { StoreSeatsAdminPage } from "./features/admin/StoreSeatsAdminPage";
import { GstMultiStoreAdminPage } from "./features/admin/GstMultiStoreAdminPage";
import { useTheme } from "./hooks/useTheme";
import { SiteProvider } from "./features/site/useSite";
import { MarketingLayout } from "./features/site/MarketingLayout";
import { LandingPage } from "./features/site/LandingPage";
import { ContactPage, ExtensionMarketingPage, PrivacyPolicyPage } from "./features/site/ExtensionMarketingPage";
import { SiteAdminPage } from "./features/admin/SiteAdminPage";
import { CouponsAdminPage } from "./features/admin/CouponsAdminPage";
import { BillingAdminPage } from "./features/admin/BillingAdminPage";
import { ReferralsPage } from "./features/referrals/ReferralsPage";
import { AdminPaymentsPage } from "./features/admin/AdminPaymentsPage";
import { CloudCostAdminPage } from "./features/admin/CloudCostAdminPage";
import { IntegrationsAdminPage } from "./features/admin/IntegrationsAdminPage";
import { UsersAdminPage } from "./features/admin/UsersAdminPage";
import { ExpiringPlansAdminPage } from "./features/admin/ExpiringPlansAdminPage";
import { AccessAdminPage } from "./features/admin/AccessAdminPage";
import { StaffAdminPage } from "./features/admin/StaffAdminPage";
import { SupportTicketsAdminPage } from "./features/admin/SupportTicketsAdminPage";
import { SupportTicketDetailAdminPage } from "./features/admin/SupportTicketDetailAdminPage";
import { SupportSettingsAdminPage } from "./features/admin/SupportSettingsAdminPage";
import { SupportHubPage } from "./features/support/SupportHubPage";
import { MyTicketsPage } from "./features/support/MyTicketsPage";
import { TicketDetailPage } from "./features/support/TicketDetailPage";
import { TransactionHistoryPage } from "./features/subscription/TransactionHistoryPage";
import { EntitlementGate } from "./routes/EntitlementGate";
import { GlobalNetworkLoader } from "./components/GlobalNetworkLoader";
import { PwaInstallBanner } from "./components/PwaInstallBanner";
import { SeoManager } from "./seo/SeoManager";
import { PublicToolGuide } from "./seo/PublicToolGuide";
import { PublicToolShell } from "./features/site/MarketingLayout";
import {
  AiAnalysisMarketingPage,
  BillingMarketingPage,
  InventoryMarketingPage,
  LiveStockMarketingPage,
  TrendingMarketingPage,
} from "./features/site/ProductMarketingPage";

const queryClient = new QueryClient();

export default function App() {
  useTheme();
  return (
    <QueryClientProvider client={queryClient}>
      <AuthProvider>
        <LanguageProvider>
        <SiteProvider>
          <GlobalNetworkLoader />
          <ExtensionBridge />
          <PwaInstallBanner />
          <BrowserRouter>
            <SeoManager />
            <Routes>
              <Route element={<MarketingLayout />}>
                <Route path="/" element={<LandingPage />} />
                <Route
                  path="/shipping-label-crop"
                  element={
                    <PublicToolShell>
                      <FlipkartCropPage />
                      <PublicToolGuide path="/shipping-label-crop" />
                    </PublicToolShell>
                  }
                />
                <Route
                  path="/meesho-shipping-label-crop"
                  element={
                    <PublicToolShell>
                      <MeeshoCropPage />
                      <PublicToolGuide path="/meesho-shipping-label-crop" />
                    </PublicToolShell>
                  }
                />
                <Route
                  path="/amazon-shipping-label-crop"
                  element={
                    <PublicToolShell>
                      <AmazonCropPage />
                      <PublicToolGuide path="/amazon-shipping-label-crop" />
                    </PublicToolShell>
                  }
                />
                <Route
                  path="/merge-pdf"
                  element={
                    <PublicToolShell>
                      <MergePdfPage />
                      <PublicToolGuide path="/merge-pdf" />
                    </PublicToolShell>
                  }
                />
                <Route
                  path="/calculator"
                  element={
                    <>
                      <MeeshoCalculatorPage />
                      <PublicToolGuide path="/calculator" />
                    </>
                  }
                />
                <Route path="/chrome-extension" element={<ExtensionMarketingPage />} />
                <Route path="/wholesale-live-stock" element={<LiveStockMarketingPage />} />
                <Route path="/inventory-management" element={<InventoryMarketingPage />} />
                <Route path="/gst-billing" element={<BillingMarketingPage />} />
                <Route path="/trending-products" element={<TrendingMarketingPage />} />
                <Route path="/ai-product-analysis" element={<AiAnalysisMarketingPage />} />
                <Route path="/privacy" element={<PrivacyPolicyPage />} />
                <Route path="/terms" element={<TermsOfServicePage />} />
                <Route path="/refund-policy" element={<RefundPolicyPage />} />
                <Route path="/grievance" element={<GrievanceOfficerPage />} />
                <Route path="/contact" element={<ContactPage />} />
              </Route>
              <Route path="/login" element={<LoginPage />} />
              <Route path="/register" element={<RegisterPage />} />
              <Route path="/forgot-password" element={<ForgotPasswordPage />} />
              <Route path="/reset-password" element={<ResetPasswordPage />} />
              {/* Amazon SP-API OAuth Login URI (must preserve query params before auth). */}
              <Route path="/marketplaces/amazon/oauth" element={<AmazonOAuthLoginPage />} />
              <Route element={<ProtectedRoute />}>
                <Route element={<EntitlementGate />}>
                  <Route element={<AppLayout />}>
                  <Route path="/dashboard" element={<DashboardPage />} />
                  <Route element={<FeatureRoute feature="trending" />}>
                    <Route path="/trending" element={<TrendingPage />} />
                  </Route>
                  <Route element={<FeatureRoute feature="shoot" />}>
                    <Route path="/shoot" element={<ShootPage />} />
                  </Route>
                  <Route path="/products/analyze" element={<AnalyzePage />} />
                  <Route path="/products/:id/review" element={<ReviewPage />} />
                  <Route path="/products" element={<ProductsPage />} />
                  <Route path="/templates" element={<TemplatesPage />} />
                  <Route path="/profiles" element={<ProfilesPage />} />
                  <Route path="/marketplaces" element={<MarketplacesPage />} />
                  <Route path="/orders" element={<OrderManagerPage />} />
                  <Route element={<FeatureRoute feature="analysis" />}>
                    <Route path="/analysis" element={<AnalysisHistoryPage />} />
                  </Route>
                  <Route element={<FeatureRoute feature="labels" />}>
                    <Route path="/tools/labels" element={<LabelsHubPage />} />
                    <Route path="/tools/labels/merge" element={<MergePdfPage />} />
                    <Route path="/tools/labels/meesho" element={<MeeshoCropPage />} />
                    <Route path="/tools/labels/flipkart" element={<FlipkartCropPage />} />
                    <Route path="/tools/labels/amazon" element={<AmazonCropPage />} />
                  </Route>
                  <Route element={<FeatureRoute feature="meesho_calculator" />}>
                    <Route path="/tools/meesho-calculator" element={<MeeshoCalculatorPage />} />
                  </Route>
                  <Route element={<FeatureRoute feature="billing_address" />}>
                    <Route path="/billing-address" element={<BillingAddressPage />} />
                  </Route>
                  <Route element={<FeatureRoute feature="extension" />}>
                    <Route path="/extension" element={<ExtensionPage />} />
                  </Route>
                  <Route path="/app-guide" element={<AppGuidePage />} />
                  <Route element={<FeatureRoute feature="ecommerce_tutorials" />}>
                    <Route path="/tutorials" element={<TutorialsPage />} />
                  </Route>
                  <Route path="/tips" element={<TipsPage />} />
                  <Route element={<FeatureRoute feature="inventory" />}>
                    <Route path="/inventory" element={<InventoryPage />} />
                  </Route>
                  <Route element={<FeatureRoute feature="sales_analytics" />}>
                    <Route path="/analytics/sales" element={<SalesAnalyticsPage />} />
                  </Route>
                  <Route element={<FeatureRoute feature="live_stock" />}>
                    <Route path="/live-stock" element={<LiveStockPage />} />
                    <Route path="/live-stock/orders" element={<BuyerOrdersPage />} />
                    <Route path="/live-stock/receipts" element={<BuyerOrdersPage />} />
                    <Route path="/live-stock/bills" element={<BuyerBillHistoryPage />} />
                    <Route path="/live-stock/:idOrSlug" element={<WholesaleProductDetailPage />} />
                  </Route>
                  <Route element={<FeatureRoute feature="wholesale_supplier" />}>
                    <Route path="/supplier/store" element={<SupplierStorePage />} />
                    <Route path="/supplier/team" element={<SupplierTeamPage />} />
                    <Route path="/supplier/seat-pay" element={<StoreSeatPayPage />} />
                    <Route path="/supplier/inventory" element={<SupplierInventoryPage />} />
                    <Route path="/supplier/coupons" element={<SupplierCouponsPage />} />
                    <Route path="/supplier/orders" element={<SupplierOrdersPage />} />
                    <Route path="/supplier/bills" element={<SupplierBillHistoryPage />} />
                    <Route path="/supplier/khata" element={<SupplierKhataLedgerPage />} />
                  </Route>
                  <Route element={<FeatureRoute feature="subscription" />}>
                    <Route path="/subscription" element={<SubscriptionPage />} />
                    <Route path="/subscription/pay" element={<SubscriptionPaymentPage />} />
                    <Route path="/subscription/payment-result" element={<SubscriptionPaymentResultPage />} />
                  </Route>
                  <Route path="/referrals" element={<ReferralsPage />} />
                  <Route element={<FeatureRoute feature="transactions" />}>
                    <Route path="/transactions" element={<TransactionHistoryPage />} />
                  </Route>
                  <Route element={<FeatureRoute feature="settings" />}>
                    <Route path="/settings" element={<SettingsPage />} />
                    <Route path="/settings/security" element={<SecurityExplainPage />} />
                  </Route>
                  <Route path="/support" element={<SupportHubPage />} />
                  <Route path="/support/tickets" element={<MyTicketsPage />} />
                  <Route path="/support/tickets/:id" element={<TicketDetailPage />} />
                  <Route path="/promo-campaigns" element={<PromoCampaignsPage />} />
                  <Route path="/promo-campaigns/payment-result" element={<PromoCampaignPaymentResultPage />} />
                  <Route path="/promo-campaigns/history" element={<PromoCampaignHistoryPage />} />
                  <Route path="/promo-campaigns/payments" element={<PromoCampaignPaymentsPage />} />
                  <Route path="/promo-campaigns/analytics" element={<PromoCampaignAnalyticsPage />} />
                  <Route path="/promo-campaigns/:id" element={<PromoCampaignDetailPage />} />
                  <Route element={<AdminRoute />}>
                    <Route path="/admin/users" element={<UsersAdminPage />} />
                    <Route path="/admin/expiring-plans" element={<ExpiringPlansAdminPage />} />
                    <Route path="/admin/access" element={<AccessAdminPage />} />
                    <Route path="/admin/site" element={<SiteAdminPage />} />
                    <Route path="/admin/coupons" element={<CouponsAdminPage />} />
                    <Route path="/admin/stores" element={<StoreSeatsAdminPage />} />
                    <Route path="/admin/billing" element={<BillingAdminPage />} />
                    <Route path="/admin/payments" element={<AdminPaymentsPage />} />
                    <Route path="/admin/audit-logs" element={<AuditLogsAdminPage />} />
                    <Route path="/admin/system-health" element={<SystemHealthAdminPage />} />
                    <Route path="/admin/tips" element={<TipsAdminPage />} />
                    <Route path="/admin/promo-campaigns" element={<PromoCampaignsAdminPage />} />
                    <Route path="/admin/support-tickets" element={<SupportTicketsAdminPage />} />
                    <Route path="/admin/support-tickets/:id" element={<SupportTicketDetailAdminPage />} />
                    <Route path="/settings/email-templates" element={<EmailTemplatesPage />} />
                  </Route>
                  <Route element={<SuperAdminRoute />}>
                    <Route path="/admin/staff" element={<StaffAdminPage />} />
                    <Route path="/admin/gst-multi-store" element={<GstMultiStoreAdminPage />} />
                    <Route path="/admin/cloud-cost" element={<CloudCostAdminPage />} />
                    <Route path="/admin/integrations" element={<IntegrationsAdminPage />} />
                    <Route path="/admin/support-settings" element={<SupportSettingsAdminPage />} />
                  </Route>
                  </Route>
                </Route>
              </Route>
              <Route path="*" element={<Navigate to="/" replace />} />
            </Routes>
          </BrowserRouter>
        </SiteProvider>
        </LanguageProvider>
      </AuthProvider>
    </QueryClientProvider>
  );
}
