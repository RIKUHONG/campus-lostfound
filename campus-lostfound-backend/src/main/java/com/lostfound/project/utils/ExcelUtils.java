package com.lostfound.project.utils;

import com.lostfound.project.exception.CustomException;
import org.apache.poi.ss.usermodel.BorderStyle;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.FillPatternType;
import org.apache.poi.ss.usermodel.Font;
import org.apache.poi.ss.usermodel.HorizontalAlignment;
import org.apache.poi.ss.usermodel.IndexedColors;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.VerticalAlignment;
import org.apache.poi.xssf.streaming.SXSSFSheet;
import org.apache.poi.xssf.streaming.SXSSFWorkbook;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.List;

/**
 * Excel 导出工具（SXSSF 流式写，适配大数据量；表头冻结 + 淡蓝表头样式）
 */
public final class ExcelUtils {

    private static final int WINDOW_SIZE = 100;
    private static final int MAX_COLUMN_WIDTH = 60;

    private ExcelUtils() {
    }

    /**
     * 构建单 sheet xlsx 字节数组
     *
     * @param sheetName sheet 名
     * @param headers   中文表头
     * @param rows      数据行（与表头等宽的字符串列，null 单元格渲染为空串）
     */
    public static byte[] build(String sheetName, List<String> headers, List<List<String>> rows) {
        try (SXSSFWorkbook workbook = new SXSSFWorkbook(WINDOW_SIZE);
             ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            workbook.setCompressTempFiles(true);
            SXSSFSheet sheet = workbook.createSheet(sheetName);
            sheet.createFreezePane(0, 1);

            CellStyle headerStyle = workbook.createCellStyle();
            Font headerFont = workbook.createFont();
            headerFont.setBold(true);
            headerFont.setFontHeightInPoints((short) 11);
            headerStyle.setFont(headerFont);
            headerStyle.setFillForegroundColor(IndexedColors.PALE_BLUE.getIndex());
            headerStyle.setFillPattern(FillPatternType.SOLID_FOREGROUND);
            headerStyle.setAlignment(HorizontalAlignment.CENTER);
            headerStyle.setVerticalAlignment(VerticalAlignment.CENTER);
            headerStyle.setBorderBottom(BorderStyle.THIN);

            Font dataFont = workbook.createFont();
            dataFont.setFontHeightInPoints((short) 10);
            CellStyle dataStyle = workbook.createCellStyle();
            dataStyle.setFont(dataFont);
            dataStyle.setVerticalAlignment(VerticalAlignment.CENTER);

            int[] widths = new int[headers.size()];
            Row headerRow = sheet.createRow(0);
            headerRow.setHeightInPoints(22);
            for (int i = 0; i < headers.size(); i++) {
                Cell cell = headerRow.createCell(i);
                cell.setCellValue(headers.get(i));
                cell.setCellStyle(headerStyle);
                widths[i] = displayWidth(headers.get(i));
            }
            int rowIndex = 1;
            for (List<String> row : rows) {
                Row dataRow = sheet.createRow(rowIndex++);
                for (int i = 0; i < headers.size(); i++) {
                    String value = row == null || row.size() <= i ? null : row.get(i);
                    Cell cell = dataRow.createCell(i);
                    cell.setCellValue(value == null ? "" : value);
                    cell.setCellStyle(dataStyle);
                    if (value != null) {
                        widths[i] = Math.max(widths[i], displayWidth(value));
                    }
                }
            }
            for (int i = 0; i < widths.length; i++) {
                sheet.setColumnWidth(i, Math.min(widths[i] + 4, MAX_COLUMN_WIDTH) * 256);
            }
            workbook.write(out);
            workbook.dispose();
            return out.toByteArray();
        } catch (IOException e) {
            throw new CustomException("Excel 生成失败，请稍后重试");
        }
    }

    /** 列宽估算：中日韩字符按 2 个字符宽度计 */
    private static int displayWidth(String value) {
        int width = 0;
        for (int i = 0; i < value.length(); i++) {
            width += value.charAt(i) > 255 ? 2 : 1;
        }
        return width;
    }
}
