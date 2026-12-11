package views;


import java.awt.BasicStroke;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JRadioButton;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.UIManager;
import javax.swing.border.CompoundBorder;
import javax.swing.border.EmptyBorder;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.JTableHeader;

public final class UITheme {
    // Palette balance: 30% Polar Night, 60% Frost White, 10% Aurora.
    public static final Color PRIMARY = new Color(0x0B1426); // Polar Night
    public static final Color ACCENT = new Color(0x3DF5A6); // Aurora
    public static final Color BACKGROUND = new Color(0xEEF2F6); // Frost White
    public static final Color CARD = BACKGROUND;
    public static final Color SUCCESS = ACCENT;
    public static final Color DANGER = PRIMARY;
    public static final Color TEXT = PRIMARY;
    public static final Color MUTED = PRIMARY;
    public static final Font BODY_FONT = new Font("SansSerif", Font.PLAIN, 28);
    public static final Font LABEL_FONT = new Font("SansSerif", Font.BOLD, 28);
    public static final Font BUTTON_FONT = new Font("SansSerif", Font.BOLD, 32);

    static {
        UIManager.put("OptionPane.messageFont", new Font("Dialog", Font.PLAIN, 28));
        UIManager.put("OptionPane.buttonFont", new Font("Dialog", Font.BOLD, 32));
        UIManager.put("OptionPane.background", BACKGROUND);
        UIManager.put("Panel.background", BACKGROUND);
    }

    private UITheme() { }

    public static JPanel card() {
        JPanel panel = new JPanel(new BorderLayout(12, 12)) {
            @Override
            protected void paintComponent(Graphics graphics) {
                super.paintComponent(graphics);
                Graphics2D g = (Graphics2D) graphics.create();
                g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g.setColor(CARD);
                g.fillRoundRect(0, 0, getWidth(), getHeight(), 22, 22);
                g.dispose();
            }
        };
        panel.setOpaque(false);
        panel.setBorder(new EmptyBorder(24, 28, 24, 28));
        return panel;
    }

    public static JLabel title(String text) {
        JLabel label = new JLabel(text);
        label.setFont(new Font("SansSerif", Font.BOLD, 40));
        label.setForeground(PRIMARY);
        return label;
    }

    public static JLabel label(String text) {
        JLabel label = new JLabel("<html><div style='width:280px'>" + escapeHtml(text) + "</div></html>");
        label.setFont(LABEL_FONT);
        label.setForeground(TEXT);
        return label;
    }

    public static JTextField textField() {
        JTextField field = new JTextField();
        field.setFont(BODY_FONT);
        field.setForeground(TEXT);
        field.setBackground(BACKGROUND);
        field.setPreferredSize(new Dimension(220, 54));
        field.setBorder(new CompoundBorder(
                BorderFactory.createLineBorder(PRIMARY, 1, true),
                new EmptyBorder(8, 12, 8, 12)));
        return field;
    }

    public static <T> JComboBox<T> comboBox(T[] values) {
        JComboBox<T> combo = new JComboBox<>(values);
        styleCombo(combo);
        return combo;
    }

    public static void styleCombo(JComboBox<?> combo) {
        combo.setFont(BODY_FONT);
        combo.setBackground(BACKGROUND);
        combo.setForeground(TEXT);
        combo.setPreferredSize(new Dimension(220, 54));
        combo.setBorder(BorderFactory.createLineBorder(PRIMARY, 1, true));
    }

    public static JRadioButton radioButton(String text) {
        JRadioButton button = new JRadioButton(text);
        button.setFont(BODY_FONT);
        button.setForeground(TEXT);
        button.setOpaque(false);
        return button;
    }

    public static JCheckBox checkBox(String text) {
        JCheckBox box = new JCheckBox(text);
        box.setFont(BUTTON_FONT);
        box.setForeground(TEXT);
        box.setOpaque(false);
        return box;
    }

    public static JButton button(String text) {
        return button(text, ACCENT);
    }

    public static JButton secondaryButton(String text) {
        return button(text, PRIMARY);
    }

    public static JButton dangerButton(String text) {
        return button(text, DANGER);
    }

    public static JButton button(String text, Color color) {
        RoundedButton button = new RoundedButton(text, color);
        button.setFont(BUTTON_FONT);
        button.setForeground(color.equals(ACCENT) ? PRIMARY : BACKGROUND);
        button.setPreferredSize(new Dimension(200, 64));
        button.setMinimumSize(new Dimension(150, 60));
        button.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        button.setFocusPainted(false);
        button.setBorderPainted(false);
        button.setContentAreaFilled(false);
        button.setBorder(new EmptyBorder(8, 18, 8, 18));
        return button;
    }

    public static void styleTable(JTable table) {
        table.setFont(BODY_FONT);
        table.setRowHeight(48);
        table.setFillsViewportHeight(true);
        table.setShowVerticalLines(false);
        table.setGridColor(PRIMARY);
        table.setSelectionBackground(ACCENT);
        table.setSelectionForeground(TEXT);
        table.setIntercellSpacing(new Dimension(0, 1));
        JTableHeader header = table.getTableHeader();
        header.setFont(new Font("SansSerif", Font.BOLD, 28));
        header.setBackground(PRIMARY);
        header.setForeground(BACKGROUND);
        header.setPreferredSize(new Dimension(header.getPreferredSize().width, 54));
        DefaultTableCellRenderer renderer = new DefaultTableCellRenderer() {
            @Override
            public Component getTableCellRendererComponent(JTable source, Object value, boolean selected,
                                                           boolean focused, int row, int column) {
                Component component = super.getTableCellRendererComponent(source, value, selected, focused, row, column);
                if (!selected) component.setBackground(BACKGROUND);
                setBorder(new EmptyBorder(4, 10, 4, 10));
                return component;
            }
        };
        for (int i = 0; i < table.getColumnCount(); i++) table.getColumnModel().getColumn(i).setCellRenderer(renderer);
    }

    public static void showMessage(Component parent, String message, String title) {
        showDialog(parent, message, title, JOptionPane.INFORMATION_MESSAGE);
    }

    public static void showError(Component parent, String message) {
        showDialog(parent, message, "Please check", JOptionPane.ERROR_MESSAGE);
    }

    private static void showDialog(Component parent, String message, String title, int type) {
        JOptionPane.showMessageDialog(parent, dialogContent(message), title, type);
    }

    public static boolean showConfirm(Component parent, String message) {
        return JOptionPane.showConfirmDialog(parent, dialogContent(message), "Confirm action",
                JOptionPane.YES_NO_OPTION, JOptionPane.QUESTION_MESSAGE) == JOptionPane.YES_OPTION;
    }

    private static JLabel dialogContent(String message) {
        String safe = message.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
                .replace("\n", "<br>");
        JLabel content = new JLabel("<html><div style='width:420px; padding:12px 8px;'>" +
                safe + "</div></html>");
        content.setFont(new Font("Dialog", Font.PLAIN, 28));
        content.setForeground(TEXT);
        return content;
    }

    private static String escapeHtml(String text) {
        return text.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }

    private static final class RoundedButton extends JButton {
        private final Color base;
        private Color fill;

        private RoundedButton(String text, Color color) {
            super(text);
            base = color;
            fill = color;
            addMouseListener(new MouseAdapter() {
                @Override public void mouseEntered(MouseEvent event) { fill = base.brighter(); repaint(); }
                @Override public void mouseExited(MouseEvent event) { fill = base; repaint(); }
                @Override public void mousePressed(MouseEvent event) { fill = base.darker(); repaint(); }
                @Override public void mouseReleased(MouseEvent event) {
                    fill = contains(event.getPoint()) ? base.brighter() : base;
                    repaint();
                }
            });
        }

        @Override
        protected void paintComponent(Graphics graphics) {
            Graphics2D g = (Graphics2D) graphics.create();
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setColor(fill);
            g.fillRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 16, 16);
            if (getModel().isPressed()) {
                g.setColor(new Color(255, 255, 255, 35));
                g.setStroke(new BasicStroke(1f));
                g.drawRoundRect(1, 1, getWidth() - 3, getHeight() - 3, 16, 16);
            }
            g.dispose();
            super.paintComponent(graphics);
        }
    }
}
