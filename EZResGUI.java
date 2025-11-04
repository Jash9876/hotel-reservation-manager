import javax.swing.*;
import javax.swing.border.*;
import java.awt.*;
import java.awt.event.*;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.List;

/**
 * EZResGUI.java
 *
 * - Check-in = system time (not editable)
 * - Check-out = date spinner + hour/min dropdown (year locked)
 * - Uses ReservationSystem.getHotels() and getAllBookedRooms()
 * - Compatible with JDBC-enabled ReservationSystem or in-memory one
 *
 * Notes:
 * - ReservationSystem.makeReservation() must return an int reservationId (>0 on success), or -1 on failure.
 * - ReservationSystem is responsible for DB insert, marking rooms.booked, and creating the invoice file.
 */

public class EZResGUI {

    private ReservationSystem system;
    private JPanel reservationsPanel;  
    private JPanel availableRoomsPanel;   

    private int guestCount = 1;
    private JLabel guestCountLabel;
    private JComboBox<String> roomTypeCombo;

    private DateTimeFormatter displayDTF = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    public EZResGUI(ReservationSystem system) {
        this.system = system;
        createGUI();
    }

    private void createGUI() {
        JFrame frame = new JFrame("EZRes Hotel Reservation");
        frame.setSize(980, 720);
        frame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        frame.setLayout(new BorderLayout(10, 10));
        frame.setLocationRelativeTo(null);

        JPanel topPanel = new JPanel() {
            @Override
            protected void paintComponent(Graphics g) {
                super.paintComponent(g);
                Graphics2D g2 = (Graphics2D) g;
                GradientPaint gp = new GradientPaint(0, 0, Color.decode("#FF6F61"),
                        0, getHeight(), Color.decode("#FFA07A"));
                g2.setPaint(gp);
                g2.fillRect(0, 0, getWidth(), getHeight());
            }
        };
        topPanel.setLayout(new GridBagLayout());
        topPanel.setPreferredSize(new Dimension(10, 240));
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(8, 12, 8, 12);
        gbc.fill = GridBagConstraints.HORIZONTAL;

        JLabel title = new JLabel("Hotel: EZRes");
        title.setFont(new Font("Segoe UI", Font.BOLD, 22));
        title.setForeground(Color.WHITE);
        gbc.gridx = 0; gbc.gridy = 0; gbc.gridwidth = 2;
        topPanel.add(title, gbc);
        gbc.gridwidth = 1;

        JLabel checkInLabel = new JLabel("Check-in:");
        checkInLabel.setForeground(Color.WHITE);
        JLabel checkInValue = new JLabel(LocalDateTime.now().format(displayDTF));
        checkInValue.setFont(new Font("Segoe UI", Font.BOLD, 13));
        checkInValue.setForeground(Color.WHITE);

        gbc.gridx = 0; gbc.gridy = 1;
        topPanel.add(checkInLabel, gbc);
        gbc.gridx = 1;
        topPanel.add(checkInValue, gbc);

        JLabel checkOutLabel = new JLabel("Check-out:");
        checkOutLabel.setForeground(Color.WHITE);

        Calendar cal = Calendar.getInstance();
        cal.add(Calendar.DATE, 1);
        SpinnerDateModel dateModel = new SpinnerDateModel(cal.getTime(), null, null, Calendar.DAY_OF_MONTH);
        JSpinner checkOutSpinner = new JSpinner(dateModel);
        JSpinner.DateEditor dateEditor = new JSpinner.DateEditor(checkOutSpinner, "yyyy-MM-dd");
        checkOutSpinner.setEditor(dateEditor);
        dateEditor.getTextField().setEditable(false);

        String[] hours = new String[24];
        for (int i = 0; i < 24; i++) hours[i] = String.format("%02d", i);
        String[] minutes = {"00", "15", "30", "45"};
        JComboBox<String> hourCombo = new JComboBox<>(hours);
        JComboBox<String> minuteCombo = new JComboBox<>(minutes);

        LocalDateTime now = LocalDateTime.now();
        int defaultHour = now.getHour();
        int mm = now.getMinute();
        String defaultMin = "00";
        if (mm <= 7) defaultMin = "00";
        else if (mm <= 22) defaultMin = "15";
        else if (mm <= 37) defaultMin = "30";
        else if (mm <= 52) defaultMin = "45";
        else { defaultMin = "00"; defaultHour = (defaultHour + 1) % 24; }
        hourCombo.setSelectedItem(String.format("%02d", defaultHour));
        minuteCombo.setSelectedItem(defaultMin);

        JPanel checkoutContainer = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
        checkoutContainer.setOpaque(false);
        checkoutContainer.add(checkOutSpinner);
        checkoutContainer.add(hourCombo);
        checkoutContainer.add(new JLabel(":"));
        checkoutContainer.add(minuteCombo);

        gbc.gridx = 0; gbc.gridy = 2; topPanel.add(checkOutLabel, gbc);
        gbc.gridx = 1; topPanel.add(checkoutContainer, gbc);

        final int currentYear = Calendar.getInstance().get(Calendar.YEAR);
        checkOutSpinner.addChangeListener(ev -> {
            Date d = ((SpinnerDateModel) checkOutSpinner.getModel()).getDate();
            Calendar c = Calendar.getInstance();
            c.setTime(d);
            if (c.get(Calendar.YEAR) != currentYear) {
                c.set(Calendar.YEAR, currentYear);
                checkOutSpinner.setValue(c.getTime());
                // non-blocking info
                JOptionPane.showMessageDialog(frame, "Year cannot be changed (locked to " + currentYear + ").", "Info", JOptionPane.INFORMATION_MESSAGE);
            }
        });

        // --- Guests controls (plus/minus) ---
        JLabel guestsLabel = new JLabel("Guests:");
        guestsLabel.setForeground(Color.WHITE);
        JPanel guestPanel = new JPanel(new FlowLayout(FlowLayout.LEFT, 4, 0));
        guestPanel.setOpaque(false);
        JButton minusBtn = new JButton("-");
        JButton plusBtn = new JButton("+");
        guestCountLabel = new JLabel(String.valueOf(guestCount));
        guestCountLabel.setFont(new Font("Segoe UI", Font.BOLD, 13));
        guestPanel.add(minusBtn); guestPanel.add(guestCountLabel); guestPanel.add(plusBtn);

        minusBtn.addActionListener(e -> {
            if (guestCount > 1) guestCount--;
            guestCountLabel.setText(String.valueOf(guestCount));
        });
        plusBtn.addActionListener(e -> {
            if (guestCount < 10) guestCount++;
            guestCountLabel.setText(String.valueOf(guestCount));
        });

        gbc.gridx = 0; gbc.gridy = 3; topPanel.add(guestsLabel, gbc);
        gbc.gridx = 1; topPanel.add(guestPanel, gbc);

        JLabel roomTypeLabel = new JLabel("Room Type:");
        roomTypeLabel.setForeground(Color.WHITE);

        Set<String> types = new LinkedHashSet<>();
        for (Hotel h : safeGetHotels()) {
            for (Room r : h.getRooms()) {
                if (r.getRoomType() != null) types.add(r.getRoomType().trim());
            }
        }
        if (types.isEmpty()) types.addAll(Arrays.asList("Single", "Double", "Deluxe", "Suite"));
        roomTypeCombo = new JComboBox<>(types.toArray(new String[0]));

        gbc.gridx = 0; gbc.gridy = 4; topPanel.add(roomTypeLabel, gbc);
        gbc.gridx = 1; topPanel.add(roomTypeCombo, gbc);

        JButton checkBtn = new JButton("Check Availability");
        styleButton(checkBtn, "#FF6F61", "#FF3B2E");
        JButton adminBtn = new JButton("Admin Login");
        styleButton(adminBtn, "#666666", "#444444");
        adminBtn.addActionListener(e -> new AdminLogin(system));

        gbc.gridx = 0; gbc.gridy = 5; topPanel.add(adminBtn, gbc);
        gbc.gridx = 1; topPanel.add(checkBtn, gbc);

        frame.add(topPanel, BorderLayout.NORTH);

        availableRoomsPanel = new JPanel();
        availableRoomsPanel.setLayout(new GridLayout(0, 3, 10, 10));
        JScrollPane availableScroll = new JScrollPane(availableRoomsPanel);
        availableScroll.setPreferredSize(new Dimension(940, 360));
        frame.add(availableScroll, BorderLayout.CENTER);

        reservationsPanel = new JPanel();
        reservationsPanel.setLayout(new BoxLayout(reservationsPanel, BoxLayout.Y_AXIS));
        reservationsPanel.setBorder(BorderFactory.createTitledBorder("Reservations"));
        JScrollPane resScroll = new JScrollPane(reservationsPanel);
        resScroll.setPreferredSize(new Dimension(940, 150));
        frame.add(resScroll, BorderLayout.SOUTH);

        updateReservations();

        checkBtn.addActionListener(ev -> {
            LocalDateTime checkIn = LocalDateTime.now();
            checkInValue.setText(checkIn.format(displayDTF));

            Date selDate = ((SpinnerDateModel) checkOutSpinner.getModel()).getDate();
            Calendar c = Calendar.getInstance();
            c.setTime(selDate);
            c.set(Calendar.YEAR, currentYear); // enforce year lock
            int selHour = Integer.parseInt((String) hourCombo.getSelectedItem());
            int selMin = Integer.parseInt((String) minuteCombo.getSelectedItem());
            c.set(Calendar.HOUR_OF_DAY, selHour);
            c.set(Calendar.MINUTE, selMin);
            c.set(Calendar.SECOND, 0);
            c.set(Calendar.MILLISECOND, 0);
            LocalDateTime checkOut = LocalDateTime.ofInstant(c.toInstant(), ZoneId.systemDefault());

            System.out.println("DEBUG: Check Availability clicked");
            System.out.println("DEBUG: checkIn = " + checkIn.format(displayDTF) + ", checkOut = " + checkOut.format(displayDTF));

            List<Hotel> hs = safeGetHotels();
            System.out.println("DEBUG: safeGetHotels() returned " + hs.size() + " hotels.");
            if (hs.isEmpty()) {
                JOptionPane.showMessageDialog(frame, "No hotels/rooms loaded. Check DB connection or initialize rooms.", "No Data", JOptionPane.WARNING_MESSAGE);
                return;
            }

            try {
                refreshAvailableRooms(checkIn, checkOut);
            } catch (Throwable t) {
                t.printStackTrace();
                JOptionPane.showMessageDialog(frame, "Error while showing availability: " + t.getMessage(), "Error", JOptionPane.ERROR_MESSAGE);
            }
        });

        frame.setVisible(true);
    }

    private List<Hotel> safeGetHotels() {
        try {
            return system.getHotels();
        } catch (Throwable t) {
            try {
                java.lang.reflect.Field f = system.getClass().getField("hotels");
                Object val = f.get(system);
                if (val instanceof List) return (List<Hotel>) val;
            } catch (Exception ex) {}
        }
        return new ArrayList<>();
    }

    /**
     * refreshAvailableRooms
     * - resets layout to prevent ghost padding growth
     * - calculates fares
     * - shows "Booked" state if room is not available
     * - booking flow calls ReservationSystem.makeReservation(...) and expects reservation id (>0)
     */
    
    private void refreshAvailableRooms(LocalDateTime checkIn, LocalDateTime checkOut) {
        if (!checkOut.isAfter(checkIn)) {
            JOptionPane.showMessageDialog(null, "Check-out must be after Check-in!", "Error", JOptionPane.ERROR_MESSAGE);
            return;
        }

        availableRoomsPanel.removeAll();  
        availableRoomsPanel.revalidate();
        availableRoomsPanel.repaint();
        Container parent = availableRoomsPanel.getParent();
        if (parent instanceof JViewport) {
            ((JViewport) parent).revalidate();
            ((JViewport) parent).repaint();
        }

        availableRoomsPanel.setLayout(new GridLayout(0, 3, 10, 10));

        String requestedType = ((String) roomTypeCombo.getSelectedItem()).trim();

        List<Hotel> hotels = safeGetHotels();
        for (Hotel hotel : hotels) {
            for (Room room : hotel.getRooms()) {
                if (room.getRoomType() == null) continue;
                if (!room.getRoomType().trim().equalsIgnoreCase(requestedType)) continue;

                // build card
                JPanel card = new JPanel();
                card.setLayout(new BoxLayout(card, BoxLayout.Y_AXIS));
                card.setBorder(BorderFactory.createCompoundBorder(
                        BorderFactory.createLineBorder(Color.GRAY, 2, true),
                        BorderFactory.createEmptyBorder(8, 8, 8, 8)
                ));
                card.setOpaque(true);
                card.setBackground(Color.WHITE);
                // fix max height to avoid strange stretching
                card.setMaximumSize(new Dimension(Integer.MAX_VALUE, 140));

                JLabel roomNo = new JLabel("Room " + room.getRoomNumber());
                roomNo.setFont(new Font("Arial", Font.BOLD, 14));
                JLabel type = new JLabel(room.getRoomType());
                type.setFont(new Font("Arial", Font.PLAIN, 13));
                JLabel priceLabel;

                boolean available = true;
                try {
                    available = room.isAvailable(checkIn, checkOut);
                } catch (Throwable ex) {
                    available = !room.isBooked();
                }

                if (!available || room.isBooked()) {
                    card.setBackground(Color.LIGHT_GRAY);
                    priceLabel = new JLabel("Booked");
                    priceLabel.setForeground(Color.RED.darker());
                    card.setEnabled(false);
                } else {
                    long hours = ChronoUnit.HOURS.between(checkIn, checkOut);
                    double nights = Math.max(1.0, hours / 24.0);

                    double pricePerNight = 0.0;
                    try { pricePerNight = room.getPricePerNight(); } catch (Throwable t) { pricePerNight = 0.0; }
                    if (pricePerNight <= 0.0) {
                        String tt = room.getRoomType().trim().toLowerCase();
                        switch (tt) {
                            case "single": pricePerNight = 1500; break;
                            case "double": pricePerNight = 2500; break;
                            case "deluxe": pricePerNight = 3000; break;
                            case "suite": pricePerNight = 4000; break;
                            default: pricePerNight = 1800; break;
                        }
                    }

                    double total = pricePerNight * nights * guestCount * 1.12;
                    priceLabel = new JLabel("Total: ₹" + String.format("%.2f", total));
                    card.setBackground(Color.WHITE);

                    card.addMouseListener(new java.awt.event.MouseAdapter() {
                        public void mouseEntered(java.awt.event.MouseEvent evt) { card.setBackground(Color.decode("#FFE0B2")); }
                        public void mouseExited(java.awt.event.MouseEvent evt) { card.setBackground(Color.WHITE); }
                        public void mouseClicked(java.awt.event.MouseEvent evt) {
                            String guestName = null;
                            boolean valid = false;
                            while (!valid) {
                                guestName = JOptionPane.showInputDialog(null, "Enter Guest Name:");
                                if (guestName == null) return;
                                else if (guestName.trim().isEmpty())
                                    JOptionPane.showMessageDialog(null, "Name cannot be empty!", "Error", JOptionPane.ERROR_MESSAGE);
                                else valid = true;
                            }

                            int reservationId = -1;
                            try {
                                reservationId = system.makeReservation(hotel.getName(), guestName, checkIn, checkOut, guestCount, room.getRoomType());
                            } catch (Throwable t) {
                                t.printStackTrace();
                                reservationId = -1;
                            }

                            if (reservationId > 0) {
                                updateReservations();
                                refreshAvailableRooms(checkIn, checkOut);
                                showBookingMessage("Booking Successful for " + guestName + "!");
                                String inv = String.format("Reservation ID: %d\nGuest: %s\nRoom: %d (%s)\nCheck-in: %s\nCheck-out: %s\nTotal: ₹%.2f",
                                        reservationId,
                                        guestName,
                                        room.getRoomNumber(),
                                        room.getRoomType(),
                                        room.getCheckInDate(),
                                        room.getCheckOutDate(),
                                        room.getTotalAmount());
                                JOptionPane.showMessageDialog(null, inv, "Invoice (saved to file)", JOptionPane.INFORMATION_MESSAGE);
                            } else {
                                JOptionPane.showMessageDialog(null, "Booking failed. Room might be reserved by another user or DB error occurred.", "Error", JOptionPane.ERROR_MESSAGE);
                            }
                        }
                    });
                }

                card.add(Box.createVerticalStrut(4));
                card.add(roomNo);
                card.add(type);
                card.add(Box.createVerticalStrut(6));
                card.add(priceLabel);

                availableRoomsPanel.add(card);
            }
        }

        availableRoomsPanel.revalidate();
        availableRoomsPanel.repaint();
    }

    // update reservations list shown at bottom
    private void updateReservations() {
        reservationsPanel.removeAll();
        List<Room> booked;
        try {
            booked = system.getAllBookedRooms();
        } catch (Throwable t) {
            // fallback: iterate hotels
            List<Room> tmp = new ArrayList<>();
            for (Hotel h : safeGetHotels()) {
                for (Room r : h.getRooms()) if (r.isBooked()) tmp.add(r);
            }
            booked = tmp;
        }

        if (booked.isEmpty()) {
            reservationsPanel.add(new JLabel("No reservations yet."));
        } else {
            for (Room r : booked) {
                JLabel lbl = new JLabel(r.toString());
                lbl.setBorder(BorderFactory.createEmptyBorder(4,4,4,4));
                reservationsPanel.add(lbl);
            }
        }

        reservationsPanel.revalidate();
        reservationsPanel.repaint();
    }

    private void showBookingMessage(String msgText) {
        JLabel msg = new JLabel(msgText);
        msg.setForeground(Color.GREEN.darker());
        msg.setFont(new Font("Arial", Font.BOLD, 14));
        reservationsPanel.add(msg);
        reservationsPanel.revalidate();
        reservationsPanel.repaint();

        new javax.swing.Timer(2000, e -> {
            reservationsPanel.remove(msg);
            reservationsPanel.revalidate();
            reservationsPanel.repaint();
        }) {{ setRepeats(false); }}.start();
    }

    private void styleButton(JButton btn, String colorNormal, String colorHover) {
        btn.setFocusPainted(false);
        btn.setBackground(Color.decode(colorNormal));
        btn.setForeground(Color.WHITE);
        btn.setCursor(new Cursor(Cursor.HAND_CURSOR));
        btn.setBorder(BorderFactory.createLineBorder(Color.decode("#333333"), 1, true));
        btn.addMouseListener(new MouseAdapter() {
            public void mouseEntered(MouseEvent e) { btn.setBackground(Color.decode(colorHover)); }
            public void mouseExited(MouseEvent e) { btn.setBackground(Color.decode(colorNormal)); }
        });
    }

    public static void main(String[] args) {
        ReservationSystem system = new ReservationSystem();
        SwingUtilities.invokeLater(() -> new EZResGUI(system));
    }
}
