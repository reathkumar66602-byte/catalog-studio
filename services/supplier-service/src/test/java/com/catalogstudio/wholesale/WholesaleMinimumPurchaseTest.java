package com.catalogstudio.wholesale;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.catalogstudio.common.exception.ApiException;
import com.catalogstudio.storage.StorageService;
import com.catalogstudio.supplier.client.UserDirectoryClient;
import com.catalogstudio.supplier.client.UserSnapshot;
import com.catalogstudio.supplier.messaging.DomainEventPublisher;
import com.catalogstudio.wholesale.crypto.StoreVaultService;
import com.catalogstudio.wholesale.dto.OrderPreviewResponse;
import com.catalogstudio.wholesale.dto.PlaceOrderRequest;
import com.catalogstudio.wholesale.entity.WholesaleProduct;
import com.catalogstudio.wholesale.entity.WholesaleStore;
import com.catalogstudio.wholesale.entity.WholesaleVariant;
import com.catalogstudio.wholesale.repository.WholesaleOrderItemRepository;
import com.catalogstudio.wholesale.repository.WholesaleOrderRepository;
import com.catalogstudio.wholesale.repository.WholesaleProductRepository;
import com.catalogstudio.wholesale.repository.WholesaleStoreRepository;
import com.catalogstudio.wholesale.repository.WholesaleVariantRepository;
import com.catalogstudio.wholesale.service.StoreRecipientResolver;
import com.catalogstudio.wholesale.service.StoreWorkspaceService;
import com.catalogstudio.wholesale.service.WholesaleAccessService;
import com.catalogstudio.wholesale.service.WholesaleBillPdfService;
import com.catalogstudio.wholesale.service.WholesaleCouponService;
import com.catalogstudio.wholesale.service.WholesaleMapper;
import com.catalogstudio.wholesale.service.WholesaleOrderLifecycleService;
import com.catalogstudio.wholesale.service.WholesaleOrderService;
import com.catalogstudio.wholesale.service.WholesalePartyKhataService;
import com.catalogstudio.wholesale.service.WholesaleStockLedgerService;
import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class WholesaleMinimumPurchaseTest {

    private WholesaleStoreRepository storeRepo;
    private WholesaleProductRepository productRepo;
    private WholesaleVariantRepository variantRepo;
    private WholesaleCouponService couponService;
    private UserDirectoryClient userClient;
    private WholesaleOrderService orderService;

    private WholesaleStore store;
    private WholesaleProduct product;
    private WholesaleVariant sizeM;
    private WholesaleVariant sizeL;

    @BeforeEach
    void setUp() {
        WholesaleAccessService accessService = mock(WholesaleAccessService.class);
        StoreWorkspaceService workspaceService = mock(StoreWorkspaceService.class);
        storeRepo = mock(WholesaleStoreRepository.class);
        productRepo = mock(WholesaleProductRepository.class);
        variantRepo = mock(WholesaleVariantRepository.class);
        WholesaleOrderRepository orderRepo = mock(WholesaleOrderRepository.class);
        WholesaleOrderItemRepository orderItemRepo = mock(WholesaleOrderItemRepository.class);
        couponService = mock(WholesaleCouponService.class);
        userClient = mock(UserDirectoryClient.class);
        WholesaleMapper mapper = mock(WholesaleMapper.class);
        WholesaleBillPdfService billPdfService = mock(WholesaleBillPdfService.class);
        DomainEventPublisher eventPublisher = mock(DomainEventPublisher.class);
        StoreRecipientResolver recipientResolver = mock(StoreRecipientResolver.class);
        StorageService storageService = mock(StorageService.class);
        WholesaleOrderLifecycleService lifecycleService = mock(WholesaleOrderLifecycleService.class);
        WholesaleStockLedgerService stockLedgerService = mock(WholesaleStockLedgerService.class);
        WholesalePartyKhataService partyKhataService = mock(WholesalePartyKhataService.class);
        StoreVaultService vaultService = mock(StoreVaultService.class);

        orderService = new WholesaleOrderService(
                accessService, workspaceService, storeRepo, productRepo, variantRepo,
                orderRepo, orderItemRepo, couponService, userClient, mapper, billPdfService,
                eventPublisher, recipientResolver, storageService, lifecycleService,
                stockLedgerService, partyKhataService, vaultService);

        store = WholesaleStore.builder()
                .id(10L)
                .uuid(UUID.randomUUID())
                .ownerUserId(100L)
                .storeName("Surat Kurti Hub")
                .status(WholesaleStore.Status.ACTIVE)
                .gstPercent(new BigDecimal("5.00"))
                .build();

        product = WholesaleProduct.builder()
                .id(20L)
                .uuid(UUID.randomUUID())
                .storeId(10L)
                .title("Cotton Anarkali Kurti")
                .productCode("KT-101")
                .status(WholesaleProduct.Status.ACTIVE)
                .minOrderQty(6)
                .minOrderAmount(new BigDecimal("2000.00"))
                .build();

        sizeM = WholesaleVariant.builder()
                .id(31L).uuid(UUID.randomUUID()).productId(20L)
                .sku("KT-101-RED-M").colorLabel("Red").sizeLabel("M")
                .price(new BigDecimal("300.00")).onHand(50).reserved(0)
                .status(WholesaleVariant.Status.ACTIVE)
                .build();

        sizeL = WholesaleVariant.builder()
                .id(32L).uuid(UUID.randomUUID()).productId(20L)
                .sku("KT-101-RED-L").colorLabel("Red").sizeLabel("L")
                .price(new BigDecimal("300.00")).onHand(50).reserved(0)
                .status(WholesaleVariant.Status.ACTIVE)
                .build();

        when(userClient.findById(200L)).thenReturn(Optional.of(
                new UserSnapshot(200L, "Buyer", "b@shop.in", "9876543210", "USER", true)));
        when(storeRepo.findById(10L)).thenReturn(Optional.of(store));
        when(productRepo.findAllById(any())).thenReturn(List.of(product));
        when(couponService.apply(anyLong(), anyLong(), any(), any(), anyBoolean()))
                .thenReturn(WholesaleCouponService.AppliedCoupon.none());
    }

    @Test
    void blocksOnlineOrderWhenQuantityBelowMoqWithoutReservingStock() {
        when(variantRepo.findByUuidIn(any())).thenReturn(List.of(sizeM, sizeL));
        PlaceOrderRequest req = new PlaceOrderRequest(
                List.of(new PlaceOrderRequest.Item(sizeM.getUuid(), 2), new PlaceOrderRequest.Item(sizeL.getUuid(), 2)),
                null, "9876543210", null, null, null, null, null, null, null, null, null);

        assertThatThrownBy(() -> orderService.placeOrder(200L, req))
                .isInstanceOf(ApiException.class)
                .hasMessageContaining("Minimum purchase")
                .hasMessageContaining("6 pcs")
                .hasMessageContaining("Add 2 more pcs");

        verify(variantRepo, never()).saveAndFlush(any());
        assertThat(sizeM.getReserved()).isZero();
        assertThat(sizeL.getReserved()).isZero();
    }

    @Test
    void blocksOnlineOrderWhenQuantityMetButAmountBelowMinimum() {
        // 6 pcs * ₹300 = ₹1,800 < ₹2,000 minOrderAmount
        when(variantRepo.findByUuidIn(any())).thenReturn(List.of(sizeM, sizeL));
        PlaceOrderRequest req = new PlaceOrderRequest(
                List.of(new PlaceOrderRequest.Item(sizeM.getUuid(), 3), new PlaceOrderRequest.Item(sizeL.getUuid(), 3)),
                null, "9876543210", null, null, null, null, null, null, null, null, null);

        assertThatThrownBy(() -> orderService.previewOrder(200L, req))
                .isInstanceOf(ApiException.class)
                .hasMessageContaining("Minimum purchase amount")
                .hasMessageContaining("2000")
                .hasMessageContaining("1800")
                .hasMessageContaining("200");
    }

    @Test
    void allowsOnlineOrderWhenMixedSizesMeetBothMoqAndMinAmount() {
        // 4 + 3 = 7 pcs (>= 6) and 7 * ₹300 = ₹2,100 (>= ₹2,000)
        when(variantRepo.findByUuidIn(any())).thenReturn(List.of(sizeM, sizeL));
        PlaceOrderRequest req = new PlaceOrderRequest(
                List.of(new PlaceOrderRequest.Item(sizeM.getUuid(), 4), new PlaceOrderRequest.Item(sizeL.getUuid(), 3)),
                null, "9876543210", null, null, null, null, null, null, null, null, null);

        OrderPreviewResponse preview = orderService.previewOrder(200L, req);

        assertThat(preview.subtotal()).isEqualByComparingTo("2100.00");
        assertThat(preview.grandTotal()).isEqualByComparingTo("2205.00");
    }
}
