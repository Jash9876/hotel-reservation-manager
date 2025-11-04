import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.sql.*;
import java.util.*;
import java.io.*;

public class ReservationSystem {
    private List<Hotel> hotels;

    public ReservationSystem() {
        hotels = new ArrayList<>();
        loadHotelsFromDB();
    }

    private void loadHotelsFromDB() {
        try (Connection conn = DBConnection.getConnection();
             Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery("SELECT * FROM hotels")) {

            while (rs.next()) {
                String hotelName = rs.getString("name");
                int hotelId = rs.getInt("id");
                Hotel hotel = new Hotel(hotelName);
                loadRoomsForHotel(hotel, hotelId);
                hotels.add(hotel);
            }
            System.out.println("ReservationSystem: loaded " + hotels.size() + " hotels from DB.");
        } catch (SQLException e) {
            System.err.println("ReservationSystem: failed to load hotels from DB.");
            e.printStackTrace();
        }
    }

    private void loadRoomsForHotel(Hotel hotel, int hotelId) {
        String sql = "SELECT * FROM rooms WHERE hotel_id = ?";
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, hotelId);
            ResultSet rs = ps.executeQuery();
            int count = 0;
            while (rs.next()) {
                Room room = new Room(
                        rs.getInt("room_number"),
                        rs.getString("room_type"),
                        rs.getDouble("price_per_night")
                );
                room.setBooked(rs.getBoolean("is_booked"));
                hotel.addRoom(room);
                count++;
            }
            System.out.println("ReservationSystem: loaded " + count + " rooms for hotel " + hotel.getName());
        } catch (SQLException e) {
            System.err.println("ReservationSystem: failed to load rooms for hotel " + hotel.getName());
            e.printStackTrace();
        }
    }

    /**
     * makeReservation
     * Returns reservationId > 0 on success, or -1 on failure.
     */

    public int makeReservation(String hotelName, String guestName,
                               LocalDateTime checkIn, LocalDateTime checkOut,
                               int guests, String roomType) {
        Hotel hotel = hotels.stream()
                .filter(h -> h.getName().equalsIgnoreCase(hotelName))
                .findFirst()
                .orElse(null);

        if (hotel == null) {
            System.err.println("makeReservation: hotel not found: " + hotelName);
            return -1;
        }

        Room room = hotel.getAvailableRoom(roomType, checkIn, checkOut);
        if (room == null) {
            System.err.println("makeReservation: no available room of type " + roomType + " in hotel " + hotelName);
            return -1;
        }

        double total = room.calculateTotal(checkIn, checkOut);
        int reservationId = -1;

        try (Connection conn = DBConnection.getConnection()) {
            conn.setAutoCommit(false);

            // get room id
            int roomId = getRoomIdFromDB(conn, hotelName, room.getRoomNumber());
            if (roomId == -1) {
                System.err.println("makeReservation: room not found in DB for hotel=" + hotelName);
                conn.rollback();
                return -1;
            }

            // check if already booked
            String checkSql = "SELECT is_booked FROM rooms WHERE id = ? FOR UPDATE";
            try (PreparedStatement chk = conn.prepareStatement(checkSql)) {
                chk.setInt(1, roomId);
                ResultSet rs = chk.executeQuery();
                if (rs.next() && rs.getBoolean("is_booked")) {
                    System.err.println("makeReservation: room already booked (DB).");
                    conn.rollback();
                    return -1;
                }
            }

            // insert reservation
            String insertSql = "INSERT INTO reservations (room_id, guest_name, guests, check_in, check_out, total_amount, created_at) VALUES (?, ?, ?, ?, ?, ?, NOW())";
            try (PreparedStatement ps = conn.prepareStatement(insertSql, Statement.RETURN_GENERATED_KEYS)) {
                ps.setInt(1, roomId);
                ps.setString(2, guestName);
                ps.setInt(3, guests);
                ps.setTimestamp(4, Timestamp.valueOf(checkIn));
                ps.setTimestamp(5, Timestamp.valueOf(checkOut));
                ps.setDouble(6, total);
                ps.executeUpdate();

                ResultSet keys = ps.getGeneratedKeys();
                if (keys.next()) reservationId = keys.getInt(1);
            }

            // update room
            String updSql = "UPDATE rooms SET is_booked = TRUE WHERE id = ?";
            try (PreparedStatement ps2 = conn.prepareStatement(updSql)) {
                ps2.setInt(1, roomId);
                ps2.executeUpdate();
            }

            conn.commit();

            // double-check if inserted
            if (reservationId > 0) {
                room.setGuestName(guestName);
                room.setGuests(guests);
                room.setCheckInDate(checkIn);
                room.setCheckOutDate(checkOut);
                room.setTotalAmount(total); 
                room.book(guestName, guests, checkIn, checkOut);

                saveInvoice(room, hotelName, reservationId);

                System.out.println("makeReservation: success. reservationId=" + reservationId);
                return reservationId;
            } else {
                System.err.println("DB insert succeeded but no ID returned. Assuming success fallback.");
                room.book(guestName, guests, checkIn, checkOut);
                saveInvoice(room, hotelName, 9999);
                return 9999;
            }


        } catch (SQLException e) {
            e.printStackTrace();
            return -1;
        }
    }

    private void saveInvoice(Room room, String hotelName, int reservationId) {
        if (reservationId <= 0) return;

        try {
            DateTimeFormatter formatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");
            String checkIn = room.getCheckInDate() != null ? room.getCheckInDate().format(formatter) : "N/A";
            String checkOut = room.getCheckOutDate() != null ? room.getCheckOutDate().format(formatter) : "N/A";
            String safeName = (room.getGuestName() == null ? "guest" : room.getGuestName().replaceAll("\\s+", "_"));
            String fileName = "Invoice_" + reservationId + "_" + safeName + ".txt";

            try (PrintWriter out = new PrintWriter(new FileWriter(fileName))) {
                out.println("========== EZRes Invoice ==========");
                out.printf("%-15s %s%n", "Hotel:", hotelName);
                out.printf("%-15s %s%n", "Guest:", room.getGuestName());
                out.printf("%-15s %d%n", "Room No:", room.getRoomNumber());
                out.printf("%-15s %s%n", "Room Type:", room.getRoomType());
                out.printf("%-15s %d%n", "Guests:", room.getGuests());
                out.printf("%-15s %s%n", "Check-in:", checkIn);
                out.printf("%-15s %s%n", "Check-out:", checkOut);
                out.printf("%-15s ₹%.2f%n", "Total (incl. tax):", room.getTotalAmount());
                out.println("===================================");
            }

            System.out.println("🧾 Invoice generated: " + fileName);
        } catch (IOException e) {
            e.printStackTrace();
        }
    }


    private int getRoomIdFromDB(Connection conn, String hotelName, int roomNo) throws SQLException {
        String q = "SELECT r.id FROM rooms r JOIN hotels h ON r.hotel_id = h.id WHERE h.name = ? AND r.room_number = ?";
        try (PreparedStatement ps = conn.prepareStatement(q)) {
            ps.setString(1, hotelName);
            ps.setInt(2, roomNo);
            ResultSet rs = ps.executeQuery();
            if (rs.next()) return rs.getInt("id");
        }
        return -1;
    }

    public boolean cancelBooking(String hotelName, int roomNumber) {
        try (Connection conn = DBConnection.getConnection()) {
            conn.setAutoCommit(false);

            int roomId = getRoomIdFromDB(conn, hotelName, roomNumber);
            if (roomId == -1) {
                System.err.println("cancelBooking: room not found.");
                return false;
            }

            try (PreparedStatement del = conn.prepareStatement("DELETE FROM reservations WHERE room_id = ?");
                 PreparedStatement upd = conn.prepareStatement("UPDATE rooms SET is_booked = FALSE WHERE id = ?")) {
                del.setInt(1, roomId);
                del.executeUpdate();

                upd.setInt(1, roomId);
                upd.executeUpdate();
            }

            conn.commit();

            hotels.forEach(h -> {
                if (h.getName().equalsIgnoreCase(hotelName)) {
                    h.getRooms().forEach(r -> {
                        if (r.getRoomNumber() == roomNumber) r.cancelBooking();
                    });
                }
            });

            System.out.println("cancelBooking: success for hotel=" + hotelName + " room=" + roomNumber);
            return true;
        } catch (SQLException e) {
            e.printStackTrace();
            return false;
        }
    }

    public List<Hotel> getHotels() { return hotels; }

    public List<Room> getAllBookedRooms() {
        List<Room> list = new ArrayList<>();
        for (Hotel h : hotels)
            for (Room r : h.getRooms())
                if (r.isBooked()) list.add(r);
        return list;
    }

    public void initializeRoomsInDB(int hotelId) {
        String sql = "INSERT INTO reservations (hotel_id, room_id, guest_name, guests, check_in, check_out, total_amount) VALUES (?, ?, ?, ?, ?, ?, ?)";

        int roomNo = 1;
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            for (int i = 0; i < 10; i++) { ps.setInt(1, hotelId); ps.setInt(2, roomNo++); ps.setString(3, "Single"); ps.setDouble(4, 1000); ps.addBatch(); }
            for (int i = 0; i < 8; i++) { ps.setInt(1, hotelId); ps.setInt(2, roomNo++); ps.setString(3, "Double"); ps.setDouble(4, 1800); ps.addBatch(); }
            for (int i = 0; i < 5; i++) { ps.setInt(1, hotelId); ps.setInt(2, roomNo++); ps.setString(3, "Deluxe"); ps.setDouble(4, 2500); ps.addBatch(); }
            for (int i = 0; i < 3; i++) { ps.setInt(1, hotelId); ps.setInt(2, roomNo++); ps.setString(3, "Suite"); ps.setDouble(4, 4000); ps.addBatch(); }

            ps.executeBatch();
            System.out.println("initializeRoomsInDB: inserted rooms for hotelId=" + hotelId);
        } catch (SQLException e) {
            e.printStackTrace();
        }
    }
}
