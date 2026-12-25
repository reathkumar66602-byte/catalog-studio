package com.catalogstudio.wholesale;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.catalogstudio.common.exception.ApiException;
import com.catalogstudio.supplier.client.UserDirectoryClient;
import com.catalogstudio.wholesale.entity.WholesaleOrder;
import com.catalogstudio.wholesale.entity.WholesaleParty;
import com.catalogstudio.wholesale.entity.WholesalePartyEntry;
import com.catalogstudio.wholesale.entity.WholesaleStore;
import com.catalogstudio.wholesale.repository.WholesaleOrderRepository;
import com.catalogstudio.wholesale.repository.WholesalePartyEntryRepository;
import com.catalogstudio.wholesale.repository.WholesalePartyRepository;
import com.catalogstudio.wholesale.repository.WholesaleStoreRepository;
import com.catalogstudio.wholesale.security.StorePermission;
import com.catalogstudio.wholesale.service.StoreWorkspaceService;
import com.catalogstudio.wholesale.service.WholesaleAccessService;
import com.catalogstudio.wholesale.service.WholesaleBillHistoryService;
import com.catalogstudio.wholesale.service.WholesaleOrderService;
import com.catalogstudio.wholesale.service.WholesaleOrderService.BillTotals;
import com.catalogstudio.wholesale.service.WholesalePartyKhataService;
import com.catalogstudio.wholesale.service.WholesalePartyKhataService.CreatePartyRequest;
import com.catalogstudio.wholesale.service.WholesalePartyKhataService.EntryRow;
import com.catalogstudio.wholesale.service.WholesalePartyKhataService.PartyRow;
import com.catalogstudio.wholesale.service.WholesalePartyKhataService.RecordEntryRequest;
import java.io.ByteArrayInputStream;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.Test;

class WholesaleBillingLedgerDryRunTest {

    @Test
    void interStateVsIntraStateGstCalculation() {
        // Same state (19 = West Bengal) -> INTRA_STATE (CGST + SGST)
        assertFalse(WholesaleOrderService.isInterState("19CMZPM0096H1ZA", "19AAAAA0000A1Z5"));
        // Different state (19 vs 27 Maharashtra) -> INTER_STATE (IGST)
        assertTrue(WholesaleOrderService.isInterState("19CMZPM0096H1ZA", "27BBBBB1111B1Z2"));
        // Missing/unregistered buyer GSTIN -> INTRA_STATE default
        assertFalse(WholesaleOrderService.isInterState("19CMZPM0096H1ZA", null));
        assertFalse(WholesaleOrderService.isInterState("19CMZPM0096H1ZA", ""));

        BillTotals intra = WholesaleOrderService.computeBill(
                new BigDecimal("1000.00"), new BigDecimal("100.00"), new BigDecimal("18.00"), false);
        assertEquals("INTRA_STATE", intra.supplyType());
        assertEquals(new BigDecimal("900.00"), intra.taxableAmount());
        assertEquals(new BigDecimal("81.00"), intra.cgstAmount());
        assertEquals(new BigDecimal("81.00"), intra.sgstAmount());
        assertEquals(new BigDecimal("0.00"), intra.igstAmount());
        assertEquals(new BigDecimal("1062.00"), intra.grandTotal());

        BillTotals inter = WholesaleOrderService.computeBill(
                new BigDecimal("1000.00"), new BigDecimal("100.00"), new BigDecimal("18.00"), true);
        assertEquals("INTER_STATE", inter.supplyType());
        assertEquals(new BigDecimal("900.00"), inter.taxableAmount());
        assertEquals(new BigDecimal("0.00"), inter.cgstAmount());
        assertEquals(new BigDecimal("0.00"), inter.sgstAmount());
        assertEquals(new BigDecimal("162.00"), inter.igstAmount());
        assertEquals(new BigDecimal("1062.00"), inter.grandTotal());
    }

    @Test
    void partyKhataRunningBalanceAndValidation() {
        WholesalePartyRepository partyRepo = mock(WholesalePartyRepository.class);
        WholesalePartyEntryRepository entryRepo = mock(WholesalePartyEntryRepository.class);
        WholesaleStoreRepository storeRepo = mock(WholesaleStoreRepository.class);
        WholesaleAccessService access = mock(WholesaleAccessService.class);
        StoreWorkspaceService workspace = mock(StoreWorkspaceService.class);

        WholesaleStore store = WholesaleStore.builder().id(10L).ownerUserId(99L).gstin("19CMZPM0096H1ZA").build();
        when(storeRepo.findByOwnerUserId(99L)).thenReturn(Optional.of(store));
        when(workspace.requireWritableStore(99L, StorePermission.KHATA_MANAGE)).thenReturn(store);
        when(workspace.requireVisibleStore(99L, StorePermission.KHATA_MANAGE)).thenReturn(store);

        UUID partyUuid = UUID.randomUUID();
        WholesaleParty savedParty = WholesaleParty.builder()
                .id(5L)
                .uuid(partyUuid)
                .storeId(10L)
                .name("Ramesh Garments")
                .openingBalance(new BigDecimal("500.00"))
                .currentBalance(new BigDecimal("500.00"))
                .build();
        when(partyRepo.save(any())).thenReturn(savedParty);
        when(partyRepo.findByUuidAndStoreId(partyUuid, 10L)).thenReturn(Optional.of(savedParty));
        when(entryRepo.save(any())).thenAnswer(inv -> {
            WholesalePartyEntry e = inv.getArgument(0);
            if (e.getUuid() == null) {
                e.setUuid(UUID.randomUUID());
            }
            return e;
        });

        WholesalePartyKhataService service = new WholesalePartyKhataService(
                partyRepo, entryRepo, mock(com.catalogstudio.wholesale.repository.WholesalePartyPendingPostRepository.class),
                storeRepo, access, workspace, mock(com.catalogstudio.wholesale.crypto.StoreVaultService.class));
        PartyRow created = service.createParty(99L, new CreatePartyRequest(
                "Ramesh Garments", "9876543210", null, "19AAAAA0000A1Z5", "Kolkata", new BigDecimal("500.00")));
        assertEquals(new BigDecimal("500.00"), created.currentBalance());

        // Add credit bill (+1200 -> 1700)
        EntryRow debit = service.recordEntry(99L, partyUuid, new RecordEntryRequest(
                "DEBIT_BILL", new BigDecimal("1200.00"), "CREDIT", "INV-001", "Wholesale order"));
        assertEquals(new BigDecimal("1700.00"), debit.balanceAfter());

        // Record partial payment (-700 -> 1000)
        EntryRow credit = service.recordEntry(99L, partyUuid, new RecordEntryRequest(
                "CREDIT_PAYMENT", new BigDecimal("700.00"), "UPI", "UPI-123", "Part payment"));
        assertEquals(new BigDecimal("1000.00"), credit.balanceAfter());

        // Reject invalid entry type
        assertThrows(ApiException.class, () -> service.recordEntry(99L, partyUuid,
                new RecordEntryRequest("OPENING", new BigDecimal("100.00"), null, null, null)));
    }

    @Test
    void gstr1ExcelGeneratesB2bAndB2csSheets() throws Exception {
        WholesaleOrderRepository orderRepo = mock(WholesaleOrderRepository.class);
        WholesaleStoreRepository storeRepo = mock(WholesaleStoreRepository.class);
        UserDirectoryClient users = mock(UserDirectoryClient.class);
        WholesaleAccessService access = mock(WholesaleAccessService.class);
        StoreWorkspaceService workspace = mock(StoreWorkspaceService.class);

        WholesaleStore store = WholesaleStore.builder().id(10L).ownerUserId(99L).gstin("19CMZPM0096H1ZA").build();
        when(storeRepo.findByOwnerUserId(99L)).thenReturn(Optional.of(store));
        when(workspace.requireVisibleStore(99L, StorePermission.BILL_READ)).thenReturn(store);

        WholesaleOrder b2bOrder = WholesaleOrder.builder()
                .orderNumber("WS-1001")
                .buyerName("Mumbai Retailers")
                .buyerGstin("27BBBBB1111B1Z2")
                .supplyType("INTER_STATE")
                .taxableAmount(new BigDecimal("2000.00"))
                .igstAmount(new BigDecimal("360.00"))
                .cgstAmount(BigDecimal.ZERO)
                .sgstAmount(BigDecimal.ZERO)
                .gstPercent(new BigDecimal("18.00"))
                .grandTotal(new BigDecimal("2360.00"))
                .paidAt(Instant.now())
                .build();

        WholesaleOrder b2csOrder = WholesaleOrder.builder()
                .orderNumber("WS-1002")
                .buyerName("Walk-in Buyer")
                .buyerGstin(null)
                .supplyType("INTRA_STATE")
                .taxableAmount(new BigDecimal("1000.00"))
                .igstAmount(BigDecimal.ZERO)
                .cgstAmount(new BigDecimal("90.00"))
                .sgstAmount(new BigDecimal("90.00"))
                .gstPercent(new BigDecimal("18.00"))
                .grandTotal(new BigDecimal("1180.00"))
                .paidAt(Instant.now())
                .build();

        when(orderRepo.listStoreBills(any(), any(), any(), any())).thenReturn(List.of(b2bOrder, b2csOrder));

        WholesaleBillHistoryService history = new WholesaleBillHistoryService(orderRepo, storeRepo, workspace, users, access);
        byte[] xlsx = history.supplierGstr1Excel(99L, "2026-12-01", "2026-12-10");
        assertNotNull(xlsx);
        assertTrue(xlsx.length > 0);

        try (Workbook wb = new XSSFWorkbook(new ByteArrayInputStream(xlsx))) {
            assertEquals(2, wb.getNumberOfSheets());
            assertEquals("B2B", wb.getSheetAt(0).getSheetName());
            assertEquals("B2CS", wb.getSheetAt(1).getSheetName());
            assertEquals(1, wb.getSheet("B2B").getLastRowNum());
            assertEquals(1, wb.getSheet("B2CS").getLastRowNum());
            assertEquals("27BBBBB1111B1Z2", wb.getSheet("B2B").getRow(1).getCell(0).getStringCellValue());
            assertEquals("WS-1002", wb.getSheet("B2CS").getRow(1).getCell(0).getStringCellValue());
        }
    }
}
