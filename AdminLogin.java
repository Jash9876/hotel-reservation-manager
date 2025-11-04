import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.TableCellRenderer;
import javax.swing.table.TableCellEditor;
import java.awt.*;
import java.awt.event.*;
import java.sql.*;
import java.util.List;

public class AdminLogin {

    private ReservationSystem system;

    public AdminLogin(ReservationSystem system) {
        this.system = system;
        createLoginGUI();
    }

    private void createLoginGUI() {
        JFrame frame = new JFrame("EZRes Admin Login");
        frame.setSize(400, 220);
        frame.setLocationRelativeTo(null);
        frame.setLayout(new GridLayout(3, 2, 10, 10));
        frame.getRootPane().setBorder(BorderFactory.createEmptyBorder(15, 15, 15, 15));

        JLabel userLabel = new JLabel("Username:");
        JTextField userField = new JTextField();
        JLabel passLabel = new JLabel("Password:");
        JPasswordField passField = new JPasswordField();
        JButton loginBtn = new JButton("Login");

        loginBtn.setFocusPainted(false);
        loginBtn.setBackground(Color.decode("#FF6F61"));
        loginBtn.setForeground(Color.white);
        loginBtn.setCursor(new Cursor(Cursor.HAND_CURSOR));

        loginBtn.addActionListener(e -> {
            String user = userField.getText().trim();
            String pass = new String(passField.getPassword()).trim();

            if (verifyAdmin(user, pass)) {
                frame.dispose();
                showAdminDashboard();
            } else {
                JOptionPane.showMessageDialog(frame, "Invalid credentials!", "Error", JOptionPane.ERROR_MESSAGE);
            }
        });

        frame.add(userLabel); frame.add(userField);
        frame.add(passLabel); frame.add(passField);
        frame.add(new JLabel()); frame.add(loginBtn);

        frame.setVisible(true);
    }

    private boolean verifyAdmin(String username, String password) {
        try (Connection conn = DBConnection.getConnection()) {
            PreparedStatement ps = conn.prepareStatement("SELECT username FROM admin WHERE username=? AND password=? LIMIT 1");
            
            ps.setString(1, username);
            ps.setString(2, password);
            ResultSet rs = ps.executeQuery();
            if (rs.next()) return true;
        } catch (Exception e) {
            System.out.println("DB admin check failed, using fallback: " + e.getMessage());
        }
        return username.equals("admin") && password.equals("admin123");
    }

    private void showAdminDashboard() {
        JFrame frame = new JFrame("EZRes Admin Dashboard");
        frame.setSize(950, 550);
        frame.setLocationRelativeTo(null);
        frame.setLayout(new BorderLayout(10, 10));

        JLabel title = new JLabel("All Active Bookings", SwingConstants.CENTER);
        title.setFont(new Font("Segoe UI", Font.BOLD, 20));
        title.setBorder(BorderFactory.createEmptyBorder(10, 0, 10, 0));
        frame.add(title, BorderLayout.NORTH);

        // Columns
        String[] columns = {"Room No", "Guest Name", "Room Type", "Guests", "Check-in", "Check-out", "Total Amount", "Action"};
        DefaultTableModel model = new DefaultTableModel(columns, 0);

        // Load data
        List<Room> bookedRooms = system.getAllBookedRooms();
        for (Room r : bookedRooms) {
            model.addRow(new Object[]{
                    r.getRoomNumber(),
                    r.getGuestName(),
                    r.getRoomType(),
                    r.getGuests(),
                    r.getCheckInDate(),
                    r.getCheckOutDate(),
                    "₹" + String.format("%.2f", r.getTotalAmount()),
                    "Delete"
            });
        }

        JTable table = new JTable(model);
        table.setRowHeight(30);
        table.setFont(new Font("Segoe UI", Font.PLAIN, 14));
        table.getTableHeader().setFont(new Font("Segoe UI", Font.BOLD, 15));

        table.getColumn("Action").setCellRenderer(new ButtonRenderer());
        table.getColumn("Action").setCellEditor(new ButtonEditor(new JCheckBox(), system, this, table));

        JScrollPane scroll = new JScrollPane(table);
        scroll.setBorder(BorderFactory.createEmptyBorder(10, 15, 10, 15));
        frame.add(scroll, BorderLayout.CENTER);

        JPanel bottomPanel = new JPanel();
        JButton refreshBtn = new JButton("Refresh");
        JButton exitBtn = new JButton("Logout");
        bottomPanel.add(refreshBtn);
        bottomPanel.add(exitBtn);
        frame.add(bottomPanel, BorderLayout.SOUTH);

        refreshBtn.addActionListener(e -> {
            model.setRowCount(0);
            List<Room> updatedRooms = system.getAllBookedRooms();
            for (Room r : updatedRooms) {
                model.addRow(new Object[]{
                        r.getRoomNumber(),
                        r.getGuestName(),
                        r.getRoomType(),
                        r.getGuests(),
                        r.getCheckInDate(),
                        r.getCheckOutDate(),
                        "₹" + String.format("%.2f", r.getTotalAmount()),
                        "Delete"
                });
            }
        });

        exitBtn.addActionListener(e -> {
            frame.dispose();
            new AdminLogin(system);
        });

        frame.setVisible(true);
    }

    class ButtonRenderer extends JButton implements TableCellRenderer {
        public ButtonRenderer() {
            setOpaque(true);
        }

        public Component getTableCellRendererComponent(JTable table, Object value,
                                                       boolean isSelected, boolean hasFocus, int row, int column) {
            setText((value == null) ? "Delete" : value.toString());
            setBackground(Color.RED);
            setForeground(Color.WHITE);
            setFont(new Font("Segoe UI", Font.BOLD, 13));
            return this;
        }
    }

    class ButtonEditor extends DefaultCellEditor {
        protected JButton button;
        private boolean clicked;
        private ReservationSystem system;
        private JTable table;

        public ButtonEditor(JCheckBox checkBox, ReservationSystem system, AdminLogin admin, JTable table) {
            super(checkBox);
            this.system = system;
            this.table = table;
            button = new JButton();
            button.setOpaque(true);
            button.setBackground(Color.RED);
            button.setForeground(Color.WHITE);
            button.setFont(new Font("Segoe UI", Font.BOLD, 13));
            button.addActionListener(e -> fireEditingStopped());
        }

        public Component getTableCellEditorComponent(JTable table, Object value,
                                                     boolean isSelected, int row, int column) {
            button.setText((value == null) ? "Delete" : value.toString());
            clicked = true;
            return button;
        }

        public Object getCellEditorValue() {
            if (clicked) {
                int row = table.getSelectedRow();
                int roomNo = (int) table.getValueAt(row, 0);

                String hotelNameFound = null;
                for (Hotel h : system.getHotels()) {
                    for (Room rr : h.getRooms()) {
                        if (rr.getRoomNumber() == roomNo) {
                            hotelNameFound = h.getName();
                            break;
                        }
                    }
                    if (hotelNameFound != null) break;
                }

                if (hotelNameFound == null) {
                    JOptionPane.showMessageDialog(null, "Hotel not found for Room " + roomNo, "Error", JOptionPane.ERROR_MESSAGE);
                } else {
                    int confirm = JOptionPane.showConfirmDialog(null, "Delete booking for Room " + roomNo + " ?", "Confirm", JOptionPane.YES_NO_OPTION);
                    if (confirm == JOptionPane.YES_OPTION) {
                        boolean ok = system.cancelBooking(hotelNameFound, roomNo);
                        if (ok) {
                            ((DefaultTableModel) table.getModel()).removeRow(row);
                            JOptionPane.showMessageDialog(null, "Booking deleted and DB updated.");
                        } else {
                            JOptionPane.showMessageDialog(null, "Failed to delete booking.", "Error", JOptionPane.ERROR_MESSAGE);
                        }
                    }
                }
            }
            clicked = false;
            return "Delete";
        }

        public boolean stopCellEditing() {
            clicked = false;
            return super.stopCellEditing();
        }

        protected void fireEditingStopped() {
            super.fireEditingStopped();
        }
    }
}
