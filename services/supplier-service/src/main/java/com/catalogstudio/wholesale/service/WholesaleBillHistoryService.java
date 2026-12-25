package com.catalogstudio.wholesale.service;

import com.catalogstudio.common.exception.ApiException;
import com.catalogstudio.supplier.client.UserDirectoryClient;
import com.catalogstudio.supplier.client.UserSnapshot;
import com.catalogstudio.wholesale.dto.BillHistoryResponse;
import com.catalogstudio.wholesale.dto.BillHistoryResponse.BillRow;
import com.catalogstudio.wholesale.dto.PageResponse;
import com.catalogstudio.wholesale.entity.WholesaleOrder;
import com.catalogstudio.wholesale.entity.WholesaleStore;
import com.catalogstudio.wholesale.repository.WholesaleOrderRepository;
import com.catalogstudio.wholesale.repository.WholesaleStoreRepository;
import com.catalogstudio.wholesale.security.StorePermission;
import java.io.ByteArrayOutputStream;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.Font;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

@Service
@RequiredArgsConstructor
public class WholesaleBillHistoryService {

    public static final ZoneId INDIA = ZoneId.of("Asia/Kolkata");
    private static final DateTimeFormatter DAY = DateTimeFormatter.ISO_LOCAL_DATE;
    private static final Set<WholesaleOrder.Status> BILL_STATUSES =
            EnumSet.of(WholesaleOrder.Status.ACCEPTED, WholesaleOrder.Status.FULFILLED);

    private final WholesaleOrderRepository orderRepository;
    private final WholesaleStoreRepository storeRepository;
    private final StoreWorkspaceService workspaceService;
    private final UserDirectoryClient userDirectoryClient;
    private final WholesaleAccessService accessService;

    @Transactional(readOnly = true)
    public BillHistoryResponse buyerBills(Long buyerUserId, String fromDate, String toDate, int page, int size) {
        accessService.requireLiveStockBuyerRead(buyerUserId);
        DateRange range = parseRange(fromDate, toDate);
        PageRequest pageable = pageable(page, size);
        Page<WholesaleOrder> result = orderRepository.findBuyerBills(
                buyerUserId, BILL_STATUSES, range.from(), range.toExclusive(), pageable);
        List<WholesaleOrder> all = orderRepository.listBuyerBills(
                buyerUserId, BILL_STATUSES, range.from(), range.toExclusive());
        List<BillRow> allRows = toBuyerRows(all);
        List<BillRow> pageRows = toBuyerRows(result.getContent());
        return BillHistoryResponse.of(
                range.fromDate(),
                range.toDate(),
                null,
                allRows,
                PageResponse.of(result, pageRows));
    }

    @Transactional(readOnly = true)
    public byte[] buyerBillsExcel(Long buyerUserId, String fromDate, String toDate) {
        accessService.requireLiveStockBuyerRead(buyerUserId);
        DateRange range = parseRange(fromDate, toDate);
        List<BillRow> rows = toBuyerRows(orderRepository.listBuyerBills(
                buyerUserId, BILL_STATUSES, range.from(), range.toExclusive()));
        return writeExcel(
                "My bills",
                new String[] {
                    "Bill date", "Invoice / order", "Store", "Status", "Source",
                    "Subtotal", "Discount", "Taxable", "CGST", "SGST", "GST %", "Grand total", "Bill PDF"
                },
                rows,
                false);
    }

    @Transactional(readOnly = true)
    public BillHistoryResponse supplierBills(Long supplierUserId, String fromDate, String toDate, int page, int size) {
        WholesaleStore store = requireOwnStore(supplierUserId);
        DateRange range = parseRange(fromDate, toDate);
        PageRequest pageable = pageable(page, size);
        Page<WholesaleOrder> result = orderRepository.findStoreBills(
                store.getId(), BILL_STATUSES, range.from(), range.toExclusive(), pageable);
        List<WholesaleOrder> all = orderRepository.listStoreBills(
                store.getId(), BILL_STATUSES, range.from(), range.toExclusive());
        List<BillRow> allRows = toSupplierRows(all);
        List<BillRow> pageRows = toSupplierRows(result.getContent());
        return BillHistoryResponse.of(
                range.fromDate(),
                range.toDate(),
                store.getStoreName(),
                allRows,
                PageResponse.of(result, pageRows));
    }

    @Transactional(readOnly = true)
    public byte[] supplierBillsExcel(Long supplierUserId, String fromDate, String toDate) {
        WholesaleStore store = requireOwnStore(supplierUserId);
        DateRange range = parseRange(fromDate, toDate);
        List<BillRow> rows = toSupplierRows(orderRepository.listStoreBills(
                store.getId(), BILL_STATUSES, range.from(), range.toExclusive()));
        return writeExcel(
                store.getStoreName() + " bills",
                new String[] {
                    "Bill date", "Invoice / order", "Buyer name", "Buyer email", "Buyer mobile",
                    "Status", "Source", "Subtotal", "Discount", "Taxable", "CGST", "SGST", "GST %",
                    "Grand total", "Bill PDF"
                },
                rows,
                true);
    }

    private List<BillRow> toBuyerRows(List<WholesaleOrder> orders) {
        if (orders.isEmpty()) {
            return List.of();
        }
        Map<Long, WholesaleStore> stores = storeRepository
                .findByIdIn(orders.stream().map(WholesaleOrder::getStoreId).collect(Collectors.toSet()))
                .stream()
                .collect(Collectors.toMap(WholesaleStore::getId, s -> s));
        return orders.stream().map(order -> {
            com.catalogstudio.wholesale.crypto.BillAmountCrypto.openForBuyer(order);
            WholesaleStore store = stores.get(order.getStoreId());
            return row(order, store == null ? null : store.getStoreName(),
                    store == null ? null : store.getStoreName(),
                    store == null ? null : store.getEmail(),
                    store == null ? null : store.getPhone(),
                    true);
        }).toList();
    }

    private List<BillRow> toSupplierRows(List<WholesaleOrder> orders) {
        if (orders.isEmpty()) {
            return List.of();
        }
        Set<Long> buyerIds = orders.stream()
                .map(WholesaleOrder::getBuyerUserId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        Map<Long, UserSnapshot> buyers = buyerIds.isEmpty()
                ? Map.of()
                : userDirectoryClient.findByIds(buyerIds);
        return orders.stream().map(order -> {
            String name = order.getBuyerName();
            String email = order.getBuyerEmail();
            String mobile = order.getBuyerMobile();
            if (order.getBuyerUserId() != null) {
                UserSnapshot user = buyers.get(order.getBuyerUserId());
                if (user != null) {
                    if (!StringUtils.hasText(name)) {
                        name = user.name();
                    }
                    if (!StringUtils.hasText(email)) {
                        email = user.email();
                    }
                    if (!StringUtils.hasText(mobile)) {
                        mobile = user.mobile();
                    }
                }
            }
            return row(order, name, null, email, mobile, false);
        }).toList();
    }

    private static BillRow row(
            WholesaleOrder order,
            String counterpartyName,
            String storeName,
            String counterpartyEmail,
            String counterpartyMobile,
            boolean buyerView
    ) {
        Instant billDate = order.getPaidAt() != null
                ? order.getPaidAt()
                : (order.getAcceptedAt() != null ? order.getAcceptedAt() : order.getPlacedAt());
        BigDecimal grand = order.getGrandTotal() != null
                ? order.getGrandTotal()
                : (order.getAcceptedTotal() != null ? order.getAcceptedTotal() : nz(order.getSubtotal()));
        return new BillRow(
                order.getUuid(),
                order.getOrderNumber(),
                order.getStatus().name(),
                order.getSource() == null ? WholesaleOrder.Source.ONLINE.name() : order.getSource().name(),
                billDate,
                counterpartyName,
                counterpartyEmail,
                counterpartyMobile,
                storeName,
                nz(order.getSubtotal()),
                nz(order.getDiscountAmount()),
                order.getTaxableAmount() != null ? order.getTaxableAmount() : nz(order.getSubtotal()),
                nz(order.getCgstAmount()),
                nz(order.getSgstAmount()),
                order.getGstPercent(),
                grand,
                com.catalogstudio.wholesale.crypto.BillAmountCrypto.pdfUrl(order, buyerView));
    }

    private byte[] writeExcel(String sheetName, String[] headers, List<BillRow> rows, boolean supplierView) {
        try (Workbook workbook = new XSSFWorkbook(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            Sheet sheet = workbook.createSheet(safeSheetName(sheetName));
            CellStyle headerStyle = workbook.createCellStyle();
            Font bold = workbook.createFont();
            bold.setBold(true);
            headerStyle.setFont(bold);

            Row header = sheet.createRow(0);
            for (int i = 0; i < headers.length; i++) {
                Cell cell = header.createCell(i);
                cell.setCellValue(headers[i]);
                cell.setCellStyle(headerStyle);
            }

            int r = 1;
            for (BillRow bill : rows) {
                Row row = sheet.createRow(r++);
                int c = 0;
                row.createCell(c++).setCellValue(formatDay(bill.billDate()));
                row.createCell(c++).setCellValue(nullToEmpty(bill.orderNumber()));
                if (supplierView) {
                    row.createCell(c++).setCellValue(nullToEmpty(bill.counterpartyName()));
                    row.createCell(c++).setCellValue(nullToEmpty(bill.counterpartyEmail()));
                    row.createCell(c++).setCellValue(nullToEmpty(bill.counterpartyMobile()));
                } else {
                    row.createCell(c++).setCellValue(nullToEmpty(bill.storeName()));
                }
                row.createCell(c++).setCellValue(nullToEmpty(bill.status()));
                row.createCell(c++).setCellValue(nullToEmpty(bill.source()));
                setMoney(row.createCell(c++), bill.subtotal());
                setMoney(row.createCell(c++), bill.discountAmount());
                setMoney(row.createCell(c++), bill.taxableAmount());
                setMoney(row.createCell(c++), bill.cgstAmount());
                setMoney(row.createCell(c++), bill.sgstAmount());
                setMoney(row.createCell(c++), bill.gstPercent());
                setMoney(row.createCell(c++), bill.grandTotal());
                row.createCell(c).setCellValue(nullToEmpty(bill.billPdfUrl()));
            }
            for (int i = 0; i < headers.length; i++) {
                sheet.autoSizeColumn(i);
            }
            workbook.write(out);
            return out.toByteArray();
        } catch (Exception ex) {
            throw ApiException.badRequest("Could not build Excel export: " + ex.getMessage());
        }
    }

    @Transactional(readOnly = true)
    public byte[] supplierGstr1Excel(Long supplierUserId, String fromDate, String toDate) {
        WholesaleStore store = requireOwnStore(supplierUserId);
        DateRange range = parseRange(fromDate, toDate);
        List<WholesaleOrder> orders = orderRepository.listStoreBills(
                store.getId(), BILL_STATUSES, range.from(), range.toExclusive());
        try (Workbook workbook = new XSSFWorkbook(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            CellStyle headerStyle = workbook.createCellStyle();
            Font bold = workbook.createFont();
            bold.setBold(true);
            headerStyle.setFont(bold);

            // Sheet 1: B2B (Invoices with Buyer GSTIN)
            Sheet b2b = workbook.createSheet("B2B");
            String[] b2bCols = {
                "GSTIN/UIN of Recipient", "Receiver Name", "Invoice Number", "Invoice Date",
                "Invoice Value", "Supply Type", "Rate (%)", "Taxable Value", "IGST", "CGST", "SGST"
            };
            Row b2bHead = b2b.createRow(0);
            for (int i = 0; i < b2bCols.length; i++) {
                Cell c = b2bHead.createCell(i);
                c.setCellValue(b2bCols[i]);
                c.setCellStyle(headerStyle);
            }

            // Sheet 2: B2CS (Unregistered / Walk-in Buyers)
            Sheet b2cs = workbook.createSheet("B2CS");
            String[] b2csCols = {
                "Invoice Number", "Invoice Date", "Buyer Name", "Supply Type",
                "Rate (%)", "Taxable Value", "IGST", "CGST", "SGST", "Invoice Value"
            };
            Row b2csHead = b2cs.createRow(0);
            for (int i = 0; i < b2csCols.length; i++) {
                Cell c = b2csHead.createCell(i);
                c.setCellValue(b2csCols[i]);
                c.setCellStyle(headerStyle);
            }

            int b2bRow = 1;
            int b2csRow = 1;
            for (WholesaleOrder o : orders) {
                boolean hasGstin = StringUtils.hasText(o.getBuyerGstin());
                String dateStr = formatDay(o.getPaidAt() != null ? o.getPaidAt() : o.getPlacedAt());
                String supply = StringUtils.hasText(o.getSupplyType()) ? o.getSupplyType() : "INTRA_STATE";
                if (hasGstin) {
                    Row r = b2b.createRow(b2bRow++);
                    r.createCell(0).setCellValue(o.getBuyerGstin().trim());
                    r.createCell(1).setCellValue(nullToEmpty(o.getBuyerName()));
                    r.createCell(2).setCellValue(nullToEmpty(o.getOrderNumber()));
                    r.createCell(3).setCellValue(dateStr);
                    setMoney(r.createCell(4), nz(o.getGrandTotal()));
                    r.createCell(5).setCellValue(supply);
                    setMoney(r.createCell(6), nz(o.getGstPercent()));
                    setMoney(r.createCell(7), nz(o.getTaxableAmount()));
                    setMoney(r.createCell(8), nz(o.getIgstAmount()));
                    setMoney(r.createCell(9), nz(o.getCgstAmount()));
                    setMoney(r.createCell(10), nz(o.getSgstAmount()));
                } else {
                    Row r = b2cs.createRow(b2csRow++);
                    r.createCell(0).setCellValue(nullToEmpty(o.getOrderNumber()));
                    r.createCell(1).setCellValue(dateStr);
                    r.createCell(2).setCellValue(nullToEmpty(o.getBuyerName()));
                    r.createCell(3).setCellValue(supply);
                    setMoney(r.createCell(4), nz(o.getGstPercent()));
                    setMoney(r.createCell(5), nz(o.getTaxableAmount()));
                    setMoney(r.createCell(6), nz(o.getIgstAmount()));
                    setMoney(r.createCell(7), nz(o.getCgstAmount()));
                    setMoney(r.createCell(8), nz(o.getSgstAmount()));
                    setMoney(r.createCell(9), nz(o.getGrandTotal()));
                }
            }
            for (int i = 0; i < b2bCols.length; i++) {
                b2b.autoSizeColumn(i);
            }
            for (int i = 0; i < b2csCols.length; i++) {
                b2cs.autoSizeColumn(i);
            }
            workbook.write(out);
            return out.toByteArray();
        } catch (Exception ex) {
            throw ApiException.badRequest("Could not build GSTR-1 export: " + ex.getMessage());
        }
    }

    private WholesaleStore requireOwnStore(Long userId) {
        return workspaceService.requireVisibleStore(userId, StorePermission.BILL_READ);
    }

    static DateRange parseRange(String fromDate, String toDate) {
        LocalDate today = LocalDate.now(INDIA);
        LocalDate from = StringUtils.hasText(fromDate) ? LocalDate.parse(fromDate.trim()) : today.withDayOfMonth(1);
        LocalDate to = StringUtils.hasText(toDate) ? LocalDate.parse(toDate.trim()) : today;
        if (to.isBefore(from)) {
            throw ApiException.badRequest("End date must be on or after start date");
        }
        if (from.plusYears(2).isBefore(to)) {
            throw ApiException.badRequest("Date range cannot exceed 2 years");
        }
        Instant fromInstant = from.atStartOfDay(INDIA).toInstant();
        Instant toExclusive = to.plusDays(1).atStartOfDay(INDIA).toInstant();
        return new DateRange(from.format(DAY), to.format(DAY), fromInstant, toExclusive);
    }

    private static PageRequest pageable(int page, int size) {
        return PageRequest.of(
                Math.max(page, 0),
                WholesaleProductService.clampSize(size),
                Sort.by(Sort.Order.desc("placedAt"), Sort.Order.desc("id")));
    }

    private static void setMoney(Cell cell, BigDecimal value) {
        cell.setCellValue(value == null ? 0d : value.doubleValue());
    }

    private static String formatDay(Instant instant) {
        if (instant == null) {
            return "";
        }
        return DAY.format(instant.atZone(INDIA));
    }

    private static String safeSheetName(String name) {
        String cleaned = (name == null ? "Bills" : name).replaceAll("[\\\\/*?\\[\\]:]", " ").trim();
        if (cleaned.isEmpty()) {
            cleaned = "Bills";
        }
        return cleaned.substring(0, Math.min(31, cleaned.length()));
    }

    private static String nullToEmpty(String value) {
        return value == null ? "" : value;
    }

    private static BigDecimal nz(BigDecimal value) {
        return value == null ? BigDecimal.ZERO : value;
    }

    public record DateRange(String fromDate, String toDate, Instant from, Instant toExclusive) {}
}
