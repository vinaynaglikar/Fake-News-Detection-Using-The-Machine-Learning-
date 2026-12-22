package com.fake_news_detection.ui;

import javax.swing.Icon;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Component;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Line2D;
import java.awt.geom.Path2D;
import java.awt.geom.Rectangle2D;

/**
 * Uniform 16px, 1.5px-stroke vector icons replacing emojis and system defaults.
 */
public final class VectorIcons {

    public enum Kind {
        UPLOAD,
        PLUS,
        PLAY,
        CHART,
        SAVE,
        FOLDER,
        FILE_TEXT,
        CLEAR,
        SEARCH
    }

    private VectorIcons() {
    }

    public static Icon of(Kind kind, Color color) {
        return new StrokeIcon(kind, color, 16);
    }

    public static Icon statusDot(Color color) {
        return new DotIcon(color, 8);
    }

    private static final class DotIcon implements Icon {
        private final Color color;
        private final int size;

        DotIcon(Color color, int size) {
            this.color = color;
            this.size = size;
        }

        @Override
        public void paintIcon(Component c, Graphics g, int x, int y) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setColor(color);
            g2.fill(new Ellipse2D.Float(x, y, size, size));
            g2.dispose();
        }

        @Override
        public int getIconWidth() {
            return size;
        }

        @Override
        public int getIconHeight() {
            return size;
        }
    }

    private static final class StrokeIcon implements Icon {
        private final Kind kind;
        private final Color color;
        private final int size;

        StrokeIcon(Kind kind, Color color, int size) {
            this.kind = kind;
            this.color = color;
            this.size = size;
        }

        @Override
        public void paintIcon(Component c, Graphics g, int x, int y) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
            g2.translate(x, y);
            g2.setColor(c.isEnabled() ? color : Theme.TEXT_MUTED);
            g2.setStroke(new BasicStroke(1.5f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));

            switch (kind) {
                case UPLOAD -> {
                    g2.draw(new Line2D.Float(8f, 2f, 8f, 10f));
                    Path2D arrow = new Path2D.Float();
                    arrow.moveTo(4.5f, 5.5f);
                    arrow.lineTo(8f, 2f);
                    arrow.lineTo(11.5f, 5.5f);
                    g2.draw(arrow);
                    Path2D tray = new Path2D.Float();
                    tray.moveTo(2.5f, 10.5f);
                    tray.lineTo(2.5f, 13.5f);
                    tray.lineTo(13.5f, 13.5f);
                    tray.lineTo(13.5f, 10.5f);
                    g2.draw(tray);
                }
                case PLUS -> {
                    g2.draw(new Line2D.Float(8f, 3f, 8f, 13f));
                    g2.draw(new Line2D.Float(3f, 8f, 13f, 8f));
                }
                case PLAY -> {
                    Path2D tri = new Path2D.Float();
                    tri.moveTo(4.5f, 3f);
                    tri.lineTo(12.5f, 8f);
                    tri.lineTo(4.5f, 13f);
                    tri.closePath();
                    g2.draw(tri);
                }
                case CHART -> {
                    g2.draw(new Line2D.Float(3f, 13f, 13f, 13f));
                    g2.draw(new Line2D.Float(4.5f, 13f, 4.5f, 8.5f));
                    g2.draw(new Line2D.Float(8f, 13f, 8f, 4.5f));
                    g2.draw(new Line2D.Float(11.5f, 13f, 11.5f, 6.5f));
                }
                case SAVE -> {
                    Path2D box = new Path2D.Float();
                    box.moveTo(3f, 2.5f);
                    box.lineTo(11f, 2.5f);
                    box.lineTo(13.5f, 5f);
                    box.lineTo(13.5f, 13.5f);
                    box.lineTo(3f, 13.5f);
                    box.closePath();
                    g2.draw(box);
                    g2.draw(new Rectangle2D.Float(5f, 9f, 6f, 4.5f));
                    g2.draw(new Rectangle2D.Float(5.5f, 2.5f, 4.5f, 3.5f));
                }
                case FOLDER -> {
                    Path2D folder = new Path2D.Float();
                    folder.moveTo(2f, 4f);
                    folder.lineTo(6.5f, 4f);
                    folder.lineTo(8f, 5.5f);
                    folder.lineTo(14f, 5.5f);
                    folder.lineTo(14f, 13f);
                    folder.lineTo(2f, 13f);
                    folder.closePath();
                    g2.draw(folder);
                }
                case FILE_TEXT -> {
                    Path2D doc = new Path2D.Float();
                    doc.moveTo(3.5f, 2f);
                    doc.lineTo(10f, 2f);
                    doc.lineTo(12.5f, 4.5f);
                    doc.lineTo(12.5f, 14f);
                    doc.lineTo(3.5f, 14f);
                    doc.closePath();
                    g2.draw(doc);
                    g2.draw(new Line2D.Float(5.5f, 7f, 10.5f, 7f));
                    g2.draw(new Line2D.Float(5.5f, 9.5f, 10.5f, 9.5f));
                    g2.draw(new Line2D.Float(5.5f, 12f, 8.5f, 12f));
                }
                case CLEAR -> {
                    g2.draw(new Line2D.Float(4f, 4f, 12f, 12f));
                    g2.draw(new Line2D.Float(12f, 4f, 4f, 12f));
                }
                case SEARCH -> {
                    g2.draw(new Ellipse2D.Float(2.5f, 2.5f, 8.5f, 8.5f));
                    g2.draw(new Line2D.Float(9.8f, 9.8f, 13.5f, 13.5f));
                }
            }
            g2.dispose();
        }

        @Override
        public int getIconWidth() {
            return size;
        }

        @Override
        public int getIconHeight() {
            return size;
        }
    }
}
