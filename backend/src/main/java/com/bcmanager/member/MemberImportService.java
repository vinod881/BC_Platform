package com.bcmanager.member;

import com.bcmanager.audit.AuditService;
import com.bcmanager.common.exception.ApiException;
import com.bcmanager.common.exception.BadRequestException;
import com.bcmanager.common.util.PhoneUtils;
import com.bcmanager.member.dto.ImportResult;
import com.bcmanager.member.dto.MemberRequest;
import java.io.IOException;
import java.io.InputStream;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.DataFormatter;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

/**
 * Imports members from the first sheet of an .xlsx file. Columns are found by their header names:
 * Name (required), Phone, Amount, Details, Seat (or Sr No). Each row is saved on its own, so one bad row
 * never stops the others. This class is deliberately not transactional for that reason.
 */
@Service
public class MemberImportService {

    private static final int MAX_ROWS = 500;

    private final MemberService memberService;
    private final AuditService auditService;

    public MemberImportService(MemberService memberService, AuditService auditService) {
        this.memberService = memberService;
        this.auditService = auditService;
    }

    public ImportResult importMembers(Long groupId, MultipartFile file) {
        String filename = file.getOriginalFilename() == null ? "" : file.getOriginalFilename().toLowerCase(Locale.ROOT);
        if (file.isEmpty() || !filename.endsWith(".xlsx")) {
            throw new BadRequestException("Please upload an Excel file with the .xlsx extension.");
        }
        List<String> warnings = new ArrayList<>();
        List<String> errors = new ArrayList<>();
        int created = 0;
        DataFormatter formatter = new DataFormatter();
        try (InputStream in = file.getInputStream(); XSSFWorkbook workbook = new XSSFWorkbook(in)) {
            Sheet sheet = workbook.getSheetAt(0);
            Row header = sheet.getRow(sheet.getFirstRowNum());
            if (header == null) {
                throw new BadRequestException("The first sheet is empty.");
            }
            Map<String, Integer> columns = new HashMap<>();
            for (Cell cell : header) {
                columns.put(formatter.formatCellValue(cell).trim().toLowerCase(Locale.ROOT), cell.getColumnIndex());
            }
            Integer nameCol = columns.get("name");
            if (nameCol == null) {
                throw new BadRequestException("The first row must contain a 'Name' column.");
            }
            Integer phoneCol = columns.get("phone");
            Integer amountCol = columns.get("amount");
            Integer detailsCol = columns.get("details");
            Integer seatCol = columns.containsKey("seat") ? columns.get("seat") : columns.get("sr no");
            int rows = 0;
            for (int i = sheet.getFirstRowNum() + 1; i <= sheet.getLastRowNum(); i++) {
                Row row = sheet.getRow(i);
                if (row == null) {
                    continue;
                }
                String name = text(formatter, row, nameCol);
                if (name.isEmpty()) {
                    continue;
                }
                if (++rows > MAX_ROWS) {
                    errors.add("Stopped after " + MAX_ROWS + " rows. Import the rest in another file.");
                    break;
                }
                String label = "Row " + (i + 1) + " (" + name + ")";
                try {
                    String phone = phoneCol == null ? null : text(formatter, row, phoneCol);
                    String normalized = PhoneUtils.normalize(phone);
                    if (normalized != null && !PhoneUtils.isValid(normalized)) {
                        warnings.add(label + ": the phone number is not 10 digits, so it was left blank.");
                        normalized = null;
                    }
                    BigDecimal amount = amountCol == null ? null : parseAmount(text(formatter, row, amountCol));
                    Integer seat = seatCol == null ? null : parseSeat(text(formatter, row, seatCol));
                    String details = detailsCol == null ? null : text(formatter, row, detailsCol);
                    memberService.create(groupId, new MemberRequest(name, normalized, details, amount, null, seat, null, null, null));
                    created++;
                } catch (ApiException ex) {
                    errors.add(label + ": " + ex.getMessage());
                } catch (NumberFormatException ex) {
                    errors.add(label + ": the amount or seat number is not a number.");
                }
            }
        } catch (IOException | org.apache.poi.ooxml.POIXMLException | IllegalArgumentException ex) {
            throw new BadRequestException("The file could not be read. Is it a valid .xlsx workbook?");
        }
        auditService.log("MEMBERS_IMPORTED", "BcGroup", groupId, created + " imported, " + errors.size() + " rows with errors");
        return new ImportResult(created, warnings, errors);
    }

    private static String text(DataFormatter formatter, Row row, int column) {
        Cell cell = row.getCell(column);
        return cell == null ? "" : formatter.formatCellValue(cell).trim();
    }

    private static BigDecimal parseAmount(String value) {
        if (value.isEmpty()) {
            return null;
        }
        return new BigDecimal(value.replace(",", "").replace("₹", "").trim());
    }

    private static Integer parseSeat(String value) {
        return value.isEmpty() ? null : Integer.valueOf(value.replaceAll("\\.0+$", ""));
    }
}
