package com.web.automation.utils;

import com.web.automation.utils.logger.LoggerUtils;
import jxl.Cell;
import jxl.Sheet;
import jxl.Workbook;
import jxl.read.biff.BiffException;
import org.apache.poi.ss.usermodel.FillPatternType;
import org.apache.poi.ss.usermodel.IndexedColors;
import org.apache.poi.xssf.usermodel.*;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.util.List;

// Utility for reading and exporting test data from Excel files using JXL and Apache POI.
public class ExcelUtils {

    // Method to read an Excel file and return [rowCount, columnCount]
    public int[] getRowAndColumnCountFromExcel(String excelPath) {
        int rowCount = 0;
        int colCount = 0;

        try (FileInputStream fis = new FileInputStream(excelPath);
             XSSFWorkbook workbook = new XSSFWorkbook(fis)) {

            XSSFSheet sheet = workbook.getSheetAt(0);

            // Get Total Rows (adding 1 because it's 0-indexed)
            rowCount = sheet.getLastRowNum() + 1;

            // Get Total Columns from the first row (header row)
            if (rowCount > 0) {
                XSSFRow headerRow = sheet.getRow(0);
                if (headerRow != null) {
                    colCount = headerRow.getLastCellNum();
                }
            }

            LoggerUtils.info("Total Rows: " + rowCount + ", Total Columns: " + colCount);

        } catch (Exception e) {
            LoggerUtils.error("Error reading Excel file: " + e.getMessage(), e);
        }

        return new int[]{rowCount, colCount};
    }

    // Method to get total row counts from the excel by sheet name
    public int getRowCountFromExcel(String excelPath, String sheetName) {
        int rowCount = 0;

        try (FileInputStream fis = new FileInputStream(excelPath);
             XSSFWorkbook workbook = new XSSFWorkbook(fis)) {

            XSSFSheet sheet = workbook.getSheet(sheetName);
            if (sheet == null) {
                LoggerUtils.error("Sheet not found: " + sheetName);
                return 0;
            }

            rowCount = sheet.getLastRowNum();

        } catch (Exception e) {
            LoggerUtils.error("Error reading Excel file: " + e.getMessage(), e);
        }

        return rowCount;
    }

    public static String[][] getTestData(String excelPath, String sheetName, String tableName) {
        String[][] testData = null;
        Workbook workbook = null;

        try {
            workbook = Workbook.getWorkbook(new File(excelPath));
            Sheet sheet = workbook.getSheet(sheetName);

            Cell tableStart = sheet.findCell(tableName);
            if (tableStart == null) {
                LoggerUtils.error("Table '" + tableName + "' not found in sheet '" + sheetName + "'");
                return null;
            }

            int rowStart = tableStart.getRow();
            int colStart = tableStart.getColumn();

            int rowEnd = sheet.getRows();
            for (int i = rowStart + 1; i < sheet.getRows(); i++) {
                boolean isEmptyRow = true;
                for (int j = colStart + 1; j < sheet.getColumns(); j++) {
                    if (!sheet.getCell(j, i).getContents().trim().isEmpty()) {
                        isEmptyRow = false;
                        break;
                    }
                }
                if (isEmptyRow) {
                    rowEnd = i;
                    break;
                }
            }

            int colEnd = colStart;
            for (int j = colStart + 1; j < sheet.getColumns(); j++) {
                if (!sheet.getCell(j, rowStart).getContents().trim().isEmpty()) {
                    colEnd = j;
                }
            }
            colEnd++;

            if (rowEnd <= rowStart || colEnd <= colStart) {
                LoggerUtils.error("Invalid table structure for '" + tableName + "'");
                return null;
            }

            testData = new String[rowEnd - rowStart - 1][colEnd - colStart - 1];

            for (int i = 0, r = rowStart + 1; r < rowEnd; i++, r++) {
                for (int j = 0, c = colStart + 1; c < colEnd; j++, c++) {
                    try {
                        testData[i][j] = sheet.getCell(c, r).getContents();
                    } catch (Exception e) {
                        testData[i][j] = "";
                    }
                }
            }

        } catch (IOException | BiffException e) {
            LoggerUtils.error("Excel read failed: " + excelPath, e);
        } catch (Exception e) {
            LoggerUtils.error("Unexpected error reading test data: " + e.getMessage(), e);
        } finally {
            if (workbook != null) {
                try { workbook.close(); } catch (Exception ignored) {}
            }
        }

        return testData;
    }

    public static String getCellDataByHeaders(String excelPath, String sheetName, String rowHeader, String colHeader) {
        try (FileInputStream fis = new FileInputStream(excelPath);
             XSSFWorkbook workbook = new XSSFWorkbook(fis)) {

            XSSFSheet sheet = workbook.getSheet(sheetName);
            if (sheet == null) return null;

            int targetRow = -1;
            int targetCol = -1;

            XSSFRow headerRow = sheet.getRow(0);
            if (headerRow != null) {
                for (int col = 0; col < headerRow.getLastCellNum(); col++) {
                    XSSFCell cell = headerRow.getCell(col);
                    if (cell != null && cell.getStringCellValue().trim().equalsIgnoreCase(colHeader.trim())) {
                        targetCol = col;
                        break;
                    }
                }
            }

            for (int row = 1; row <= sheet.getLastRowNum(); row++) {
                XSSFRow currentRow = sheet.getRow(row);
                if (currentRow != null) {
                    XSSFCell cell = currentRow.getCell(0);
                    if (cell != null && cell.getStringCellValue().trim().equalsIgnoreCase(rowHeader.trim())) {
                        targetRow = row;
                        break;
                    }
                }
            }

            if (targetRow == -1 || targetCol == -1) return null;

            XSSFCell targetCell = sheet.getRow(targetRow).getCell(targetCol);
            return targetCell != null ? targetCell.toString() : null;

        } catch (Exception e) {
            LoggerUtils.error("Failed reading cell by headers: " + e.getMessage(), e);
            return null;
        }
    }

    public static void exportToExcel(String folderPath, String fileName, String sheetName, String[] headers, List<String[]> rows) {
        exportMultiSheetToExcel(folderPath, fileName, List.of(new SheetData(sheetName, headers, rows)));
    }

    public record SheetData(String sheetName, String[] headers, List<String[]> rows) {}

    // Multi-sheet Excel exporter with styling and conditional highlighting
    public static void exportMultiSheetToExcel(String folderPath, String fileName, List<SheetData> sheets) {
        try {
            File folder = new File(folderPath);
            if (!folder.exists()) folder.mkdirs();

            File file = new File(folder, fileName);
            XSSFWorkbook workbook = new XSSFWorkbook();

            // Cell Styles
            XSSFCellStyle headerStyle = workbook.createCellStyle();
            XSSFFont headerFont = workbook.createFont();
            headerFont.setBold(true);
            headerStyle.setFont(headerFont);
            headerStyle.setFillForegroundColor(IndexedColors.DARK_BLUE.getIndex());
            headerFont.setColor(IndexedColors.WHITE.getIndex());
            headerStyle.setFillPattern(FillPatternType.SOLID_FOREGROUND);

            XSSFCellStyle passStyle = workbook.createCellStyle();
            passStyle.setFillForegroundColor(IndexedColors.LIGHT_GREEN.getIndex());
            passStyle.setFillPattern(FillPatternType.SOLID_FOREGROUND);

            XSSFCellStyle failStyle = workbook.createCellStyle();
            failStyle.setFillForegroundColor(IndexedColors.ROSE.getIndex());
            failStyle.setFillPattern(FillPatternType.SOLID_FOREGROUND);

            XSSFCellStyle warnStyle = workbook.createCellStyle();
            warnStyle.setFillForegroundColor(IndexedColors.LEMON_CHIFFON.getIndex());
            warnStyle.setFillPattern(FillPatternType.SOLID_FOREGROUND);

            XSSFCellStyle normalStyle = workbook.createCellStyle();

            for (SheetData sd : sheets) {
                XSSFSheet sheet = workbook.createSheet(sd.sheetName());

                // Header Row
                XSSFRow headerRow = sheet.createRow(0);
                for (int i = 0; i < sd.headers().length; i++) {
                    XSSFCell cell = headerRow.createCell(i);
                    cell.setCellValue(sd.headers()[i]);
                    cell.setCellStyle(headerStyle);
                }

                // Data Rows
                int rowCount = 1;
                for (String[] dataRow : sd.rows()) {
                    XSSFRow row = sheet.createRow(rowCount++);
                    for (int i = 0; i < dataRow.length; i++) {
                        XSSFCell cell = row.createCell(i);
                        String val = dataRow[i];
                        cell.setCellValue(cellText(val));

                        // Highlight cells based on diagnostic status
                        if (val != null) {
                            String upper = val.toUpperCase().trim();
                            if (upper.equals("PASS") || upper.equals("PASSED") || upper.equals("200 OK")) {
                                cell.setCellStyle(passStyle);
                            } else if (upper.equals("FAILED") || upper.equals("FAIL") || upper.startsWith("HTTP ERROR") || upper.contains("500") || upper.contains("504") || upper.contains("404")) {
                                cell.setCellStyle(failStyle);
                            } else if (upper.contains("FLAKY") || upper.contains("SLOW")) {
                                cell.setCellStyle(warnStyle);
                            } else {
                                cell.setCellStyle(normalStyle);
                            }
                        }
                    }
                }

                for (int i = 0; i < sd.headers().length; i++) {
                    sheet.autoSizeColumn(i);
                }
            }

            try (FileOutputStream fos = new FileOutputStream(file)) {
                workbook.write(fos);
            }

            LoggerUtils.info("Excel exported successfully: " + file.getAbsolutePath());
        } catch (Exception e) {
            LoggerUtils.error("Failed exporting multi-sheet Excel", e);
        }
    }

    /** Longest text an Excel cell holds (POI throws above it, which used to lose the whole workbook). */
    static final int MAX_CELL_CHARS = 32_767;

    // The value as written to a cell: cut below the Excel limit with a marker that says how much was removed
    static String cellText(String value) {
        if (value == null || value.length() <= MAX_CELL_CHARS) {
            return value;
        }
        String marker = "...[truncated " + (value.length() - (MAX_CELL_CHARS - 40)) + " chars]";
        return value.substring(0, MAX_CELL_CHARS - 40) + marker;
    }}
