package com.catalogstudio.wholesale;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.catalogstudio.common.exception.ApiException;
import com.catalogstudio.storage.StorageService;
import com.catalogstudio.supplier.client.UserDirectoryClient;
import com.catalogstudio.supplier.messaging.DomainEventPublisher;
import com.catalogstudio.wholesale.entity.WholesaleOrder;
import com.catalogstudio.wholesale.entity.WholesaleProduct;
import com.catalogstudio.wholesale.entity.WholesaleStore;
import com.catalogstudio.wholesale.entity.WholesaleStoreMember;
import com.catalogstudio.wholesale.repository.WholesaleCategoryRepository;
import com.catalogstudio.wholesale.repository.WholesaleOrderItemRepository;
import com.catalogstudio.wholesale.repository.WholesaleOrderRepository;
import com.catalogstudio.wholesale.repository.WholesaleProductImageRepository;
import com.catalogstudio.wholesale.repository.WholesaleProductRepository;
import com.catalogstudio.wholesale.repository.WholesaleStoreCategoryRepository;
import com.catalogstudio.wholesale.repository.WholesaleStoreMemberRepository;
import com.catalogstudio.wholesale.repository.WholesaleStoreRepository;
import com.catalogstudio.wholesale.repository.WholesaleVariantRepository;
import com.catalogstudio.wholesale.security.StorePermission;
import com.catalogstudio.wholesale.service.StoreWorkspace;
import com.catalogstudio.wholesale.service.StoreWorkspaceService;
import com.catalogstudio.wholesale.service.WholesaleAccessService;
import com.catalogstudio.wholesale.service.WholesaleBillHistoryService;
import com.catalogstudio.wholesale.service.WholesaleBillPdfService;
import com.catalogstudio.wholesale.service.WholesaleCouponService;
import com.catalogstudio.wholesale.service.WholesaleMapper;
import com.catalogstudio.wholesale.service.WholesaleOrderLifecycleService;
import com.catalogstudio.wholesale.service.WholesaleOrderService;
import com.catalogstudio.wholesale.service.WholesalePartyKhataService;
import com.catalogstudio.wholesale.service.WholesaleProductService;
import com.catalogstudio.wholesale.service.WholesaleStockLedgerService;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;

/**
 * Dry-run: two stores may share one allowlisted GSTIN, but every read/write
 * stays scoped to store_id / owner_user_id. GSTIN is never used as the data key.
 */
class GstMultiStoreIsolationDryRunTest {

    private static final String SHARED_GSTIN = "27AAPFU0939F1ZV";
    private static final Long OWNER_A = 11L;
    private static final Long OWNER_B = 22L;

    private WholesaleStore storeA;
    private WholesaleStore storeB;

    @BeforeEach
    void setUp() {
        storeA = store(101L, OWNER_A, "alpha-store");
        storeB = store(202L, OWNER_B, "alpha-store-2");
    }

    @Test
    void workspaceResolvesByOwnerNotBySharedGstin() {
        WholesaleStoreRepository stores = mock(WholesaleStoreRepository.class);
        WholesaleStoreMemberRepository members = mock(WholesaleStoreMemberRepository.class);
        when(stores.findByOwnerUserId(OWNER_A)).thenReturn(Optional.of(storeA));
        when(stores.findByOwnerUserId(OWNER_B)).thenReturn(Optional.of(storeB));

        StoreWorkspaceService workspace = new StoreWorkspaceService(
                mock(WholesaleAccessService.class), stores, members);

        assertThat(workspace.findWorkspace(OWNER_A)).get().extracting(ws -> ws.store().getId()).isEqualTo(101L);
        assertThat(workspace.findWorkspace(OWNER_B)).get().extracting(ws -> ws.store().getId()).isEqualTo(202L);
        verify(stores, never()).countByGstin(SHARED_GSTIN);
        verify(stores, never()).existsByGstin(SHARED_GSTIN);
    }

    @Test
    void storeABillsNeverQueryStoreB() {
        WholesaleOrderRepository orders = mock(WholesaleOrderRepository.class);
        StoreWorkspaceService workspace = mock(StoreWorkspaceService.class);
        when(workspace.requireVisibleStore(OWNER_A, StorePermission.BILL_READ)).thenReturn(storeA);
        when(orders.findStoreBills(eq(101L), any(), any(), any(), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of()));
        when(orders.listStoreBills(eq(101L), any(), any(), any())).thenReturn(List.of());

        WholesaleBillHistoryService bills = new WholesaleBillHistoryService(
                orders,
                mock(WholesaleStoreRepository.class),
                workspace,
                mock(UserDirectoryClient.class),
                mock(WholesaleAccessService.class));

        var result = bills.supplierBills(OWNER_A, "2026-12-01", "2026-12-22", 0, 20);

        assertThat(result.storeName()).isEqualTo(storeA.getStoreName());
        verify(orders).findStoreBills(eq(101L), any(), any(), any(), any(Pageable.class));
        verify(orders).listStoreBills(eq(101L), any(), any(), any());
        verify(orders, never()).findStoreBills(eq(202L), any(), any(), any(), any(Pageable.class));
        verify(orders, never()).listStoreBills(eq(202L), any(), any(), any());
    }

    @Test
    void storeBCannotOpenStoreAOrderOrBillPdf() {
        WholesaleOrderRepository orders = mock(WholesaleOrderRepository.class);
        StoreWorkspaceService workspace = mock(StoreWorkspaceService.class);
        UUID orderA = UUID.randomUUID();
        WholesaleOrder billA = WholesaleOrder.builder()
                .uuid(orderA)
                .storeId(101L)
                .orderNumber("WS-A-1")
                .billPdfUrl("https://files.example/store-a.pdf")
                .status(WholesaleOrder.Status.ACCEPTED)
                .subtotal(BigDecimal.TEN)
                .build();
        when(workspace.requireVisibleStore(OWNER_B, StorePermission.ORDER_READ)).thenReturn(storeB);
        when(workspace.requireVisibleStore(OWNER_B, StorePermission.BILL_READ)).thenReturn(storeB);
        when(orders.findByUuid(orderA)).thenReturn(Optional.of(billA));

        WholesaleOrderService orderService = orderService(workspace, orders);

        assertThatThrownBy(() -> orderService.getSupplierOrder(OWNER_B, orderA))
                .isInstanceOf(ApiException.class)
                .hasMessage("Order not found");
        assertThatThrownBy(() -> orderService.getBillPdfUrl(OWNER_B, orderA))
                .isInstanceOf(ApiException.class)
                .hasMessage("Order not found");
    }

    @Test
    void storeBCannotOpenStoreAProduct() {
        StoreWorkspaceService workspace = mock(StoreWorkspaceService.class);
        WholesaleProductRepository products = mock(WholesaleProductRepository.class);
        UUID productA = UUID.randomUUID();
        when(workspace.requireVisibleStore(OWNER_B, StorePermission.PRODUCT_READ)).thenReturn(storeB);
        when(products.findByUuid(productA)).thenReturn(Optional.of(WholesaleProduct.builder()
                .uuid(productA)
                .storeId(101L)
                .title("Store A kurti")
                .build()));

        WholesaleProductService productService = new WholesaleProductService(
                mock(WholesaleAccessService.class),
                workspace,
                mock(WholesaleStoreRepository.class),
                mock(WholesaleCategoryRepository.class),
                mock(WholesaleStoreCategoryRepository.class),
                products,
                mock(WholesaleProductImageRepository.class),
                mock(WholesaleVariantRepository.class),
                mock(WholesaleOrderItemRepository.class),
                mock(WholesaleMapper.class),
                mock(StorageService.class),
                mock(WholesaleStockLedgerService.class),
                mock(DomainEventPublisher.class),
                mock(com.catalogstudio.wholesale.service.StoreRecipientResolver.class));

        assertThatThrownBy(() -> productService.getMyProduct(OWNER_B, productA))
                .isInstanceOf(ApiException.class)
                .hasMessage("Product not found");
    }

    @Test
    void staffSeatOnStoreADoesNotSeeStoreB() {
        WholesaleStoreRepository stores = mock(WholesaleStoreRepository.class);
        WholesaleStoreMemberRepository members = mock(WholesaleStoreMemberRepository.class);
        Long staffA = 33L;
        when(stores.findByOwnerUserId(staffA)).thenReturn(Optional.empty());
        when(members.findUsableByUserId(staffA)).thenReturn(List.of(WholesaleStoreMember.builder()
                .storeId(101L)
                .userId(staffA)
                .role(WholesaleStoreMember.Role.BILLING)
                .status(WholesaleStoreMember.Status.ACTIVE)
                .build()));
        when(stores.findById(101L)).thenReturn(Optional.of(storeA));

        StoreWorkspaceService workspace = new StoreWorkspaceService(
                mock(WholesaleAccessService.class), stores, members);

        StoreWorkspace found = workspace.findWorkspace(staffA).orElseThrow();
        assertThat(found.store().getId()).isEqualTo(101L);
        assertThat(found.store().getGstin()).isEqualTo(SHARED_GSTIN);
        verify(stores, never()).findById(202L);
        verify(stores, never()).findByOwnerUserId(OWNER_B);
    }

    private static WholesaleStore store(Long id, Long ownerUserId, String slug) {
        return WholesaleStore.builder()
                .id(id)
                .uuid(UUID.randomUUID())
                .ownerUserId(ownerUserId)
                .storeName("ALPHA TRADE")
                .slug(slug)
                .gstin(SHARED_GSTIN)
                .status(WholesaleStore.Status.ACTIVE)
                .gstPercent(new BigDecimal("18.00"))
                .createdAt(Instant.parse("2026-12-01T00:00:00Z"))
                .updatedAt(Instant.parse("2026-12-01T00:00:00Z"))
                .build();
    }

    private static WholesaleOrderService orderService(
            StoreWorkspaceService workspace, WholesaleOrderRepository orders) {
        return new WholesaleOrderService(
                mock(WholesaleAccessService.class),
                workspace,
                mock(WholesaleStoreRepository.class),
                mock(WholesaleProductRepository.class),
                mock(WholesaleVariantRepository.class),
                orders,
                mock(WholesaleOrderItemRepository.class),
                mock(WholesaleCouponService.class),
                mock(UserDirectoryClient.class),
                mock(WholesaleMapper.class),
                mock(WholesaleBillPdfService.class),
                mock(DomainEventPublisher.class),
                mock(com.catalogstudio.wholesale.service.StoreRecipientResolver.class),
                mock(StorageService.class),
                mock(WholesaleOrderLifecycleService.class),
                mock(WholesaleStockLedgerService.class),
                mock(WholesalePartyKhataService.class),
                mock(com.catalogstudio.wholesale.crypto.StoreVaultService.class));
    }
}
