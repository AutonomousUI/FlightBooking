package com.example.demo;

import org.springframework.stereotype.Service;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

@Service
public class TicketPdfService {

    // ── Colours ──────────────────────────────────────────────────────────────
    private static final float[] WHITE      = {1f,    1f,    1f   };
    private static final float[] BLACK      = {0f,    0f,    0f   };
    private static final float[] BRAND_DARK = {0.059f,0.110f,0.251f};
    private static final float[] LIGHT_BLUE = {0.878f,0.929f,0.996f};
    private static final float[] LGRAY      = {0.933f,0.933f,0.933f};
    private static final float[] MGRAY      = {0.459f,0.459f,0.459f};
    private static final float[] DGRAY      = {0.200f,0.200f,0.200f};
    private static final float[] RULE_GRAY  = {0.800f,0.800f,0.800f};
    private static final float[] ORANGE     = {1.000f,0.400f,0.000f};
    private static final float[] BLUE_LINE  = {0.059f,0.451f,0.902f};
    private static final float[] RED_BG     = {0.996f,0.937f,0.937f};
    private static final float[] RED_FG     = {0.741f,0.122f,0.122f};
    private static final float[] GREEN_BG   = {0.937f,0.996f,0.953f};
    private static final float[] GREEN_FG   = {0.122f,0.541f,0.259f};
    private static final float[] ITEM_BLUE  = {0.4f,  0.7f,  1.0f };

    // ── A4 portrait 595 x 842 pt ─────────────────────────────────────────────
    private static final float PW = 595f;
    private static final float PH = 842f;

    // ── Layout constants ─────────────────────────────────────────────────────
    private static final float MARGIN   = 28f;
    private static final float BP_TOP   = PH - 50f;
    private static final float BP_BOT   = PH - 330f;
    private static final float BP_H     = BP_TOP - BP_BOT;
    private static final float STUB_X   = PW - 162f;
    private static final float HDR_H    = 46f;

    public byte[] generate(Booking booking, SpecialDeal flight, User user, String seatNumber) throws IOException {

        String depCity      = flight.getDepartureCity();
        String arrCity      = flight.getArrivalCity();
        String arr3         = abbrev(arrCity);
        String date         = flight.getFlightTime().format(DateTimeFormatter.ofPattern("dd MMM yyyy"));
        String boardTime    = flight.getFlightTime().format(DateTimeFormatter.ofPattern("HH:mm")) + " Hrs";
        String depTime      = flight.getFlightTime().plusMinutes(30).format(DateTimeFormatter.ofPattern("HH:mm")) + " Hrs";
        String fltNum       = "BMF-" + String.format("%04d", flight.getId());
        String pnr          = pnrCode(booking.getId());
        String pax          = user.getUsername().toUpperCase() + " MR";
        String fare         = "Rs." + String.format("%.0f", booking.getFinalPrice() / booking.getSeatsBooked());
        String disc         = "NONE".equals(booking.getAppliedDiscountCode()) ? "-" : booking.getAppliedDiscountCode();
        String seqNum       = String.format("%04d", booking.getId());

        StringBuilder cs = new StringBuilder();

        // White page
        fillRect(cs, 0, 0, PW, PH, WHITE);

        // ── Boarding pass outer border ────────────────────────────────────────
        strokeRect(cs, MARGIN, BP_BOT, PW - MARGIN * 2, BP_H, RULE_GRAY, 0.6f);

        // ── Header band ───────────────────────────────────────────────────────
        float hdrY = BP_TOP - HDR_H;
        fillRect(cs, MARGIN, hdrY, PW - MARGIN * 2, HDR_H, BRAND_DARK);

        // plane icon + brand
        cs.append(setFill(ORANGE));
        cs.append(text("Helvetica-Bold", 12f, MARGIN + 10f, hdrY + HDR_H - 15f, "✈"));
        cs.append(setFill(WHITE));
        cs.append(text("Helvetica-Bold", 15f, MARGIN + 26f, hdrY + HDR_H - 15f, "BookMyFlight"));

        // "Boarding Pass (Web Check-in)" right of header (left panel)
        String bpLbl = "Boarding Pass (Web Check-in)";
        float bpW = strW(bpLbl, 8f, false);
        cs.append(setFill(LIGHT_BLUE));
        cs.append(text("Helvetica", 8f, STUB_X - bpW - 12f, hdrY + HDR_H - 15f, bpLbl));

        // Thin accent line below header
        fillRect(cs, MARGIN, hdrY - 2f, PW - MARGIN * 2, 2.5f, BLUE_LINE);

        // ── Main body ─────────────────────────────────────────────────────────
        float bodyTop = hdrY - 8f;

        // ── Passenger name (left) ─────────────────────────────────────────────
        cs.append(setFill(BLACK));
        cs.append(text("Helvetica-Bold", 12.5f, MARGIN + 10f, bodyTop - 16f, pax));
        cs.append(setFill(MGRAY));
        cs.append(text("Helvetica", 6.5f, MARGIN + 10f, bodyTop - 27f, "PASSENGER NAME"));

        // ── Route right-aligned (right of main panel) ─────────────────────────
        float routeY  = bodyTop - 15f;
        float depW    = strW(depCity, 9.5f, false);
        float toW     = strW("  To  ", 9.5f, false);
        float arrW    = strW(arrCity, 13f, true);
        float routeX  = STUB_X - 12f - depW - toW - arrW;
        cs.append(setFill(BLACK));
        cs.append(text("Helvetica", 9.5f, routeX, routeY, depCity + "  To  "));
        cs.append(text("Helvetica-Bold", 13f, routeX + depW + toW, routeY, arrCity));

        // ── Divider 1 ─────────────────────────────────────────────────────────
        float div1Y = bodyTop - 38f;
        fillRect(cs, MARGIN + 8f, div1Y, STUB_X - MARGIN - 18f, 0.6f, LGRAY);

        // ── Info row 1: Flight | Gate | Boarding Time | Boarding Zone | Seat ───
        float r1Y   = div1Y - 42f;
        float[] c1  = {MARGIN+10f, MARGIN+88f, MARGIN+165f, MARGIN+260f, MARGIN+370f};
        String[] l1 = {"Flight",  "Gate", "Boarding Time", "Boarding Zone", "Seat"};
        String[] v1 = {fltNum,    "-",    boardTime,        "Zone 1",        seatNumber};

        for (int i = 0; i < l1.length; i++) {
            float cw = (i < l1.length - 1) ? (c1[i+1] - c1[i] - 2f) : 80f;
            strokeRect(cs, c1[i] - 3f, r1Y - 7f, cw, 38f, RULE_GRAY, 0.35f);
            cs.append(setFill(MGRAY));
            cs.append(text("Helvetica", 6.5f, c1[i], r1Y + 25f, l1[i]));
            cs.append(setFill(BLACK));
            float vs = (i == 4) ? 17f : (i == 0 ? 11f : 12f);
            cs.append(text("Helvetica-Bold", vs, c1[i], r1Y + 7f, v1[i]));
        }

        // ── Divider 2 ─────────────────────────────────────────────────────────
        float div2Y = r1Y - 18f;
        fillRect(cs, MARGIN + 8f, div2Y, STUB_X - MARGIN - 18f, 0.6f, LGRAY);

        // ── Info row 2: Date | Departure | PNR | Discount | Fare/Seat ─────────
        float r2Y   = div2Y - 30f;
        float[] c2  = {MARGIN+10f, MARGIN+100f, MARGIN+200f, MARGIN+316f, MARGIN+408f};
        String[] l2 = {"Date",  "Departure", "PNR",   "Discount", "Fare/Seat"};
        String[] v2 = {date,    depTime,      pnr,     disc,       fare};

        for (int i = 0; i < l2.length; i++) {
            cs.append(setFill(MGRAY));
            cs.append(text("Helvetica", 6.5f, c2[i], r2Y + 13f, l2[i]));
            cs.append(setFill(DGRAY));
            cs.append(text("Helvetica-Bold", 8.5f, c2[i], r2Y, v2[i]));
        }

        // ── Barcode + notice (bottom of main panel) ───────────────────────────
        float bcY = BP_BOT + 18f;
        drawBarcodeBox(cs, MARGIN + 10f, bcY, 108f, 54f);

        cs.append(setFill(MGRAY));
        cs.append(text("Helvetica", 5.5f, MARGIN + 10f, bcY - 8f,  "Seq  " + seqNum));
        cs.append(text("Helvetica", 5.5f, MARGIN + 10f, bcY - 17f, "Departure  " + depTime));

        cs.append(text("Helvetica", 6f, MARGIN + 128f, BP_BOT + 40f,
                "Gate is subject to change and will close 25 minutes prior to departure."));
        cs.append(text("Helvetica", 6f, MARGIN + 128f, BP_BOT + 29f,
                "Please be at the boarding gate at least 30 minutes before departure."));

        // ── Dashed tear line ──────────────────────────────────────────────────
        cs.append("0.60 0.60 0.60 RG\n[4 3] 0 d\n0.7 w\n");
        cs.append(String.format("%.2f %.2f m\n%.2f %.2f l\nS\n[] 0 d\n",
                STUB_X, BP_BOT + 4f, STUB_X, hdrY - 2f));
        // scissors marker
        cs.append(setFill(RULE_GRAY));
        float scY = (BP_BOT + hdrY) / 2f;
        cs.append(text("Helvetica-Bold", 8f, STUB_X - 5f, scY + 3f, "><"));

        // ── STUB ─────────────────────────────────────────────────────────────
        float sX = STUB_X + 9f;
        float sW = PW - MARGIN - STUB_X - 9f;

        // Stub header (same dark band)
        fillRect(cs, STUB_X, hdrY, PW - MARGIN - STUB_X, HDR_H, BRAND_DARK);
        cs.append(setFill(LIGHT_BLUE));
        cs.append(text("Helvetica-Bold", 7.5f, sX, hdrY + HDR_H - 14f, "BOARDING"));
        cs.append(text("Helvetica-Bold", 7.5f, sX, hdrY + HDR_H - 24f, "PASS"));

        // Stub body background tint
        fillRect(cs, STUB_X, BP_BOT, PW - MARGIN - STUB_X, hdrY - BP_BOT, new float[]{0.975f,0.980f,0.995f});

        // Stub: passenger name
        cs.append(setFill(BLACK));
        cs.append(text("Helvetica-Bold", 8f, sX, bodyTop - 14f, pax));

        // Stub: route
        cs.append(setFill(DGRAY));
        cs.append(text("Helvetica", 7f, sX, bodyTop - 26f, depCity + " To"));
        cs.append(setFill(BLUE_LINE));
        cs.append(text("Helvetica-Bold", 9f, sX, bodyTop - 37f, arr3));

        // Stub: thin divider
        fillRect(cs, sX - 3f, bodyTop - 47f, sW + 3f, 0.5f, RULE_GRAY);

        // Stub: fields
        String[][] stubRows = {
                {"Flight",   fltNum},
                {"Date",     date},
                {"PNR",      pnr},
                {"Services", disc.equals("-") ? "STD" : disc},
        };
        float sfY = bodyTop - 61f;
        for (String[] row : stubRows) {
            cs.append(setFill(MGRAY));
            cs.append(text("Helvetica", 6f, sX, sfY, row[0]));
            cs.append(setFill(DGRAY));
            cs.append(text("Helvetica-Bold", 7.5f, sX + 42f, sfY, row[1]));
            sfY -= 15f;
        }

        // Stub: big SEAT
        cs.append(setFill(MGRAY));
        cs.append(text("Helvetica", 6.5f, sX, sfY - 4f, "Seat"));
        cs.append(setFill(BLACK));
        float snSz = 26f;
        float snW  = strW(seatNumber, snSz, true);
        cs.append(text("Helvetica-Bold", snSz, sX + (sW - snW) / 2f, sfY - 32f, seatNumber));
        cs.append(setFill(MGRAY));
        cs.append(text("Helvetica", 6f, sX, sfY - 44f, "Seq  " + seqNum));

        // Stub: barcode
        drawBarcodeBox(cs, sX, BP_BOT + 16f, sW - 4f, 42f);

        // ════════════════════════════════════════════════════════════════════
        //  BELOW BOARDING PASS
        // ════════════════════════════════════════════════════════════════════

        float noticeY = BP_BOT - 18f;
        cs.append(setFill(MGRAY));
        cs.append(text("Helvetica", 6.5f, MARGIN, noticeY,
                "\"SEE IT, SAY IT, SECURE IT\" - Aviation Security Culture Week."));

        // ── Dangerous Goods section ───────────────────────────────────────────
        float dgTop = noticeY - 20f;
        cs.append(setFill(BLACK));
        cs.append(text("Helvetica-Bold", 9f, MARGIN, dgTop, "Dangerous Goods and Restricted Articles"));
        fillRect(cs, MARGIN, dgTop - 4f, PW - MARGIN * 2, 0.8f, BLACK);

        float dgBodyY = dgTop - 17f;
        cs.append(setFill(DGRAY));
        cs.append(text("Helvetica", 7.2f, MARGIN, dgBodyY,
                "If you have any dangerous goods or restricted articles please declare them, carrying these objects may be an"));
        cs.append(text("Helvetica", 7.2f, MARGIN, dgBodyY - 11f,
                "offence & may result in prosecution."));

        // ── Tile row ──────────────────────────────────────────────────────────
        float tileY   = dgBodyY - 30f;    // top-left y of tile row
        float tileH   = 72f;
        float tileBot = tileY - tileH;

        // "Not allowed!" pill (left)
        float pillW = 72f;
        fillRect(cs, MARGIN, tileBot, pillW, tileH, RED_BG);
        strokeRect(cs, MARGIN, tileBot, pillW, tileH, RED_FG, 0.8f);
        // X circle
        float cx = MARGIN + pillW / 2f;
        float cy = tileBot + tileH - 20f;
        fillRect(cs, cx - 9f, cy - 9f, 18f, 18f, RED_FG);
        cs.append(setFill(WHITE));
        cs.append(text("Helvetica-Bold", 10f, cx - 4.5f, cy - 5f, "X"));
        cs.append(setFill(RED_FG));
        cs.append(text("Helvetica-Bold", 7.5f, MARGIN + 4f, tileBot + 10f, "Not allowed!"));

        // Description text
        float descX = MARGIN + pillW + 8f;
        cs.append(setFill(DGRAY));
        cs.append(text("Helvetica", 6.5f, descX, tileBot + tileH - 10f, "These items are Dangerous Goods and are not"));
        cs.append(text("Helvetica", 6.5f, descX, tileBot + tileH - 20f, "permitted to be carried as hand baggage"));
        cs.append(text("Helvetica", 6.5f, descX, tileBot + tileH - 30f, "or check in baggage."));

        // ── Bad-item tiles ────────────────────────────────────────────────────
        String[] badItems = {"Lighters,\nMatches", "Flammable\nLiquids", "Toxic", "Corrosives",
                "Pepper\nSpray", "Flammable\nGas", "E-Cigarette",
                "Infectious\nSubstances", "Radioactive\nMaterials", "Explosives"};

        float iW    = 34f;
        float iGap  = 3f;
        float iH    = tileH - 6f;
        float iStartX = descX + 115f;

        for (int i = 0; i < badItems.length; i++) {
            float ix = iStartX + i * (iW + iGap);
            if (ix + iW > PW - MARGIN - 85f) break;
            // tile bg
            fillRect(cs, ix, tileBot + 3f, iW, iH, LGRAY);
            // red X badge top-right
            fillRect(cs, ix + iW - 10f, tileBot + 3f + iH - 11f, 11f, 11f, RED_FG);
            cs.append(setFill(WHITE));
            cs.append(text("Helvetica-Bold", 5.5f, ix + iW - 8.5f, tileBot + 3f + iH - 6f, "X"));
            // icon placeholder
            fillRect(cs, ix + 5f, tileBot + 3f + 12f, iW - 10f, iH - 28f, MGRAY);
            // label
            String[] lines = badItems[i].split("\n");
            cs.append(setFill(DGRAY));
            for (int li = 0; li < lines.length; li++) {
                float lw = strW(lines[li], 4.8f, false);
                cs.append(text("Helvetica", 4.8f, ix + (iW - lw) / 2f,
                        tileBot - 4f - li * 7f, lines[li]));
            }
        }

        // ── Allowed in hand baggage (green, right) ────────────────────────────
        float gX = PW - MARGIN - 82f;
        fillRect(cs, gX, tileBot, 82f, tileH, GREEN_BG);
        strokeRect(cs, gX, tileBot, 82f, tileH, GREEN_FG, 0.8f);
        cs.append(setFill(GREEN_FG));
        cs.append(text("Helvetica-Bold", 6f, gX + 4f, tileBot + tileH - 10f, "Items allowed only in"));
        cs.append(text("Helvetica-Bold", 6f, gX + 4f, tileBot + tileH - 20f, "the hand baggage"));
        // check badge
        float chX = gX + 82f - 16f;
        float chY = tileBot + tileH - 20f;
        fillRect(cs, chX, chY, 14f, 14f, GREEN_FG);
        cs.append(setFill(WHITE));
        cs.append(text("Helvetica-Bold", 8f, chX + 2f, chY + 3f, "v"));

        // Two good-item tiles
        String[] goodItems = {"Power\nBanks", "Lithium\nBatteries"};
        for (int i = 0; i < goodItems.length; i++) {
            float ix = gX + 4f + i * (iW + 3f);
            float iy = tileBot + 6f;
            fillRect(cs, ix, iy, iW - 2f, iH - 24f, WHITE);
            fillRect(cs, ix + 4f, iy + 4f, iW - 10f, iH - 36f, ITEM_BLUE);
            // green check badge
            fillRect(cs, ix + iW - 12f, iy + iH - 32f, 10f, 10f, GREEN_FG);
            cs.append(setFill(WHITE));
            cs.append(text("Helvetica-Bold", 5f, ix + iW - 10.5f, iy + iH - 27f, "v"));
            // label
            String[] lines = goodItems[i].split("\n");
            cs.append(setFill(DGRAY));
            for (int li = 0; li < lines.length; li++) {
                float lw = strW(lines[li], 4.8f, false);
                cs.append(text("Helvetica", 4.8f, ix + (iW - lw) / 2f - 1f,
                        tileBot - 4f - li * 7f, lines[li]));
            }
        }

        // ════════════════════════════════════════════════════════════════════
        //  ASSEMBLE PDF
        // ════════════════════════════════════════════════════════════════════
        String contentStream = cs.toString();
        List<Integer> offsets = new ArrayList<>();
        ByteArrayOutputStream out = new ByteArrayOutputStream();

        write(out, "%PDF-1.4\n");

        offsets.add(out.size());
        write(out, "1 0 obj\n<< /Type /Catalog /Pages 2 0 R >>\nendobj\n");

        offsets.add(out.size());
        write(out, "2 0 obj\n<< /Type /Pages /Kids [3 0 R] /Count 1 >>\nendobj\n");

        offsets.add(out.size());
        write(out, "3 0 obj\n<< /Type /Page /Parent 2 0 R\n"
                + "/MediaBox [0 0 " + (int) PW + " " + (int) PH + "]\n"
                + "/Contents 4 0 R\n"
                + "/Resources << /Font << /F1 5 0 R /F2 6 0 R >> >>\n"
                + ">>\nendobj\n");

        byte[] csBytes = contentStream.getBytes(StandardCharsets.ISO_8859_1);
        offsets.add(out.size());
        write(out, "4 0 obj\n<< /Length " + csBytes.length + " >>\nstream\n");
        out.write(csBytes);
        write(out, "\nendstream\nendobj\n");

        offsets.add(out.size());
        write(out, "5 0 obj\n<< /Type /Font /Subtype /Type1 /BaseFont /Helvetica-Bold "
                + "/Encoding /WinAnsiEncoding >>\nendobj\n");

        offsets.add(out.size());
        write(out, "6 0 obj\n<< /Type /Font /Subtype /Type1 /BaseFont /Helvetica "
                + "/Encoding /WinAnsiEncoding >>\nendobj\n");

        int xrefOffset = out.size();
        write(out, "xref\n0 " + (offsets.size() + 1) + "\n");
        write(out, "0000000000 65535 f \n");
        for (int o : offsets) write(out, String.format("%010d 00000 n \n", o));
        write(out, "trailer\n<< /Size " + (offsets.size() + 1) + " /Root 1 0 R >>\n");
        write(out, "startxref\n" + xrefOffset + "\n%%EOF\n");

        return out.toByteArray();
    }

    // ── Helpers ──────────────────────────────────────────────────────────────

    private String abbrev(String city) {
        return city.length() >= 3 ? city.substring(0, 3).toUpperCase() : city.toUpperCase();
    }

    private String pnrCode(Long id) {
        String chars = "ABCDEFGHJKLMNPQRSTUVWXYZ0123456789";
        StringBuilder sb = new StringBuilder();
        long n = id + 100000L;
        while (sb.length() < 6) { sb.append(chars.charAt((int)(n % chars.length()))); n /= chars.length(); }
        return sb.toString();
    }

    private void drawBarcodeBox(StringBuilder cs, float x, float y, float w, float h) {
        fillRect(cs, x, y, w, h, new float[]{0.97f, 0.97f, 0.97f});
        strokeRect(cs, x, y, w, h, LGRAY, 0.4f);
        int[] ws = {3,1,4,1,2,1,1,3,2,1,2,4,1,2,1,3,2,1,3,1,2,1,4,1,2,3,1,2,1,3};
        float sx = x + 5f;
        boolean dark = true;
        for (int bw : ws) {
            if (sx + bw > x + w - 5f) break;
            fillRect(cs, sx, y + 5f, bw, h - 10f, dark ? BLACK : WHITE);
            sx += bw + 0.5f;
            dark = !dark;
        }
    }

    private String text(String font, float size, float x, float y, String str) {
        String fRef = font.contains("Bold") ? "/F1" : "/F2";
        String safe = str.replace("\\","\\\\").replace("(","\\(").replace(")","\\)");
        return "BT " + fRef + " " + size + " Tf "
                + String.format("%.2f %.2f", x, y) + " Td (" + safe + ") Tj ET\n";
    }

    private String setFill(float[] rgb) {
        return String.format("%.3f %.3f %.3f rg\n", rgb[0], rgb[1], rgb[2]);
    }

    private void fillRect(StringBuilder cs, float x, float y, float w, float h, float[] rgb) {
        cs.append(setFill(rgb));
        cs.append(String.format("%.2f %.2f %.2f %.2f re f\n", x, y, w, h));
    }

    private void strokeRect(StringBuilder cs, float x, float y, float w, float h, float[] rgb, float lw) {
        cs.append(String.format("%.3f %.3f %.3f RG\n", rgb[0], rgb[1], rgb[2]));
        cs.append(String.format("%.1f w\n", lw));
        cs.append(String.format("%.2f %.2f %.2f %.2f re S\n", x, y, w, h));
    }

    private float strW(String s, float size, boolean bold) {
        return s.length() * size * (bold ? 0.52f : 0.48f);
    }

    private void write(ByteArrayOutputStream out, String s) throws IOException {
        out.write(s.getBytes(StandardCharsets.ISO_8859_1));
    }
}