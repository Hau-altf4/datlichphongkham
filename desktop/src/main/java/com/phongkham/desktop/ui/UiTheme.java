package com.phongkham.desktop.ui;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.border.Border;
import javax.swing.border.EmptyBorder;
import javax.swing.plaf.basic.BasicButtonUI;
import javax.swing.table.DefaultTableCellRenderer;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.Window;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;

public final class UiTheme {
    public static final Color BG_PAGE = new Color(245, 246, 248);
    public static final Color BG_SIDEBAR = new Color(24, 24, 27);
    public static final Color BG_SIDEBAR_HOVER = new Color(39, 39, 42);
    public static final Color BG_CARD = Color.WHITE;
    public static final Color BORDER_LIGHT = new Color(212, 212, 216);

    // Bảng màu đơn sắc (Đen / Trắng / Xám)
    public static final Color PRIMARY = new Color(39, 39, 42);        // Xám than đậm
    public static final Color PRIMARY_DARK = new Color(24, 24, 27);   // Đen than
    public static final Color BTN_GRAY_BG = new Color(228, 228, 231); // Xám nhạt
    public static final Color BTN_GRAY_HOVER = new Color(212, 212, 216);
    public static final Color BTN_DARK_BG = new Color(39, 39, 42);    // Đen xám
    public static final Color BTN_DARK_HOVER = new Color(63, 63, 70);
    public static final Color BTN_MID_BG = new Color(82, 82, 91);     // Xám trung tính
    public static final Color BTN_MID_HOVER = new Color(113, 113, 122);

    public static final Color SUCCESS = PRIMARY;
    public static final Color WARNING = BTN_MID_BG;
    public static final Color DANGER = PRIMARY_DARK;
    public static final Color PURPLE = BTN_MID_BG;

    public static final Color TEXT_DARK = new Color(24, 24, 27);
    public static final Color TEXT_MUTED = new Color(113, 113, 122);

    public static final Font FONT_TITLE = new Font("SansSerif", Font.BOLD, 19);
    public static final Font FONT_SUBTITLE = new Font("SansSerif", Font.BOLD, 15);
    public static final Font FONT_BODY = new Font("SansSerif", Font.PLAIN, 13);
    public static final Font FONT_BOLD = new Font("SansSerif", Font.BOLD, 13);
    public static final Font FONT_SMALL = new Font("SansSerif", Font.PLAIN, 12);

    private UiTheme() {}

    public static Border cardBorder() {
        return BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(BORDER_LIGHT, 1),
                new EmptyBorder(14, 16, 14, 16)
        );
    }

    public static JPanel cardPanel() {
        JPanel p = new JPanel();
        p.setBackground(BG_CARD);
        p.setBorder(cardBorder());
        return p;
    }

    /**
     * Header chuẩn xếp dọc (Tiêu đề ở trên, các thanh công cụ/lọc ở dưới) để không bao giờ bị đè chữ.
     */
    public static JPanel pageHeader(String titleText, JComponent... bars) {
        JPanel header = new JPanel();
        header.setLayout(new BoxLayout(header, BoxLayout.Y_AXIS));
        header.setOpaque(false);

        JPanel titleRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
        titleRow.setOpaque(false);
        titleRow.setAlignmentX(Component.LEFT_ALIGNMENT);
        titleRow.add(sectionTitle(titleText));
        header.add(titleRow);

        for (JComponent bar : bars) {
            if (bar == null) continue;
            header.add(Box.createVerticalStrut(8));
            bar.setAlignmentX(Component.LEFT_ALIGNMENT);
            header.add(bar);
        }
        return header;
    }

    public static JPanel wrapBar() {
        JPanel p = new JPanel(new WrapLayout(FlowLayout.LEFT, 8, 6));
        p.setOpaque(false);
        return p;
    }

    public static JButton primaryButton(String text) {
        return flatMonoButton(text, BTN_DARK_BG, BTN_DARK_HOVER, Color.WHITE, new Color(24, 24, 27));
    }

    public static JButton successButton(String text) {
        return flatMonoButton(text, BTN_DARK_BG, BTN_DARK_HOVER, Color.WHITE, new Color(24, 24, 27));
    }

    public static JButton dangerButton(String text) {
        return flatMonoButton(text, BTN_MID_BG, BTN_MID_HOVER, Color.WHITE, new Color(63, 63, 70));
    }

    public static JButton warningButton(String text) {
        return flatMonoButton(text, BTN_GRAY_BG, BTN_GRAY_HOVER, TEXT_DARK, new Color(161, 161, 170));
    }

    public static JButton secondaryButton(String text) {
        return flatMonoButton(text, BTN_GRAY_BG, BTN_GRAY_HOVER, TEXT_DARK, new Color(161, 161, 170));
    }

    public static JButton styledButton(String text, Color bg, Color fg) {
        return flatMonoButton(text, bg, bg.darker(), fg, new Color(161, 161, 170));
    }

    public static JButton flatMonoButton(String text, Color bg, Color hoverBg, Color fg, Color borderColor) {
        JButton btn = new JButton(text);
        btn.setUI(new BasicButtonUI());
        btn.setFont(FONT_BOLD);
        btn.setBackground(bg);
        btn.setForeground(fg);
        btn.setFocusPainted(false);
        btn.setOpaque(true);
        btn.setContentAreaFilled(true);
        btn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        btn.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(borderColor, 1),
                new EmptyBorder(6, 13, 6, 13)
        ));
        btn.addMouseListener(new MouseAdapter() {
            @Override public void mouseEntered(MouseEvent e) {
                if (btn.isEnabled()) btn.setBackground(hoverBg);
            }
            @Override public void mouseExited(MouseEvent e) {
                btn.setBackground(bg);
            }
        });
        return btn;
    }

    public static JTextField textField(int cols) {
        JTextField tf = new JTextField(cols);
        tf.setFont(FONT_BODY);
        tf.setMinimumSize(new Dimension(110, 30));
        tf.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(new Color(161, 161, 170)),
                new EmptyBorder(5, 8, 5, 8)
        ));
        return tf;
    }

    public static JPasswordField passwordField(int cols) {
        JPasswordField pf = new JPasswordField(cols);
        pf.setFont(FONT_BODY);
        pf.setMinimumSize(new Dimension(110, 30));
        pf.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(new Color(161, 161, 170)),
                new EmptyBorder(5, 8, 5, 8)
        ));
        return pf;
    }

    public static <T> JComboBox<T> comboBox(T[] items) {
        JComboBox<T> cb = new JComboBox<>(items);
        cb.setFont(FONT_BODY);
        return cb;
    }

    public static void styleTable(JTable table) {
        table.setFont(FONT_BODY);
        table.setRowHeight(28);
        table.getTableHeader().setFont(FONT_BOLD);
        table.getTableHeader().setBackground(new Color(244, 244, 245));
        table.getTableHeader().setForeground(TEXT_DARK);
        table.setGridColor(BORDER_LIGHT);
        table.setShowVerticalLines(false);
        table.setSelectionBackground(new Color(228, 228, 231));
        table.setSelectionForeground(TEXT_DARK);
        table.setDefaultRenderer(Object.class, new DefaultTableCellRenderer() {
            @Override
            public Component getTableCellRendererComponent(JTable tbl, Object val, boolean isSelected,
                                                           boolean hasFocus, int row, int col) {
                Component c = super.getTableCellRendererComponent(tbl, val, isSelected, hasFocus, row, col);
                if (!isSelected) {
                    c.setBackground(row % 2 == 0 ? Color.WHITE : new Color(250, 250, 250));
                }
                if (c instanceof JComponent) {
                    ((JComponent) c).setBorder(new EmptyBorder(0, 8, 0, 8));
                }
                return c;
            }
        });
    }

    public static JScrollPane scrollTable(JTable table) {
        styleTable(table);
        JScrollPane sp = new JScrollPane(table);
        sp.setBorder(BorderFactory.createLineBorder(BORDER_LIGHT));
        sp.getViewport().setBackground(Color.WHITE);
        return sp;
    }

    public static JLabel sectionTitle(String text) {
        JLabel lbl = new JLabel(text);
        lbl.setFont(FONT_TITLE);
        lbl.setForeground(TEXT_DARK);
        return lbl;
    }

    public static JLabel subTitle(String text) {
        JLabel lbl = new JLabel(text);
        lbl.setFont(FONT_SUBTITLE);
        lbl.setForeground(TEXT_DARK);
        return lbl;
    }

    public static JPanel metricCard(String label, JLabel valueLabel, Color accent) {
        JPanel card = cardPanel();
        card.setLayout(new BorderLayout(4, 6));
        card.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(3, 0, 0, 0, PRIMARY_DARK),
                BorderFactory.createCompoundBorder(
                        BorderFactory.createLineBorder(BORDER_LIGHT),
                        new EmptyBorder(12, 14, 12, 14)
                )
        ));
        JLabel lbl = new JLabel(label);
        lbl.setFont(FONT_SMALL);
        lbl.setForeground(TEXT_MUTED);
        valueLabel.setFont(new Font("SansSerif", Font.BOLD, 18));
        valueLabel.setForeground(TEXT_DARK);
        card.add(lbl, BorderLayout.NORTH);
        card.add(valueLabel, BorderLayout.CENTER);
        card.setPreferredSize(new Dimension(200, 78));
        return card;
    }

    public static void showInfo(Component parent, String message) {
        JOptionPane.showMessageDialog(windowOf(parent), message, "Thông báo", JOptionPane.INFORMATION_MESSAGE);
    }

    public static void showError(Component parent, String message) {
        JOptionPane.showMessageDialog(windowOf(parent), message, "Lỗi", JOptionPane.ERROR_MESSAGE);
    }

    public static boolean confirm(Component parent, String title, String message) {
        return JOptionPane.showConfirmDialog(windowOf(parent), message, title,
                JOptionPane.YES_NO_OPTION, JOptionPane.QUESTION_MESSAGE) == JOptionPane.YES_OPTION;
    }

    private static Window windowOf(Component c) {
        if (c == null) return null;
        if (c instanceof Window) return (Window) c;
        return javax.swing.SwingUtilities.getWindowAncestor(c);
    }
}
