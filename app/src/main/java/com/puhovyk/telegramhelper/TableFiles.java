package com.puhovyk.telegramhelper;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;

import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;

import javax.xml.parsers.DocumentBuilderFactory;
import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import java.util.zip.ZipOutputStream;

public final class TableFiles {
    private TableFiles() {}

    public static List<List<String>> parseMarkdownTable(String text) {
        List<List<String>> best = new ArrayList<>();
        List<List<String>> current = new ArrayList<>();
        if (text == null) return best;
        String[] lines = text.split("\\r?\\n");
        for (String raw : lines) {
            String line = raw.trim();
            if (line.startsWith("|") && line.contains("|", 1)) {
                List<String> cells = splitMarkdownRow(line);
                boolean separator = !cells.isEmpty();
                for (String cell : cells) {
                    if (!cell.trim().matches(":?-{3,}:?")) { separator = false; break; }
                }
                if (separator) continue;
                current.add(cells);
            } else {
                if (current.size() > best.size()) best = current;
                current = new ArrayList<>();
            }
        }
        if (current.size() > best.size()) best = current;
        return best;
    }

    private static List<String> splitMarkdownRow(String line) {
        String value = line;
        if (value.startsWith("|")) value = value.substring(1);
        if (value.endsWith("|")) value = value.substring(0, value.length() - 1);
        String[] pieces = value.split("(?<!\\\\)\\|", -1);
        List<String> cells = new ArrayList<>();
        for (String piece : pieces) cells.add(piece.trim().replace("\\|", "|"));
        return cells;
    }

    public static String toMonospace(List<List<String>> rows) {
        if (rows == null || rows.isEmpty()) return "";
        int cols = 0;
        for (List<String> row : rows) cols = Math.max(cols, row.size());
        int[] widths = new int[cols];
        for (List<String> row : rows) {
            for (int c = 0; c < cols; c++) {
                String value = c < row.size() ? clean(row.get(c)) : "";
                widths[c] = Math.max(widths[c], Math.min(24, value.length()));
            }
        }
        StringBuilder out = new StringBuilder();
        StringBuilder rule = new StringBuilder();
        for (int c = 0; c < cols; c++) {
            if (c > 0) rule.append("-+-");
            for (int j = 0; j < Math.max(3, widths[c]); j++) rule.append('-');
        }
        for (int r = 0; r < rows.size(); r++) {
            List<String> row = rows.get(r);
            if (r > 1) out.append('\n');
            for (int c = 0; c < cols; c++) {
                if (c > 0) out.append(" | ");
                String value = c < row.size() ? clean(row.get(c)) : "";
                int max = Math.max(3, widths[c]);
                if (value.length() > max) value = value.substring(0, Math.max(0, max - 1)) + "…";
                out.append(value);
                for (int k = value.length(); k < max; k++) out.append(' ');
            }
            if (r == 0) out.append('\n').append(rule);
        }
        return out.toString();
    }

    private static String clean(String value) {
        return value == null ? "" : value.replace('\n', ' ').replace('\r', ' ').trim();
    }

    public static String escapeHtml(String value) {
        return value.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }

    public static Bitmap renderTable(List<List<String>> rows, String title) {
        int width = 1080;
        int cols = 0;
        for (List<String> row : rows) cols = Math.max(cols, row.size());
        cols = Math.max(1, cols);
        int horizontal = 28;
        int tableWidth = width - horizontal * 2;
        int cellWidth = Math.max(90, tableWidth / cols);
        int[] widths = new int[cols];
        for (int c = 0; c < cols; c++) widths[c] = cellWidth;
        int used = cellWidth * cols;
        widths[cols - 1] += tableWidth - used;

        Paint textPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        textPaint.setColor(0xff263448);
        textPaint.setTextSize(cols >= 6 ? 22 : 25);
        textPaint.setTypeface(android.graphics.Typeface.create("sans-serif", android.graphics.Typeface.NORMAL));
        Paint headerPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        headerPaint.setColor(0xff183b67);
        headerPaint.setTextSize(cols >= 6 ? 23 : 26);
        headerPaint.setTypeface(android.graphics.Typeface.create("sans-serif", android.graphics.Typeface.BOLD));
        Paint linePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        linePaint.setColor(0xffd9e0e9);
        linePaint.setStrokeWidth(2);
        Paint headerBg = new Paint(Paint.ANTI_ALIAS_FLAG);
        headerBg.setColor(0xffe8f0fb);
        Paint bg = new Paint(Paint.ANTI_ALIAS_FLAG);
        bg.setColor(0xffffffff);
        Paint titlePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        titlePaint.setColor(0xff172b45);
        titlePaint.setTextSize(34);
        titlePaint.setTypeface(android.graphics.Typeface.create("sans-serif", android.graphics.Typeface.BOLD));

        float lineHeight = textPaint.getTextSize() * 1.3f;
        List<List<List<String>>> wrapped = new ArrayList<>();
        int totalHeight = 44 + 58;
        for (int r = 0; r < rows.size(); r++) {
            List<List<String>> cellLines = new ArrayList<>();
            int maxLines = 1;
            for (int c = 0; c < cols; c++) {
                String value = c < rows.get(r).size() ? clean(rows.get(r).get(c)) : "";
                List<String> lines = wrap(value, (r == 0 ? headerPaint : textPaint), widths[c] - 24);
                cellLines.add(lines);
                maxLines = Math.max(maxLines, lines.size());
            }
            wrapped.add(cellLines);
            totalHeight += Math.max(58, (int)(maxLines * lineHeight + 26));
        }
        totalHeight += 32;
        totalHeight = Math.min(7000, Math.max(220, totalHeight));
        Bitmap bitmap = Bitmap.createBitmap(width, totalHeight, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bitmap);
        canvas.drawColor(0xfff4f7fb);
        canvas.drawText(title == null ? "PuhoVyk" : title, horizontal, 48, titlePaint);
        int y = 70;
        for (int r = 0; r < rows.size(); r++) {
            List<List<String>> cellLines = wrapped.get(r);
            int maxLines = 1;
            for (List<String> lines : cellLines) maxLines = Math.max(maxLines, lines.size());
            int rowHeight = Math.max(58, (int)(maxLines * lineHeight + 26));
            if (r == 0) canvas.drawRect(horizontal, y, width - horizontal, y + rowHeight, headerBg);
            else canvas.drawRect(horizontal, y, width - horizontal, y + rowHeight, bg);
            int x = horizontal;
            for (int c = 0; c < cols; c++) {
                Paint p = r == 0 ? headerPaint : textPaint;
                float baseline = y + 18 + p.getTextSize();
                List<String> lines = cellLines.get(c);
                for (int k = 0; k < lines.size(); k++) {
                    canvas.drawText(lines.get(k), x + 12, baseline + k * lineHeight, p);
                }
                x += widths[c];
                if (c < cols - 1) canvas.drawLine(x, y, x, y + rowHeight, linePaint);
            }
            canvas.drawLine(horizontal, y + rowHeight, width - horizontal, y + rowHeight, linePaint);
            y += rowHeight;
        }
        return bitmap;
    }

    private static List<String> wrap(String value, Paint paint, int maxWidth) {
        List<String> result = new ArrayList<>();
        if (value.isEmpty()) { result.add(""); return result; }
        String[] words = value.split("\\s+");
        StringBuilder line = new StringBuilder();
        for (String word : words) {
            String candidate = line.length() == 0 ? word : line + " " + word;
            if (paint.measureText(candidate) <= maxWidth) {
                line.setLength(0); line.append(candidate);
            } else {
                if (line.length() > 0) result.add(line.toString());
                line.setLength(0);
                if (paint.measureText(word) <= maxWidth) line.append(word);
                else {
                    String part = "";
                    for (int i = 0; i < word.length(); i++) {
                        String next = part + word.charAt(i);
                        if (paint.measureText(next) > maxWidth && !part.isEmpty()) {
                            result.add(part);
                            part = "" + word.charAt(i);
                        } else part = next;
                    }
                    line.append(part);
                }
            }
        }
        if (line.length() > 0) result.add(line.toString());
        if (result.isEmpty()) result.add(value);
        return result;
    }

    public static File createXlsx(Context context, List<List<String>> rows, String title) {
        File file = new File(context.getCacheDir(), "puhovyk-table.xlsx");
        try (FileOutputStream fos = new FileOutputStream(file); ZipOutputStream zip = new ZipOutputStream(fos)) {
            put(zip, "[Content_Types].xml",
                "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>" +
                "<Types xmlns=\"http://schemas.openxmlformats.org/package/2006/content-types\">" +
                "<Default Extension=\"rels\" ContentType=\"application/vnd.openxmlformats-package.relationships+xml\"/>" +
                "<Default Extension=\"xml\" ContentType=\"application/xml\"/>" +
                "<Override PartName=\"/xl/workbook.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml\"/>" +
                "<Override PartName=\"/xl/worksheets/sheet1.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml\"/>" +
                "<Override PartName=\"/xl/styles.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.spreadsheetml.styles+xml\"/>" +
                "</Types>");
            put(zip, "_rels/.rels",
                "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>" +
                "<Relationships xmlns=\"http://schemas.openxmlformats.org/package/2006/relationships\">" +
                "<Relationship Id=\"rId1\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument\" Target=\"xl/workbook.xml\"/>" +
                "</Relationships>");
            put(zip, "xl/workbook.xml",
                "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>" +
                "<workbook xmlns=\"http://schemas.openxmlformats.org/spreadsheetml/2006/main\" xmlns:r=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships\">" +
                "<sheets><sheet name=\"PuhoVyk\" sheetId=\"1\" r:id=\"rId1\"/></sheets></workbook>");
            put(zip, "xl/_rels/workbook.xml.rels",
                "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>" +
                "<Relationships xmlns=\"http://schemas.openxmlformats.org/package/2006/relationships\">" +
                "<Relationship Id=\"rId1\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet\" Target=\"worksheets/sheet1.xml\"/>" +
                "<Relationship Id=\"rId2\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles\" Target=\"styles.xml\"/>" +
                "</Relationships>");
            put(zip, "xl/styles.xml",
                "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>" +
                "<styleSheet xmlns=\"http://schemas.openxmlformats.org/spreadsheetml/2006/main\">" +
                "<fonts count=\"2\"><font><sz val=\"11\"/><name val=\"Calibri\"/></font><font><b/><color rgb=\"FFFFFFFF\"/><sz val=\"11\"/><name val=\"Calibri\"/></font></fonts>" +
                "<fills count=\"3\"><fill><patternFill patternType=\"none\"/></fill><fill><patternFill patternType=\"gray125\"/></fill><fill><patternFill patternType=\"solid\"><fgColor rgb=\"FF24558C\"/><bgColor indexed=\"64\"/></patternFill></fill></fills>" +
                "<borders count=\"2\"><border><left/><right/><top/><bottom/><diagonal/></border><border><left style=\"thin\"><color rgb=\"FFD9E0E9\"/></left><right style=\"thin\"><color rgb=\"FFD9E0E9\"/></right><top style=\"thin\"><color rgb=\"FFD9E0E9\"/></top><bottom style=\"thin\"><color rgb=\"FFD9E0E9\"/></bottom><diagonal/></border></borders>" +
                "<cellStyleXfs count=\"1\"><xf numFmtId=\"0\" fontId=\"0\" fillId=\"0\" borderId=\"0\"/></cellStyleXfs>" +
                "<cellXfs count=\"2\"><xf numFmtId=\"0\" fontId=\"0\" fillId=\"0\" borderId=\"1\" xfId=\"0\" applyAlignment=\"1\"><alignment vertical=\"center\" wrapText=\"1\"/></xf><xf numFmtId=\"0\" fontId=\"1\" fillId=\"2\" borderId=\"1\" xfId=\"0\" applyAlignment=\"1\"><alignment horizontal=\"center\" vertical=\"center\" wrapText=\"1\"/></xf></cellXfs>" +
                "</styleSheet>");
            StringBuilder sheet = new StringBuilder();
            sheet.append("<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>");
            sheet.append("<worksheet xmlns=\"http://schemas.openxmlformats.org/spreadsheetml/2006/main\"><sheetViews><sheetView workbookViewId=\"0\"><pane ySplit=\"1\" topLeftCell=\"A2\" activePane=\"bottomLeft\" state=\"frozen\"/></sheetView></sheetViews><sheetFormatPr defaultRowHeight=\"20\"/><sheetData>");
            int maxCols = 0;
            for (List<String> row : rows) maxCols = Math.max(maxCols, row.size());
            sheet.append("<cols>");
            for (int c = 0; c < maxCols; c++) {
                int maxLen = 10;
                for (List<String> row : rows) if (c < row.size()) maxLen = Math.max(maxLen, Math.min(42, row.get(c).length() + 2));
                sheet.append("<col min=\"").append(c + 1).append("\" max=\"").append(c + 1).append("\" width=\"").append(maxLen).append("\" customWidth=\"1\"/>");
            }
            sheet.append("</cols>");
            for (int r = 0; r < rows.size(); r++) {
                sheet.append("<row r=\"").append(r + 1).append("\" ht=\"").append(r == 0 ? "26" : "20").append("\" customHeight=\"1\">");
                List<String> row = rows.get(r);
                for (int c = 0; c < row.size(); c++) {
                    String ref = columnName(c + 1) + (r + 1);
                    String val = row.get(c) == null ? "" : row.get(c);
                    sheet.append("<c r=\"").append(ref).append("\" t=\"inlineStr\" s=\"").append(r == 0 ? "1" : "0").append("\"><is><t xml:space=\"preserve\">").append(xml(val)).append("</t></is></c>");
                }
                sheet.append("</row>");
            }
            sheet.append("</sheetData><autoFilter ref=\"A1:").append(columnName(Math.max(1, maxCols))).append(rows.size()).append("\"/></worksheet>");
            put(zip, "xl/worksheets/sheet1.xml", sheet.toString());
        } catch (Exception e) {
            return null;
        }
        return file;
    }

    private static String columnName(int number) {
        StringBuilder s = new StringBuilder();
        while (number > 0) {
            int rem = (number - 1) % 26;
            s.insert(0, (char)('A' + rem));
            number = (number - 1) / 26;
        }
        return s.toString();
    }

    private static String xml(String value) {
        return value.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;").replace("'", "&apos;");
    }

    private static void put(ZipOutputStream zip, String name, String content) throws Exception {
        zip.putNextEntry(new ZipEntry(name));
        zip.write(content.getBytes(StandardCharsets.UTF_8));
        zip.closeEntry();
    }

    public static String readXlsx(byte[] bytes) throws Exception {
        Map<String, byte[]> entries = new HashMap<>();
        try (ZipInputStream zip = new ZipInputStream(new ByteArrayInputStream(bytes))) {
            ZipEntry entry;
            byte[] buffer = new byte[8192];
            while ((entry = zip.getNextEntry()) != null) {
                if (!entry.isDirectory()) {
                    java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
                    int n;
                    while ((n = zip.read(buffer)) != -1) out.write(buffer, 0, n);
                    entries.put(entry.getName(), out.toByteArray());
                }
                zip.closeEntry();
            }
        }
        List<String> shared = new ArrayList<>();
        byte[] sharedBytes = entries.get("xl/sharedStrings.xml");
        if (sharedBytes != null) {
            Document doc = parseXml(sharedBytes);
            NodeList sis = doc.getElementsByTagName("si");
            for (int i = 0; i < sis.getLength(); i++) shared.add(sis.item(i).getTextContent());
        }
        byte[] sheetBytes = entries.get("xl/worksheets/sheet1.xml");
        if (sheetBytes == null) throw new Exception("Не найден первый лист Excel.");
        Document sheet = parseXml(sheetBytes);
        NodeList rowNodes = sheet.getElementsByTagName("row");
        StringBuilder result = new StringBuilder();
        for (int r = 0; r < rowNodes.getLength(); r++) {
            Element row = (Element)rowNodes.item(r);
            NodeList cells = row.getElementsByTagName("c");
            Map<Integer, String> values = new HashMap<>();
            int maxCol = 0;
            for (int c = 0; c < cells.getLength(); c++) {
                Element cell = (Element)cells.item(c);
                int col = columnIndex(cell.getAttribute("r"));
                maxCol = Math.max(maxCol, col);
                String type = cell.getAttribute("t");
                String value = "";
                NodeList vs = cell.getElementsByTagName("v");
                if (vs.getLength() > 0) value = vs.item(0).getTextContent();
                else {
                    NodeList ts = cell.getElementsByTagName("t");
                    if (ts.getLength() > 0) value = ts.item(0).getTextContent();
                }
                if ("s".equals(type)) {
                    try { int ix = Integer.parseInt(value); value = ix >= 0 && ix < shared.size() ? shared.get(ix) : value; } catch (Exception ignored) {}
                }
                values.put(col, value);
            }
            for (int c = 1; c <= maxCol; c++) {
                if (c > 1) result.append('\t');
                result.append(values.containsKey(c) ? values.get(c).replace("\t", " ") : "");
            }
            if (r < rowNodes.getLength() - 1) result.append('\n');
        }
        if (result.length() == 0) throw new Exception("В первом листе Excel не найдено строк.");
        return result.toString();
    }

    private static Document parseXml(byte[] bytes) throws Exception {
        DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
        factory.setNamespaceAware(false);
        try { factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true); } catch (Exception ignored) {}
        try { factory.setFeature("http://xml.org/sax/features/external-general-entities", false); } catch (Exception ignored) {}
        try { factory.setFeature("http://xml.org/sax/features/external-parameter-entities", false); } catch (Exception ignored) {}
        return factory.newDocumentBuilder().parse(new ByteArrayInputStream(bytes));
    }

    private static int columnIndex(String reference) {
        int value = 0;
        for (int i = 0; i < reference.length(); i++) {
            char ch = reference.charAt(i);
            if (ch >= 'A' && ch <= 'Z') value = value * 26 + (ch - 'A' + 1);
            else break;
        }
        return Math.max(1, value);
    }
}
