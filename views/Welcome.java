package views;

import controllers.CampusController;

import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.GridLayout;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;

public class Welcome extends JFrame {
    public Welcome() {
        setTitle("Campus Ride Fare & Trip Planner");
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setMinimumSize(new Dimension(1200, 900));
        setSize(1280, 960);
        getContentPane().setBackground(UITheme.BACKGROUND);
        setLayout(new BorderLayout(24, 24));

        JPanel header = new JPanel(new BorderLayout(8, 8));
        header.setOpaque(false);
        header.setBorder(BorderFactory.createEmptyBorder(42, 48, 10, 48));
        JLabel title = UITheme.title("Campus Ride Fare & Trip Planner");
        title.setFont(title.getFont().deriveFont(36f));
        title.setHorizontalAlignment(SwingConstants.CENTER);
        JLabel subtitle = new JLabel("Manage routes, drivers, buses, departures, bookings, and transport performance",
                SwingConstants.CENTER);
        subtitle.setFont(UITheme.BODY_FONT);
        subtitle.setForeground(UITheme.MUTED);
        header.add(title, BorderLayout.CENTER);
        header.add(subtitle, BorderLayout.SOUTH);
        add(header, BorderLayout.NORTH);

        JPanel actions = new JPanel(new GridLayout(0, 3, 18, 18));
        actions.setOpaque(false);
        actions.setBorder(BorderFactory.createEmptyBorder(20, 48, 26, 48));
        addAction(actions, "Add Route", () -> openWindow(new AddRouteForm()));
        addAction(actions, "Add Bus", () -> openWindow(new AddBusForm()));
        addAction(actions, "Add Booking", () -> openWindow(new AddBookingForm()));
        addAction(actions, "Drivers", () -> openWindow(new DriversFrame()));
        addAction(actions, "Trips & Dispatch", () -> openWindow(new TripsFrame()));
        addAction(actions, "View Routes", () -> openWindow(new ViewRoutesFrame()));
        addAction(actions, "View Buses", () -> openWindow(new ViewBusesFrame()));
        addAction(actions, "View Bookings", () -> openWindow(new ViewBookingsFrame()));
        addAction(actions, "View Reports", () -> openWindow(new ReportsFrame()));
        actions.add(new JPanel());
        JButton quit = UITheme.dangerButton("Quit");
        quit.addActionListener(event -> {
            if (UITheme.showConfirm(this, "Are you sure you want to exit?")) System.exit(0);
        });
        actions.add(quit);
        JScrollPane scroll = new JScrollPane(actions);
        scroll.setBorder(null);
        scroll.getViewport().setBackground(UITheme.BACKGROUND);
        add(scroll, BorderLayout.CENTER);

        JPanel footer = new JPanel(new FlowLayout(FlowLayout.CENTER));
        footer.setOpaque(false);
        JLabel footerText = new JLabel("Campus transport • Kigali, Rwanda");
        footerText.setForeground(UITheme.MUTED);
        footerText.setFont(UITheme.BODY_FONT);
        footer.add(footerText);
        add(footer, BorderLayout.SOUTH);
        setLocationRelativeTo(null);
    }

    private void addAction(JPanel panel, String text, Runnable action) {
        JPanel card = UITheme.card();
        JButton button = UITheme.button(text);
        button.setPreferredSize(new Dimension(280, 76));
        button.addActionListener(event -> action.run());
        card.add(button, BorderLayout.CENTER);
        panel.add(card);
    }

    private void openWindow(JFrame nextFrame) {
        nextFrame.setVisible(true);
        dispose();
    }

    public static void main(String[] args) {
        CampusController.initialize();
        SwingUtilities.invokeLater(() -> new Welcome().setVisible(true));
    }
}
