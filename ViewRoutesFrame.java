import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.util.regex.Pattern;
import javax.swing.JComboBox;
import javax.swing.JFrame;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.RowFilter;
import javax.swing.SwingUtilities;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.TableRowSorter;

public class ViewRoutesFrame extends JFrame {
    private final DefaultTableModel model = new DefaultTableModel(
            new Object[]{"From", "To", "Base Fare (RWF)", "Assigned Bus"}, 0) {
        @Override public boolean isCellEditable(int row, int column) { return false; }
    };
    private final JTable table = new JTable(model);
    private final TableRowSorter<DefaultTableModel> sorter = new TableRowSorter<>(model);
    private final JTextField search = UITheme.textField();
    private final JComboBox<String> category = new JComboBox<>(new String[]{"All fields", "From", "To", "Fare", "Bus"});

    public ViewRoutesFrame() {
        setTitle("View Routes");
        setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
        setMinimumSize(new Dimension(760, 550));
        setSize(1100, 720);
        getContentPane().setBackground(UITheme.BACKGROUND);
        setLayout(new BorderLayout(18, 18));
        JPanel header = new JPanel(new BorderLayout());
        header.setOpaque(false);
        header.setBorder(javax.swing.BorderFactory.createEmptyBorder(24, 30, 0, 30));
        header.add(UITheme.title("Campus routes"), BorderLayout.WEST);
        add(header, BorderLayout.NORTH);

        JPanel content = new JPanel(new BorderLayout(12, 12));
        content.setOpaque(false);
        content.setBorder(javax.swing.BorderFactory.createEmptyBorder(8, 30, 0, 30));
        JPanel filters = new JPanel(new BorderLayout(12, 8));
        filters.setOpaque(false);
        category.setPreferredSize(new Dimension(180, 46));
        UITheme.styleCombo(category);
        filters.add(search, BorderLayout.CENTER);
        filters.add(category, BorderLayout.EAST);
        content.add(filters, BorderLayout.NORTH);
        table.setRowSorter(sorter);
        UITheme.styleTable(table);
        JPanel card = UITheme.card();
        card.add(new JScrollPane(table), BorderLayout.CENTER);
        content.add(card, BorderLayout.CENTER);
        add(content, BorderLayout.CENTER);

        JPanel actions = new JPanel(new FlowLayout(FlowLayout.CENTER, 12, 12));
        actions.setOpaque(false);
        var edit = UITheme.button("Update / Edit");
        var delete = UITheme.dangerButton("Delete");
        var home = UITheme.secondaryButton("Home");
        edit.addActionListener(event -> editRoute());
        delete.addActionListener(event -> deleteRoute());
        home.addActionListener(event -> goHome());
        actions.add(edit);
        actions.add(delete);
        actions.add(home);
        add(actions, BorderLayout.SOUTH);
        search.getDocument().addDocumentListener(new FilterListener(this::applyFilter));
        category.addActionListener(event -> applyFilter());
        refreshTable();
        setLocationRelativeTo(null);
    }

    private void refreshTable() {
        model.setRowCount(0);
        for (CampusDataStore.RouteItem route : CampusDataStore.routes) {
            String bus = CampusDataStore.buses.stream()
                    .filter(item -> route.summary().equals(item.assignedRoute))
                    .map(item -> item.plateNumber).findFirst().orElse("Unassigned");
            model.addRow(new Object[]{route.from, route.to, Math.round(route.baseFare), bus});
        }
        applyFilter();
    }

    private void applyFilter() {
        String text = search.getText().trim();
        if (text.isEmpty()) {
            sorter.setRowFilter(null);
            return;
        }
        int selected = category.getSelectedIndex();
        RowFilter<DefaultTableModel, Integer> filter = RowFilter.regexFilter("(?i)" + Pattern.quote(text),
                selected == 0 ? new int[]{0, 1, 2, 3} : new int[]{selected - 1});
        sorter.setRowFilter(filter);
    }

    private CampusDataStore.RouteItem selectedRoute() {
        int row = table.getSelectedRow();
        return row < 0 ? null : CampusDataStore.routes.get(table.convertRowIndexToModel(row));
    }

    private void editRoute() {
        CampusDataStore.RouteItem route = selectedRoute();
        if (route == null) {
            UITheme.showError(this, "Select a route to update.");
            return;
        }
        var from = UITheme.textField();
        var to = UITheme.textField();
        var fare = UITheme.textField();
        from.setText(route.from);
        to.setText(route.to);
        fare.setText(String.valueOf(route.baseFare));
        JComboBox<Object> buses = new JComboBox<>();
        buses.addItem("Unassigned");
        for (CampusDataStore.BusItem bus : CampusDataStore.buses) buses.addItem(bus);
        UITheme.styleCombo(buses);
        for (CampusDataStore.BusItem bus : CampusDataStore.buses) {
            if (route.summary().equals(bus.assignedRoute)) {
                buses.setSelectedItem(bus);
                break;
            }
        }
        JPanel form = new JPanel(new GridBagLayout());
        GridBagConstraints gc = new GridBagConstraints();
        gc.insets = new Insets(8, 8, 8, 8);
        gc.fill = GridBagConstraints.HORIZONTAL;
        addDialogRow(form, gc, 0, "From", from);
        addDialogRow(form, gc, 1, "To", to);
        addDialogRow(form, gc, 2, "Fare (RWF)", fare);
        addDialogRow(form, gc, 3, "Assign bus", buses);
        int choice = javax.swing.JOptionPane.showConfirmDialog(this, form, "Edit route",
                javax.swing.JOptionPane.OK_CANCEL_OPTION, javax.swing.JOptionPane.PLAIN_MESSAGE);
        if (choice != javax.swing.JOptionPane.OK_OPTION) return;
        String newFrom = from.getText().trim();
        String newTo = to.getText().trim();
        double newFare;
        try {
            newFare = Double.parseDouble(fare.getText().trim());
            if (newFrom.isEmpty() || newTo.isEmpty() || !Double.isFinite(newFare) || newFare <= 0) {
                throw new NumberFormatException();
            }
        } catch (NumberFormatException exception) {
            UITheme.showError(this, "Enter a route name and a positive numeric fare.");
            return;
        }
        String oldSummary = route.summary();
        String newSummary = newFrom + " -> " + newTo;
        CampusDataStore.RouteItem duplicate = CampusDataStore.findRoute(newSummary);
        if (duplicate != null && duplicate != route) {
            UITheme.showError(this, "Another route already uses that name.");
            return;
        }
        route.from = newFrom;
        route.to = newTo;
        route.baseFare = newFare;
        for (CampusDataStore.BusItem bus : CampusDataStore.buses) {
            if (oldSummary.equals(bus.assignedRoute)) bus.assignedRoute = "Unassigned";
        }
        Object assigned = buses.getSelectedItem();
        if (assigned instanceof CampusDataStore.BusItem bus) bus.assignedRoute = newSummary;
        for (CampusDataStore.BookingItem booking : CampusDataStore.bookings) {
            if (booking.routeSummary.equals(oldSummary)) {
                booking.routeSummary = newSummary;
                booking.totalFare = newFare * booking.seats * CampusDataStore.discountMultiplier(booking.passengerRole)
                        * (booking.roundTrip ? 2 : 1);
            }
        }
        CampusController.saveChanges();
        refreshTable();
    }

    private void deleteRoute() {
        CampusDataStore.RouteItem route = selectedRoute();
        if (route == null) {
            UITheme.showError(this, "Select a route to delete.");
            return;
        }
        int relatedBookings = (int) CampusDataStore.bookings.stream()
                .filter(booking -> booking.routeSummary.equals(route.summary())).count();
        if (!UITheme.showConfirm(this, "Delete " + route.summary() + "?" +
                (relatedBookings == 0 ? "" : " Its " + relatedBookings + " related booking(s) will also be removed."))) return;
        String summary = route.summary();
        CampusDataStore.routes.remove(route);
        CampusDataStore.buses.stream().filter(bus -> summary.equals(bus.assignedRoute))
                .forEach(bus -> bus.assignedRoute = "Unassigned");
        CampusDataStore.bookings.removeIf(booking -> summary.equals(booking.routeSummary));
        CampusController.saveChanges();
        refreshTable();
    }

    private void addDialogRow(JPanel panel, GridBagConstraints gc, int row, String label, java.awt.Component field) {
        gc.gridy = row;
        gc.gridx = 0;
        panel.add(UITheme.label(label), gc);
        gc.gridx = 1;
        panel.add(field, gc);
    }

    private void goHome() {
        new Welcome().setVisible(true);
        dispose();
    }

    @FunctionalInterface
    private interface ChangeAction { void changed(); }
    private static final class FilterListener implements javax.swing.event.DocumentListener {
        private final ChangeAction action;
        private FilterListener(ChangeAction action) { this.action = action; }
        @Override public void insertUpdate(javax.swing.event.DocumentEvent event) { action.changed(); }
        @Override public void removeUpdate(javax.swing.event.DocumentEvent event) { action.changed(); }
        @Override public void changedUpdate(javax.swing.event.DocumentEvent event) { action.changed(); }
    }

    public static void main(String[] args) {
        CampusController.initialize();
        SwingUtilities.invokeLater(() -> new ViewRoutesFrame().setVisible(true));
    }
}
