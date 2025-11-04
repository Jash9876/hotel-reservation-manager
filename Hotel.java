import java.time.LocalDateTime;
import java.util.*;

public class Hotel {
    private String name;
    private List<Room> rooms;

    public Hotel(String name) {
        this.name = name;
        this.rooms = new ArrayList<>();
    }

    public String getName() {
        return name;
    }

    public List<Room> getRooms() {
        return rooms;
    }

    public void addRoom(Room room) {
        rooms.add(room);
    }

    // Used by ReservationSystem
    public Room getAvailableRoom(String type, LocalDateTime checkIn, LocalDateTime checkOut) {
        for (Room r : rooms) {
            if (r.getRoomType().equalsIgnoreCase(type) && !r.isBooked()) {
                return r;
            }
        }
        return null;
    }
}
