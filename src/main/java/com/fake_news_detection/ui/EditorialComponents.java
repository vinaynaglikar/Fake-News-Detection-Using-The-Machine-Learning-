package com.fake_news_detection.ui;

import javax.swing.BorderFactory;
import javax.swing.Icon;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTextArea;
import javax.swing.border.EmptyBorder;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Insets;
import java.awt.LayoutManager;
import java.awt.RenderingHints;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.RoundRectangle2D;

/**
 * Custom editorial Swing primitives aligned to the warm paper-and-ink tokens.
 */
public final class EditorialComponents {

    private EditorialComponents() {
    }

    public enum ButtonVariant {
        PRIMARY,
        SECONDARY,
        QUIET
    }

    public static class RoundedPanel extends JPanel {
        private final int radius;
        private Color surfaceColor;
        private Color borderColor;

        public RoundedPanel(LayoutManager layout, int radius, Color surfaceColor, Color borderColor) {
            super(layout);
            this.radius = radius;
            this.surfaceColor = surfaceColor;
            this.borderColor = borderColor;
            setOpaque(false);
        }

        public void setSurfaceColor(Color surfaceColor) {
            this.surfaceColor = surfaceColor;
            repaint();
        }

        public void setBorderColor(Color borderColor) {
            this.borderColor = borderColor;
            repaint();
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            int w = getWidth();
            int h = getHeight();
            RoundRectangle2D shape = new RoundRectangle2D.Float(0.5f, 0.5f, w - 1f, h - 1f, radius, radius);
            g2.setColor(surfaceColor);
            g2.fill(shape);
            if (borderColor != null) {
                g2.setColor(borderColor);
                g2.setStroke(new BasicStroke(1f));
                g2.draw(shape);
            }
            g2.dispose();
            super.paintComponent(g);
        }
    }

    public static class EditorialButton extends JButton {
        private final ButtonVariant variant;
        private boolean hovered;
        private boolean pressed;

        public EditorialButton(String text, Icon icon, ButtonVariant variant) {
            super(text, icon);
            this.variant = variant;
            setFont(Theme.FONT_BUTTON);
            setFocusPainted(false);
            setBorderPainted(false);
            setContentAreaFilled(false);
            setOpaque(false);
            setIconTextGap(Theme.SPACE_8);
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            setBorder(new EmptyBorder(Theme.SPACE_8, Theme.SPACE_16, Theme.SPACE_8, Theme.SPACE_16));

            if (variant == ButtonVariant.PRIMARY) {
                setForeground(Color.WHITE);
            } else if (variant == ButtonVariant.SECONDARY) {
                setForeground(Theme.TEXT_PRIMARY);
            } else {
                setForeground(Theme.TEXT_SECONDARY);
            }

            addMouseListener(new MouseAdapter() {
                @Override
                public void mouseEntered(MouseEvent e) {
                    hovered = true;
                    repaint();
                }

                @Override
                public void mouseExited(MouseEvent e) {
                    hovered = false;
                    pressed = false;
                    repaint();
                }

                @Override
                public void mousePressed(MouseEvent e) {
                    pressed = true;
                    repaint();
                }

                @Override
                public void mouseReleased(MouseEvent e) {
                    pressed = false;
                    repaint();
                }
            });
        }

        @Override
        public Dimension getPreferredSize() {
            Dimension d = super.getPreferredSize();
            return new Dimension(d.width, Math.max(36, d.height));
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

            int w = getWidth();
            int h = getHeight();
            int inset = pressed && isEnabled() ? 1 : 0;
            RoundRectangle2D shape = new RoundRectangle2D.Float(
                    0.5f + inset,
                    0.5f + inset,
                    w - 1f - inset * 2f,
                    h - 1f - inset * 2f,
                    Theme.RADIUS_CONTROL,
                    Theme.RADIUS_CONTROL
            );

            Color fill = resolveFill();
            if (fill != null) {
                g2.setColor(fill);
                g2.fill(shape);
            }

            Color border = resolveBorder();
            if (border != null) {
                g2.setColor(border);
                g2.setStroke(new BasicStroke(isFocusOwner() ? 1.5f : 1f));
                g2.draw(shape);
            }

            g2.dispose();
            super.paintComponent(g);
        }

        private Color resolveFill() {
            if (!isEnabled()) {
                return variant == ButtonVariant.QUIET ? null : Theme.BG_RAISED;
            }
            return switch (variant) {
                case PRIMARY -> hovered ? Theme.ACCENT_HOVER : Theme.ACCENT;
                case SECONDARY -> hovered ? Theme.BG_RAISED_HOVER : Theme.BG_RAISED;
                case QUIET -> hovered ? Theme.BG_RAISED : null;
            };
        }

        private Color resolveBorder() {
            if (isFocusOwner()) {
                return Theme.ACCENT;
            }
            return switch (variant) {
                case PRIMARY -> null;
                case SECONDARY -> Theme.HAIRLINE_STRONG;
                case QUIET -> hovered ? Theme.HAIRLINE : null;
            };
        }
    }

    public static class PlaceholderTextArea extends JTextArea {
        private final String placeholder;

        public PlaceholderTextArea(String placeholder) {
            this.placeholder = placeholder;
            setFont(Theme.FONT_BODY);
            setForeground(Theme.TEXT_PRIMARY);
            setBackground(Theme.BG_CARD);
            setCaretColor(Theme.TEXT_PRIMARY);
            setSelectionColor(Theme.ACCENT_SOFT);
            setSelectedTextColor(Theme.TEXT_PRIMARY);
            setLineWrap(true);
            setWrapStyleWord(true);
            setBorder(new EmptyBorder(Theme.SPACE_16, Theme.SPACE_16, Theme.SPACE_16, Theme.SPACE_16));
        }

        @Override
        protected void paintComponent(Graphics g) {
            super.paintComponent(g);
            if (getText().isEmpty() && placeholder != null && !placeholder.isEmpty()) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
                g2.setFont(getFont());
                g2.setColor(Theme.TEXT_MUTED);
                Insets insets = getInsets();
                g2.drawString(placeholder, insets.left, insets.top + g2.getFontMetrics().getAscent());
                g2.dispose();
            }
        }
    }

    public static class ProportionBar extends JComponent {
        private double ratio;
        private Color barColor;

        public ProportionBar(double ratio, Color barColor) {
            this.ratio = Math.max(0.0, Math.min(1.0, ratio));
            this.barColor = barColor;
            setPreferredSize(new Dimension(120, 8));
            setMinimumSize(new Dimension(60, 8));
            setMaximumSize(new Dimension(Integer.MAX_VALUE, 8));
            setOpaque(false);
        }

        public void updateValue(double ratio, Color barColor) {
            this.ratio = Math.max(0.0, Math.min(1.0, ratio));
            this.barColor = barColor;
            repaint();
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            int w = getWidth();
            int h = getHeight();
            g2.setColor(Theme.BG_RAISED);
            g2.fill(new RoundRectangle2D.Float(0, 0, w, h, h, h));
            if (ratio > 0) {
                int fillW = Math.max(h, (int) Math.round(w * ratio));
                g2.setColor(barColor);
                g2.fill(new RoundRectangle2D.Float(0, 0, Math.min(w, fillW), h, h, h));
            }
            g2.dispose();
        }
    }

    public static JPanel createHairline() {
        JPanel line = new JPanel();
        line.setBackground(Theme.HAIRLINE);
        line.setPreferredSize(new Dimension(1, 1));
        line.setMaximumSize(new Dimension(Integer.MAX_VALUE, 1));
        return line;
    }

    public static JPanel createStatTile(String label, String value, String meta) {
        RoundedPanel tile = new RoundedPanel(
                new java.awt.BorderLayout(0, Theme.SPACE_4),
                Theme.RADIUS_CONTROL,
                Theme.BG_PAGE,
                Theme.HAIRLINE
        );
        tile.setBorder(new EmptyBorder(Theme.SPACE_12, Theme.SPACE_16, Theme.SPACE_12, Theme.SPACE_16));

        JLabel labelComp = new JLabel(label);
        labelComp.setFont(Theme.FONT_META);
        labelComp.setForeground(Theme.TEXT_MUTED);

        JLabel valueComp = new JLabel(value);
        valueComp.setFont(Theme.FONT_METRIC);
        valueComp.setForeground(Theme.TEXT_PRIMARY);

        tile.add(labelComp, java.awt.BorderLayout.NORTH);
        tile.add(valueComp, java.awt.BorderLayout.CENTER);
        if (meta != null && !meta.isEmpty()) {
            JLabel metaComp = new JLabel(meta);
            metaComp.setFont(Theme.FONT_META);
            metaComp.setForeground(Theme.TEXT_SECONDARY);
            tile.add(metaComp, java.awt.BorderLayout.SOUTH);
        }
        return tile;
    }

    public static JComponent createSectionHeader(String title, JComponent rightMeta) {
        JPanel header = new JPanel(new java.awt.BorderLayout(Theme.SPACE_12, 0));
        header.setOpaque(false);
        header.setBorder(BorderFactory.createEmptyBorder(0, 0, Theme.SPACE_8, 0));

        JLabel titleLabel = new JLabel(title);
        titleLabel.setFont(Theme.FONT_SECTION);
        titleLabel.setForeground(Theme.TEXT_PRIMARY);
        header.add(titleLabel, java.awt.BorderLayout.WEST);

        if (rightMeta != null) {
            header.add(rightMeta, java.awt.BorderLayout.EAST);
        }
        return header;
    }
}
