package app.keylab.builds.adapter.out.sharecard;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.font.TextAttribute;
import java.awt.geom.Rectangle2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import javax.imageio.ImageIO;

import app.keylab.builds.domain.ShareCard;
import app.keylab.builds.domain.ShareCardPainter;

import org.springframework.stereotype.Component;

/**
 * {@link ShareCardPainter} with Java2D: BuildCard.dc.html's share variant at
 * its design size (296 by 385) drawn {@value #SCALE} times larger. Archivo
 * and Space Mono are not on the server, so the JVM's sans-serif and
 * monospaced fonts stand in for them; sizes, weights and spacing follow the
 * design. The keyboard is Keyboard.dc.html's 65% board in the build's
 * colours, without legends (they would be under 3 px at this size).
 */
@Component
class Java2dShareCardPainter implements ShareCardPainter {

    static final int WIDTH = 296;
    static final int HEIGHT = 385;
    static final int SCALE = 2;

    private static final Color INK = Color.BLACK;
    private static final Color CARD = hex("#FFD24D");
    private static final Color PAPER = hex("#FFFDF5");
    private static final Color SKY = hex("#99D6FF");
    private static final Color WHITE = Color.WHITE;

    private static final int PAD = 3 + 18;
    private static final int INNER = WIDTH - 2 * PAD;
    /** The design's 14 px gaps, 12 here so the foot keeps clear of the tiles with a two-line name. */
    private static final int GAP = 12;
    private static final String SANS = Font.SANS_SERIF;
    private static final String MONO = Font.MONOSPACED;

    /** Keyboard.tsx ROWS: label, then |width in units. */
    private static final String[] ROWS = {
        "Esc 1 2 3 4 5 6 7 8 9 0 - = Back|2 Del",
        "Tab|1.5 Q W E R T Y U I O P [ ] \\|1.5 PgUp",
        "Caps|1.75 A S D F G H J K L ; ' Enter|2.25 PgDn",
        "Shift|2.25 Z X C V B N M , . / Shift|1.75 ↑ End",
        "Ctrl|1.25 Win|1.25 Alt|1.25 Space|6.25 Alt Fn Ctrl ← ↓ →",
    };

    @Override
    public byte[] png(ShareCard card) {
        BufferedImage image = new BufferedImage(WIDTH * SCALE, HEIGHT * SCALE, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = image.createGraphics();
        try {
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            g.setRenderingHint(RenderingHints.KEY_FRACTIONALMETRICS, RenderingHints.VALUE_FRACTIONALMETRICS_ON);
            g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
            g.scale(SCALE, SCALE);
            paint(g, card);
        }
        finally {
            g.dispose();
        }
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        try {
            ImageIO.write(image, "png", out);
        }
        catch (IOException ex) {
            throw new UncheckedIOException(ex);
        }
        return out.toByteArray();
    }

    private void paint(Graphics2D g, ShareCard card) {
        // The card: yellow with a 3 px black border.
        fill(g, CARD, 0, 0, WIDTH, HEIGHT);
        box(g, 0, 0, WIDTH, HEIGHT, 3);

        // Row 1: the K logo, "KeyLab", and the layout chip.
        int y = PAD;
        fill(g, PAPER, PAD, y, 26, 26);
        box(g, PAD, y, 26, 26, 2.5f);
        Font logo = font(SANS, 13, 0);
        centered(g, "K", logo, PAD, y, 26, 26, INK);
        Font brand = font(SANS, 15, -0.02f);
        text(g, "KeyLab", brand, PAD + 26 + 8, y + 13 + ascentHalf(g, brand), INK);
        Font chipFont = font(MONO, 11, 0);
        String chip = card.layoutLabel().isEmpty() ? "Build" : card.layoutLabel() + " build";
        int chipW = (int) Math.ceil(width(g, chip, chipFont)) + 12 + 4;
        int chipH = 19;
        int chipX = WIDTH - PAD - chipW;
        int chipY = y + (26 - chipH) / 2;
        fill(g, PAPER, chipX, chipY, chipW, chipH);
        box(g, chipX, chipY, chipW, chipH, 2);
        centered(g, chip, chipFont, chipX, chipY, chipW, chipH, INK);
        y += 26 + GAP;

        // The name: 34 px, uppercase, on at most two lines.
        y = name(g, card.name().toUpperCase(Locale.ROOT), y) + GAP;

        // The keyboard on the sky box.
        int kbW = WIDTH - 36 - 6 - 30;
        double u = kbW / 16.8;
        int kbH = (int) Math.round(u * 5.8);
        int skyH = 3 + 10 + kbH + 6 + 3;
        fill(g, SKY, PAD, y, INNER, skyH);
        box(g, PAD, y, INNER, skyH, 3);
        keyboard(g, card, PAD + (INNER - kbW) / 2.0, y + 3 + 10, kbW, u);
        y += skyH + GAP;

        // Four tiles, two by two.
        int tileW = (INNER - 8) / 2;
        int tileH = 42;
        tile(g, "Switch", card.switchName(), card.stemHex(), PAD, y, tileW, tileH);
        tile(g, "Keycaps", card.keycaps(), null, PAD + tileW + 8, y, tileW, tileH);
        tile(g, "Mods", card.mods(), null, PAD, y + tileH + 8, tileW, tileH);
        tile(g, "Case", card.caseLine(), null, PAD + tileW + 8, y + tileH + 8, tileW, tileH);

        // The foot, on the bottom edge: the link line and the black chip.
        Font foot = font(MONO, 11, 0);
        int footH = 15;
        int footY = HEIGHT - PAD - footH;
        String stamp = "BUILT IN KEYLAB";
        int stampW = (int) Math.ceil(width(g, stamp, foot)) + 12;
        fill(g, INK, WIDTH - PAD - stampW, footY, stampW, footH);
        centered(g, stamp, foot, WIDTH - PAD - stampW, footY, stampW, footH, CARD);
        String hear = fit(g, "Tap to hear it", foot, INNER - stampW - 8);
        text(g, hear, foot, PAD, footY + footH / 2f + ascentHalf(g, foot), INK);
    }

    /** Draws the name from {@code top}; returns where it ends. Shrinks a name that does not fit two lines. */
    private int name(Graphics2D g, String name, int top) {
        for (int size = 34; size >= 20; size -= 2) {
            Font f = font(SANS, size, -0.05f);
            List<String> lines = wrap(g, name, f, INNER);
            if (lines.size() <= 2 || size == 20) {
                if (lines.size() > 2 || lines.stream().anyMatch((l) -> width(g, l, f) > INNER)) {
                    List<String> words = lines.stream().filter((l) -> !l.isEmpty()).toList();
                    lines = words.size() == 1 ? List.of(fit(g, words.get(0), f, INNER))
                            : List.of(fit(g, words.get(0), f, INNER),
                                    fit(g, String.join(" ", words.subList(1, words.size())), f, INNER));
                }
                float lineH = size * 32f / 34f;
                FontMetrics m = g.getFontMetrics(f);
                float baseline = top + (lineH + m.getAscent() - m.getDescent()) / 2f;
                for (String line : lines) {
                    text(g, line, f, PAD, baseline, INK);
                    baseline += lineH;
                }
                return Math.round(top + lineH * lines.size());
            }
        }
        return top;
    }

    private void tile(Graphics2D g, String label, String value, String stemHex, int x, int y, int w, int h) {
        fill(g, WHITE, x, y, w, h);
        box(g, x, y, w, h, 2.5f);
        Font dt = font(SANS, 10, 0.08f);
        text(g, label.toUpperCase(Locale.ROOT), dt, x + 2.5f + 8, y + 2.5f + 5 + 9, INK);
        Font dd = font(SANS, 13, 0);
        float textX = x + 2.5f + 8;
        float baseline = y + h - 2.5f - 5 - 4;
        if (stemHex != null) {
            float sy = baseline - 9.5f;
            fill(g, hex(stemHex), textX, sy, 10, 10);
            box(g, textX, sy, 10, 10, 2);
            textX += 16;
        }
        text(g, fit(g, value, dd, x + w - 2.5f - 8 - textX), dd, textX, baseline, INK);
    }

    /** The 65% board: case, plate, then each key's side and top, Cherry insets. */
    private void keyboard(Graphics2D g, ShareCard card, double x, double y, double w, double u) {
        double pad = u * 0.4;
        double caseH = u * 5 + 2 * pad;
        double shadow = u * 0.22;
        fill(g, INK, x + shadow, y + shadow, w - shadow, caseH);
        fill(g, hex(card.caseHex()), x, y, w - shadow, caseH);
        box(g, x, y, w - shadow, caseH, (float) Math.max(2, u * 0.085));
        double keysX = x + (w - shadow - u * 16) / 2;
        double keysY = y + pad;
        fill(g, shade(hex(card.plateHex()), -0.55), keysX, keysY, u * 16, u * 5);

        Map<String, Color> tops = Map.of("alpha", hex(card.alphaHex()), "mod", hex(card.modHex()), "accent",
                hex(card.accentHex()));
        double gap = u * 0.06;
        for (int row = 0; row < ROWS.length; row++) {
            double kx = 0;
            for (String token : ROWS[row].split(" ")) {
                String[] parts = token.split("\\|");
                String label = parts[0];
                double kw = parts.length > 1 ? Double.parseDouble(parts[1]) : 1;
                Color top = tops.get(group(label));
                double left = keysX + kx * u + gap;
                double topY = keysY + row * u + gap;
                double width = kw * u - 2 * gap;
                double height = u - 2 * gap;
                fill(g, shade(top, -0.18), left, topY, width, height);
                g.setColor(INK);
                g.setStroke(new BasicStroke((float) Math.max(0.6, u * 0.05)));
                g.draw(new Rectangle2D.Double(left, topY, width, height));
                fill(g, top, left + u * 0.12, topY + u * 0.09, width - 2 * u * 0.12, height - u * 0.09 - u * 0.21);
                kx += kw;
            }
        }
    }

    /** Keyboard.tsx: Esc and Enter are accents, single characters alphas, the rest mods. */
    private static String group(String label) {
        if (label.equals("Esc") || label.equals("Enter")) {
            return "accent";
        }
        return label.length() == 1 && !"←→↑↓".contains(label) ? "alpha" : "mod";
    }

    private static List<String> wrap(Graphics2D g, String text, Font f, double max) {
        List<String> lines = new ArrayList<>();
        StringBuilder line = new StringBuilder();
        for (String word : text.trim().split("\\s+")) {
            String tried = line.isEmpty() ? word : line + " " + word;
            if (width(g, tried, f) <= max || line.isEmpty()) {
                line.setLength(0);
                line.append(tried);
            }
            else {
                lines.add(line.toString());
                line.setLength(0);
                line.append(word);
            }
        }
        if (!line.isEmpty()) {
            lines.add(line.toString());
        }
        // A word wider than the card counts as one line too many, so the name shrinks.
        if (lines.stream().anyMatch((l) -> width(g, l, f) > max)) {
            lines.add("");
        }
        return lines;
    }

    /** The text, cut with an ellipsis when wider than {@code max}. */
    static String fit(Graphics2D g, String text, Font f, double max) {
        if (width(g, text, f) <= max) {
            return text;
        }
        String cut = text;
        while (!cut.isEmpty() && width(g, cut + "…", f) > max) {
            cut = cut.substring(0, cut.length() - 1);
        }
        return cut.stripTrailing() + "…";
    }

    private static Font font(String family, float size, float tracking) {
        return new Font(family, Font.BOLD, 1).deriveFont(Map.of(TextAttribute.SIZE, size, TextAttribute.TRACKING,
                tracking, TextAttribute.WEIGHT, TextAttribute.WEIGHT_ULTRABOLD));
    }

    private static double width(Graphics2D g, String text, Font f) {
        return f.getStringBounds(text, g.getFontRenderContext()).getWidth();
    }

    private static float ascentHalf(Graphics2D g, Font f) {
        FontMetrics m = g.getFontMetrics(f);
        return (m.getAscent() - m.getDescent()) / 2f;
    }

    private static void text(Graphics2D g, String text, Font f, float x, float baseline, Color color) {
        g.setColor(color);
        g.setFont(f);
        g.drawString(text, x, baseline);
    }

    private static void centered(Graphics2D g, String text, Font f, float x, float y, float w, float h, Color color) {
        text(g, text, f, (float) (x + (w - width(g, text, f)) / 2), y + h / 2 + ascentHalf(g, f), color);
    }

    private static void fill(Graphics2D g, Color color, double x, double y, double w, double h) {
        g.setColor(color);
        g.fill(new Rectangle2D.Double(x, y, w, h));
    }

    /** A border drawn inside the box, as CSS draws one. */
    private static void box(Graphics2D g, double x, double y, double w, double h, float stroke) {
        g.setColor(INK);
        g.setStroke(new BasicStroke(stroke));
        g.draw(new Rectangle2D.Double(x + stroke / 2, y + stroke / 2, w - stroke, h - stroke));
    }

    /** keycaps.ts shade: darker towards black for f &lt; 0. */
    static Color shade(Color c, double f) {
        int[] rgb = { c.getRed(), c.getGreen(), c.getBlue() };
        for (int i = 0; i < 3; i++) {
            double v = f < 0 ? rgb[i] * (1 + f) : rgb[i] + (255 - rgb[i]) * f;
            rgb[i] = (int) Math.round(Math.max(0, Math.min(255, v)));
        }
        return new Color(rgb[0], rgb[1], rgb[2]);
    }

    static Color hex(String hex) {
        if (hex == null || !hex.matches("^#[0-9A-Fa-f]{6}$")) {
            return Color.GRAY;
        }
        return new Color(Integer.parseInt(hex.substring(1), 16));
    }
}
