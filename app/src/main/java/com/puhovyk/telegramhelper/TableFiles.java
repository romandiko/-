package com.puhovyk.telegramhelper;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;
import javax.xml.parsers.DocumentBuilderFactory;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.zip.*;

public final class TableFiles {
    private TableFiles() {}

    public static List<List<String>> parseMarkdownTable(String text) {
        List<List<String>> best = new ArrayList<>(), current = new ArrayList<>();
        if (text == null) return best;
        for (String raw : text.split("\\r?\\n")) {
            String line = raw.trim();
            if (line.startsWith("|") && line.indexOf('|', 1) >= 0) {
                String v = line.substring(1, line.endsWith("|") ? line.length() - 1 : line.length());
                String[] bits = v.split("(?<!\\\\)\\|", -1);
                List<String> cells = new ArrayList<>();
                boolean separator = bits.length > 0;
                for (String bit : bits) {
                    String cell = bit.trim().replace("\\|", "|");
                    cells.add(cell);
                    if (!cell.matches(":?-{3,}:?")) separator = false;
                }
                if (!separator) current.add(cells);
            } else {
                if (current.size() > best.size()) best = current;
                current = new ArrayList<>();
            }
        }
        if (current.size() > best.size()) best = current;
        return best;
    }

    public static String toMonospace(List<List<String>> rows) {
        int cols = 0;
        for (List<String> r : rows) cols = Math.max(cols, r.size());
        int[] w = new int[cols];
        for (List<String> r : rows) for (int c = 0; c < cols; c++)
            w[c] = Math.max(w[c], Math.min(22, c < r.size() ? clean(r.get(c)).length() : 0));
        StringBuilder out = new StringBuilder(), rule = new StringBuilder();
        for (int c = 0; c < cols; c++) {
            if (c > 0) rule.append("-+-");
            for (int i = 0; i < Math.max(3, w[c]); i++) rule.append('-');
        }
        for (int r = 0; r < rows.size(); r++) {
            if (r > 0) out.append('\n');
            for (int c = 0; c < cols; c++) {
                if (c > 0) out.append(" | ");
                String s = c < rows.get(r).size() ? clean(rows.get(r).get(c)) : "";
                int max = Math.max(3, w[c]);
                if (s.length() > max) s = s.substring(0, Math.max(0, max - 1)) + "…";
                out.append(s);
                for (int i = s.length(); i < max; i++) out.append(' ');
            }
            if (r == 0) out.append('\n').append(rule);
        }
        return out.toString();
    }

    public static String escapeHtml(String s) {
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }

    private static String clean(String s) {
        return s == null ? "" : s.replace('\n', ' ').replace('\r', ' ').trim();
    }

    public static Bitmap renderTable(List<List<String>> rows, String title) {
        int width = 1080, cols = 1;
        for (List<String> r : rows) cols = Math.max(cols, r.size());
        int left = 28, tableWidth = width - left * 2;
        int baseW = tableWidth / cols;
        int[] widths = new int[cols];
        Arrays.fill(widths, baseW);
        widths[cols - 1] += tableWidth - baseW * cols;
        Paint normal = new Paint(3), bold = new Paint(3), rule = new Paint(3), header = new Paint(3), titlePaint = new Paint(3);
        normal.setColor(0xff263448); normal.setTextSize(cols > 5 ? 22 : 25);
        bold.setColor(0xff183b67); bold.setTextSize(cols > 5 ? 23 : 26); bold.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        titlePaint.setColor(0xff172b45); titlePaint.setTextSize(34); titlePaint.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        rule.setColor(0xffd9e0e9); rule.setStrokeWidth(2); header.setColor(0xffe8f0fb);
        float lineH = normal.getTextSize() * 1.3f;
        List<List<List<String>>> all = new ArrayList<>();
        int height = 116;
        for (int r = 0; r < rows.size(); r++) {
            List<List<String>> cells = new ArrayList<>(); int maxLines = 1;
            for (int c = 0; c < cols; c++) {
                String s = c < rows.get(r).size() ? clean(rows.get(r).get(c)) : "";
                List<String> parts = wrap(s, r == 0 ? bold : normal, widths[c] - 22);
                cells.add(parts); maxLines = Math.max(maxLines, parts.size());
            }
            all.add(cells); height += Math.max(58, (int)(maxLines * lineH + 26));
        }
        height = Math.min(7000, height + 24);
        Bitmap bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bmp); canvas.drawColor(0xfff4f7fb); canvas.drawText(title, left, 48, titlePaint);
        int y = 70;
        for (int r = 0; r < rows.size(); r++) {
            int maxLines = 1;
            for (List<String> x : all.get(r)) maxLines = Math.max(maxLines, x.size());
            int rh = Math.max(58, (int)(maxLines * lineH + 26));
            canvas.drawRect(left, y, width - left, y + rh, r == 0 ? header : new Paint().setColorAndReturn());
            int x = left;
            for (int c = 0; c < cols; c++) {
                Paint p = r == 0 ? bold : normal;
                List<String> lines = all.get(r).get(c);
                for (int j = 0; j < lines.size(); j++) canvas.drawText(lines.get(j), x + 11, y + 18 + p.getTextSize() + j * lineH, p);
                x += widths[c];
                if (c < cols - 1) canvas.drawLine(x, y, x, y + rh, rule);
            }
            canvas.drawLine(left, y + rh, width - left, y + rh, rule);
            y += rh;
        }
        return bmp;
    }

    private static List<String> wrap(String value, Paint p, int maxWidth) {
        List<String> out = new ArrayList<>();
        if (value.isEmpty()) { out.add(""); return out; }
        StringBuilder line = new StringBuilder();
        for (String word : value.split("\\s+")) {
            String candidate = line.length() == 0 ? word : line + " " + word;
            if (p.measureText(candidate) <= maxWidth) line.setLength(0); else {
                if (line.length() > 0) out.add(line.toString());
                line.setLength(0);
            }
            if (p.measureText(word) <= maxWidth) {
                if (line.length() > 0) line.append(' ');
                line.append(word);
            } else {
                String part = "";
                for (int i = 0; i < word.length(); i++) {
                    String next = part + word.charAt(i);
                    if (p.measureText(next) > maxWidth && !part.isEmpty()) { out.add(part); part = "" + word.charAt(i); }
                    else part = next;
                }
                line.append(part);
            }
        }
        if (line.length() > 0) out.add(line.toString());
        return out;
    }

    private static class PaintCompat extends Paint {
        PaintCompat() { super(3); setColor(0xffffffff); }
    }

    public static File createXlsx(Context context, List<List<String>> rows, String ignoredTitle) {
        File file = new File(context.getCacheDir(), "puhovyk-table.xlsx");
        try (ZipOutputStream z = new ZipOutputStream(new FileOutputStream(file))) {
            put(z, "[Content_Types].xml", "<?xml version=\"1.0\" encoding=\"UTF-8\"?><Types xmlns=\"http://schemas.openxmlformats.org/package/2006/content-types\"><Default Extension=\"rels\" ContentType=\"application/vnd.openxmlformats-package.relationships+xml\"/><Default Extension=\"xml\" ContentType=\"application/xml\"/><Override PartName=\"/xl/workbook.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml\"/><Override PartName=\"/xl/worksheets/sheet1.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml\"/><Override PartName=\"/xl/styles.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.spreadsheetml.styles+xml\"/></Types>");
            put(z, "_rels/.rels", "<?xml version=\"1.0\"?><Relationships xmlns=\"http://schemas.openxmlformats.org/package/2006/relationships\"><Relationship Id=\"rId1\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument\" Target=\"xl/workbook.xml\"/></Relationships>");
            put(z, "xl/workbook.xml", "<?xml version=\"1.0\"?><workbook xmlns=\"http://schemas.openxmlformats.org/spreadsheetml/2006/main\" xmlns:r=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships\"><sheets><sheet name=\"PuhoVyk\" sheetId=\"1\" r:id=\"rId1\"/></sheets></workbook>");
            put(z, "xl/_rels/workbook.xml.rels", "<?xml version=\"1.0\"?><Relationships xmlns=\"http://schemas.openxmlformats.org/package/2006/relationships\"><Relationship Id=\"rId1\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet\" Target=\"worksheets/sheet1.xml\"/><Relationship Id=\"rId2\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles\" Target=\"styles.xml\"/></Relationships>");
            put(z, "xl/styles.xml", "<?xml version=\"1.0\"?><styleSheet xmlns=\"http://schemas.openxmlformats.org/spreadsheetml/2006/main\"><fonts count=\"2\"><font><sz val=\"11\"/><name val=\"Calibri\"/></font><font><b/><color rgb=\"FFFFFFFF\"/><sz val=\"11\"/><name val=\"Calibri\"/></font></fonts><fills count=\"3\"><fill><patternFill patternType=\"none\"/></fill><fill><patternFill patternType=\"gray125\"/></fill><fill><patternFill patternType=\"solid\"><fgColor rgb=\"FF24558C\"/></patternFill></fill></fills><borders count=\"1\"><border><left/><right/><top/><bottom/><diagonal/></border></borders><cellStyleXfs count=\"1\"><xf numFmtId=\"0\" fontId=\"0\" fillId=\"0\" borderId=\"0\"/></cellStyleXfs><cellXfs count=\"2\"><xf numFmtId=\"0\" fontId=\"0\" fillId=\"0\" borderId=\"0\" xfId=\"0\"/><xf numFmtId=\"0\" fontId=\"1\" fillId=\"2\" borderId=\"0\" xfId=\"0\"/></cellXfs></styleSheet>");
            StringBuilder s = new StringBuilder("<?xml version=\"1.0\"?><worksheet xmlns=\"http://schemas.openxmlformats.org/spreadsheetml/2006/main\"><sheetViews><sheetView workbookViewId=\"0\"><pane ySplit=\"1\" topLeftCell=\"A2\" activePane=\"bottomLeft\" state=\"frozen\"/></sheetView></sheetViews><sheetData>");
            for (int r = 0; r < rows.size(); r++) {
                s.append("<row r=\"").append(r + 1).append("\">");
                for (int c = 0; c < rows.get(r).size(); c++) {
                    s.append("<c r=\"").append(col(c + 1)).append(r + 1).append("\" t=\"inlineStr\" s=\"").append(r == 0 ? "1" : "0").append("\"><is><t xml:space=\"preserve\">").append(xml(rows.get(r).get(c))).append("</t></is></c>");
                }
                s.append("</row>");
            }
            s.append("</sheetData></worksheet>");
            put(z, "xl/worksheets/sheet1.xml", s.toString());
            return file;
        } catch (Exception e) { return null; }
    }

    private static void put(ZipOutputStream z, String name, String value) throws Exception {
        z.putNextEntry(new ZipEntry(name)); z.write(value.getBytes(StandardCharsets.UTF_8)); z.closeEntry();
    }
    private static String col(int n) {
        StringBuilder s = new StringBuilder();
        while (n > 0) { int r = (n - 1) % 26; s.insert(0, (char)('A' + r)); n = (n - 1) / 26; }
        return s.toString();
    }
    private static String xml(String s) {
        if (s == null) return "";
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;").replace("'", "&apos;");
    }

    public static String readXlsx(byte[] bytes) throws Exception {
        Map<String, byte[]> entries = new HashMap<>();
        try (ZipInputStream z = new ZipInputStream(new ByteArrayInputStream(bytes))) {
            ZipEntry e; byte[] buf = new byte[8192];
            while ((e = z.getNextEntry()) != null) {
                if (!e.isDirectory()) {
                    ByteArrayOutputStream out = new ByteArrayOutputStream(); int n;
                    while ((n = z.read(buf)) > 0) out.write(buf, 0, n);
                    entries.put(e.getName(), out.toByteArray());
                }
                z.closeEntry();
            }
        }
        List<String> shared = new ArrayList<>();
        if (entries.containsKey("xl/sharedStrings.xml")) {
            Document d = parse(entries.get("xl/sharedStrings.xml"));
            NodeList list = d.getElementsByTagName("si");
            for (int i = 0; i < list.getLength(); i++) shared.add(list.item(i).getTextContent());
        }
        byte[] sb = entries.get("xl/worksheets/sheet1.xml");
        if (sb == null) throw new Exception("Не найден первый лист XLSX.");
        Document d = parse(sb); NodeList rows = d.getElementsByTagName("row");
        StringBuilder result = new StringBuilder();
        for (int r = 0; r < rows.getLength(); r++) {
            Element row = (Element)rows.item(r); NodeList cells = row.getElementsByTagName("c");
            Map<Integer, String> values = new HashMap<>(); int max = 0;
            for (int c = 0; c < cells.getLength(); c++) {
                Element cell = (Element)cells.item(c); int index = colIndex(cell.getAttribute("r")); max = Math.max(max, index);
                String value = ""; NodeList v = cell.getElementsByTagName("v");
                if (v.getLength() > 0) value = v.item(0).getTextContent();
                else { NodeList t = cell.getElementsByTagName("t"); if (t.getLength() > 0) value = t.item(0).getTextContent(); }
                if ("s".equals(cell.getAttribute("t"))) {
                    try { int i = Integer.parseInt(value); if (i >= 0 && i < shared.size()) value = shared.get(i); } catch (Exception ignored) {}
                }
                values.put(index, value);
            }
            for (int c = 1; c <= max; c++) { if (c > 1) result.append('\t'); result.append(values.getOrDefault(c, "")); }
            if (r < rows.getLength() - 1) result.append('\n');
        }
        if (result.length() == 0) throw new Exception("В Excel не найдены строки.");
        return result.toString();
    }

    private static Document parse(byte[] b) throws Exception {
        DocumentBuilderFactory f = DocumentBuilderFactory.newInstance();
        f.setNamespaceAware(false);
        try { f.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true); } catch (Exception ignored) {}
        try { f.setFeature("http://xml.org/sax/features/external-general-entities", false); } catch (Exception ignored) {}
        try { f.setFeature("http://xml.org/sax/features/external-parameter-entities", false); } catch (Exception ignored) {}
        return f.newDocumentBuilder().parse(new ByteArrayInputStream(b));
    }
    private static int colIndex(String ref) {
        int v = 0;
        for (int i = 0; i < ref.length(); i++) { char ch = ref.charAt(i); if (ch >= 'A' && ch <= 'Z') v = v * 26 + ch - 'A' + 1; else break; }
        return Math.max(1, v);
    }
}
