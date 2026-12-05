package com.jeevis.recipes;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.graphics.pdf.PdfDocument;
import android.text.Layout;
import android.text.StaticLayout;
import android.text.TextPaint;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.File;
import java.io.FileOutputStream;

/** Draws a recipe as an A4 PDF. Data comes from the app screen as JSON. */
public class PdfMaker {
    private static final int W = 595, H = 842, M = 36;
    private static final int GREEN = Color.rgb(47, 107, 58), ORANGE = Color.rgb(200, 100, 30),
            GREY = Color.rgb(110, 110, 110), LINE = Color.rgb(225, 223, 218), LIGHT = Color.rgb(251, 238, 227);

    private final PdfDocument doc = new PdfDocument();
    private PdfDocument.Page page;
    private Canvas c;
    private float y;
    private int pageNo = 0;
    private String footer = "";

    private static TextPaint paint(float size, boolean bold, int color) {
        TextPaint p = new TextPaint(Paint.ANTI_ALIAS_FLAG);
        p.setTextSize(size);
        p.setColor(color);
        p.setTypeface(bold ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
        return p;
    }

    private static StaticLayout lay(String t, TextPaint p, int w, Layout.Alignment a) {
        if (t == null) t = "";
        return StaticLayout.Builder.obtain(t, 0, t.length(), p, Math.max(w, 10)).setAlignment(a).build();
    }

    private void drawLayout(StaticLayout l, float x, float top) {
        c.save();
        c.translate(x, top);
        l.draw(c);
        c.restore();
    }

    private void newPage() {
        finishPage();
        pageNo++;
        page = doc.startPage(new PdfDocument.PageInfo.Builder(W, H, pageNo).create());
        c = page.getCanvas();
        y = M;
    }

    private void finishPage() {
        if (page == null) return;
        TextPaint fp = paint(8, false, GREY);
        c.drawText(footer, M, H - 18, fp);
        String pn = "Page " + pageNo;
        c.drawText(pn, W - M - fp.measureText(pn), H - 18, fp);
        doc.finishPage(page);
        page = null;
    }

    private void ensure(float h) { if (y + h > H - M - 10) newPage(); }

    private void section(String title, String body) {
        if (body == null || body.trim().isEmpty()) return;
        TextPaint hp = paint(12, true, GREEN), bp = paint(10.5f, false, Color.BLACK);
        int w = W - 2 * M;
        ensure(40);
        y += 14;
        c.drawText(title, M, y + 12, hp);
        y += 20;
        for (String para : body.split("\n")) {
            StaticLayout l = lay(para.isEmpty() ? " " : para, bp, w, Layout.Alignment.ALIGN_NORMAL);
            ensure(l.getHeight());
            drawLayout(l, M, y);
            y += l.getHeight() + 2;
        }
    }

    public static File make(Context ctx, JSONObject d, String fileName) throws Exception {
        PdfMaker m = new PdfMaker();
        m.footer = d.optString("footer", "");
        m.build(d);
        File dir = new File(ctx.getCacheDir(), "pdf");
        dir.mkdirs();
        File[] old = dir.listFiles();
        if (old != null) for (File o : old) o.delete();
        File f = new File(dir, fileName);
        try (FileOutputStream out = new FileOutputStream(f)) { m.doc.writeTo(out); }
        m.doc.close();
        return f;
    }

    private void build(JSONObject d) throws Exception {
        boolean showCost = d.optBoolean("showCost", true);
        int w = W - 2 * M;
        newPage();

        // Header band
        Paint band = new Paint();
        band.setColor(GREEN);
        c.drawRect(0, 0, W, 78, band);
        TextPaint tp = paint(20, true, Color.WHITE);
        StaticLayout tl = lay(d.optString("title"), tp, w - 90, Layout.Alignment.ALIGN_NORMAL);
        drawLayout(tl, M, 18);
        TextPaint bp = paint(11, true, Color.WHITE);
        String brand = d.optString("brand");
        c.drawText(brand, W - M - bp.measureText(brand), 34, bp);
        TextPaint sp = paint(10, false, Color.rgb(220, 235, 222));
        c.drawText(d.optString("company"), M, 18 + tl.getHeight() + 16, sp);
        y = 96;

        // Batch line
        TextPaint big = paint(13, true, Color.BLACK);
        c.drawText(d.optString("batch"), M, y + 12, big);
        TextPaint small = paint(9.5f, false, GREY);
        String dt = d.optString("date");
        c.drawText(dt, W - M - small.measureText(dt), y + 12, small);
        y += 26;

        // Cost boxes
        if (showCost) {
            JSONArray boxes = d.optJSONArray("boxes");
            if (boxes != null && boxes.length() > 0) {
                float bw = (w - 10 * (boxes.length() - 1)) / (float) boxes.length();
                Paint bg = new Paint(Paint.ANTI_ALIAS_FLAG);
                bg.setColor(LIGHT);
                TextPaint vp = paint(16, true, ORANGE), lp = paint(9, false, GREY);
                for (int i = 0; i < boxes.length(); i++) {
                    JSONObject b = boxes.getJSONObject(i);
                    float x = M + i * (bw + 10);
                    c.drawRoundRect(x, y, x + bw, y + 48, 8, 8, bg);
                    String v = b.optString("v"), l = b.optString("l");
                    c.drawText(v, x + (bw - vp.measureText(v)) / 2, y + 24, vp);
                    c.drawText(l, x + (bw - lp.measureText(l)) / 2, y + 39, lp);
                }
                y += 58;
                String warn = d.optString("warn");
                if (!warn.isEmpty()) {
                    c.drawText(warn, M, y + 8, paint(9, false, ORANGE));
                    y += 16;
                }
            }
        }

        // Ingredients table
        int qW = 95, cW = showCost ? 80 : 0, nW = w - qW - cW - 8;
        TextPaint th = paint(9, true, GREY);
        TextPaint nP = paint(11, false, Color.BLACK), subP = paint(8.5f, false, GREY);
        TextPaint qP = paint(11.5f, true, GREEN), cP = paint(10.5f, false, Color.BLACK);
        Paint ln = new Paint();
        ln.setColor(LINE);
        ln.setStrokeWidth(0.8f);

        y += 6;
        c.drawText("INGREDIENTS", M, y + 10, paint(12, true, GREEN));
        y += 20;
        Runnable header = () -> {
            c.drawText("Item", M + 4, y + 10, th);
            String q = "Quantity";
            c.drawText(q, M + nW + qW - th.measureText(q), y + 10, th);
            if (cW > 0) c.drawText("Cost", W - M - 4 - th.measureText("Cost"), y + 10, th);
            y += 15;
            c.drawLine(M, y, W - M, y, ln);
            y += 4;
        };
        header.run();

        JSONArray rows = d.optJSONArray("rows");
        for (int i = 0; rows != null && i < rows.length(); i++) {
            JSONObject r = rows.getJSONObject(i);
            if (r.has("h")) {
                StaticLayout hl = lay(r.optString("h"), paint(11, true, GREEN), w - 16, Layout.Alignment.ALIGN_NORMAL);
                float hh = hl.getHeight() + 10;
                if (y + hh + 30 > H - M - 10) { newPage(); header.run(); }
                Paint hb = new Paint();
                hb.setColor(Color.rgb(232, 242, 234));
                c.drawRect(M, y, W - M, y + hh, hb);
                drawLayout(hl, M + 8, y + 5);
                y += hh + 3;
                continue;
            }
            StaticLayout nl = lay(r.optString("n"), nP, nW - 4, Layout.Alignment.ALIGN_NORMAL);
            String sub = r.optString("b");
            float h = nl.getHeight() + (sub.isEmpty() ? 0 : 12) + 8;
            if (y + h > H - M - 10) { newPage(); header.run(); }
            drawLayout(nl, M + 4, y + 2);
            if (!sub.isEmpty()) c.drawText(sub, M + 4, y + nl.getHeight() + 12, subP);
            String q = r.optString("q");
            c.drawText(q, M + nW + qW - qP.measureText(q), y + 14, qP);
            String q2 = r.optString("q2");
            if (!q2.isEmpty()) c.drawText(q2, M + nW + qW - subP.measureText(q2), y + 26, subP);
            if (cW > 0) {
                String cv = r.optString("c");
                TextPaint cp = cv.startsWith("no") ? paint(9, false, ORANGE) : cP;
                c.drawText(cv, W - M - 4 - cp.measureText(cv), y + 14, cp);
            }
            y += Math.max(h, q2.isEmpty() ? 22 : 32);
            c.drawLine(M, y, W - M, y, ln);
            y += 3;
        }
        // Total
        ensure(24);
        TextPaint tb = paint(11.5f, true, Color.BLACK);
        c.drawText("Total", M + 4, y + 15, tb);
        String tq = d.optString("totalQ");
        c.drawText(tq, M + nW + qW - tb.measureText(tq), y + 15, tb);
        if (cW > 0) {
            String tc = d.optString("totalC");
            c.drawText(tc, W - M - 4 - tb.measureText(tc), y + 15, tb);
        }
        y += 26;

        // Packet cost table
        JSONArray packs = d.optJSONArray("packs");
        if (showCost && packs != null && packs.length() > 0) {
            ensure(40 + 24 * packs.length());
            y += 12;
            c.drawText("PACKET COST", M, y + 10, paint(12, true, GREEN));
            y += 20;
            float[] colR = {M + 150, M + 290, M + 400, W - M - 4};
            String[] hd = {"Pack", "Product", "Packing", "Total"};
            c.drawText(hd[0], M + 4, y + 10, th);
            for (int k = 1; k < 4; k++) c.drawText(hd[k], colR[k] - th.measureText(hd[k]), y + 10, th);
            y += 15;
            c.drawLine(M, y, W - M, y, ln);
            TextPaint tot = paint(11.5f, true, ORANGE);
            for (int i = 0; i < packs.length(); i++) {
                JSONObject p = packs.getJSONObject(i);
                c.drawText(p.optString("s"), M + 4, y + 16, paint(11, true, Color.BLACK));
                String[] v = {"", p.optString("p"), p.optString("k"), p.optString("t")};
                for (int k = 1; k < 3; k++) c.drawText(v[k], colR[k] - cP.measureText(v[k]), y + 16, cP);
                c.drawText(v[3], colR[3] - tot.measureText(v[3]), y + 16, tot);
                y += 24;
                c.drawLine(M, y, W - M, y, ln);
            }
            y += 4;
        }

        section("PROCEDURE", d.optString("procedure"));
        section("NOTES", d.optString("notes"));
        finishPage();
    }
}
