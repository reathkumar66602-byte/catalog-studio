package com.catalogstudio.wholesale.controller;

import com.catalogstudio.common.api.ApiResponse;
import com.catalogstudio.security.SecurityUtils;
import com.catalogstudio.wholesale.dto.PageResponse;
import com.catalogstudio.wholesale.service.WholesaleBillHistoryService;
import com.catalogstudio.wholesale.service.WholesalePartyKhataService;
import com.catalogstudio.wholesale.service.WholesalePartyKhataService.CreatePartyRequest;
import com.catalogstudio.wholesale.service.WholesalePartyKhataService.EntryRow;
import com.catalogstudio.wholesale.service.WholesalePartyKhataService.PartyRow;
import com.catalogstudio.wholesale.service.WholesalePartyKhataService.RecordEntryRequest;
import com.catalogstudio.wholesale.service.WholesaleStockLedgerService;
import com.catalogstudio.wholesale.service.WholesaleStockLedgerService.StockMovementRow;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Supplier enterprise billing & inventory ledger endpoints:
 * - Immutable stock movement audit ledger
 * - Party / Customer Credit Khata (Udhaar ledger)
 * - GSTR-1 CA-ready Excel export (B2B + B2CS)
 */
@RestController
@RequestMapping("/api/v1/wholesale/supplier")
@RequiredArgsConstructor
public class WholesaleBillingLedgerController {

    private static final MediaType XLSX = MediaType.parseMediaType(
            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");

    private final WholesaleStockLedgerService stockLedgerService;
    private final WholesalePartyKhataService partyKhataService;
    private final WholesaleBillHistoryService billHistoryService;

    @GetMapping("/stock-ledger")
    public ApiResponse<PageResponse<StockMovementRow>> stockLedger(
            @RequestParam(required = false) UUID variantId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "30") int size
    ) {
        return ApiResponse.ok(stockLedgerService.listMovements(
                SecurityUtils.currentUserId(), variantId, page, size));
    }

    @GetMapping("/parties")
    public ApiResponse<List<PartyRow>> listParties() {
        return ApiResponse.ok(partyKhataService.listParties(SecurityUtils.currentUserId()));
    }

    @PostMapping("/parties")
    public ApiResponse<PartyRow> createParty(@Valid @RequestBody CreatePartyRequest request) {
        return ApiResponse.ok("Party created",
                partyKhataService.createParty(SecurityUtils.currentUserId(), request));
    }

    @GetMapping("/parties/{partyId}/entries")
    public ApiResponse<PageResponse<EntryRow>> listPartyEntries(
            @PathVariable UUID partyId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "30") int size
    ) {
        return ApiResponse.ok(partyKhataService.listEntries(
                SecurityUtils.currentUserId(), partyId, page, size));
    }

    @PostMapping("/parties/{partyId}/entries")
    public ApiResponse<EntryRow> recordPartyEntry(
            @PathVariable UUID partyId,
            @Valid @RequestBody RecordEntryRequest request
    ) {
        return ApiResponse.ok("Entry recorded",
                partyKhataService.recordEntry(SecurityUtils.currentUserId(), partyId, request));
    }

    @GetMapping("/bills/gstr1.xlsx")
    public ResponseEntity<byte[]> exportGstr1(
            @RequestParam(required = false) String fromDate,
            @RequestParam(required = false) String toDate
    ) {
        byte[] xlsx = billHistoryService.supplierGstr1Excel(
                SecurityUtils.currentUserId(), fromDate, toDate);
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(XLSX);
        headers.setContentDisposition(ContentDisposition.attachment().filename("gstr1-export.xlsx").build());
        return ResponseEntity.ok().headers(headers).body(xlsx);
    }
}
