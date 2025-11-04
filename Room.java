import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;

public class Room {
    private int roomNumber;
    private String roomType;
    private double pricePerNight;
    private boolean booked;
    private String guestName;
    private int guests;
    private LocalDateTime checkInDate;
    private LocalDateTime checkOutDate;
    private double totalAmount;

    public Room(int roomNumber, String roomType, double pricePerNight) {
        this.roomNumber = roomNumber;
        this.roomType = roomType;
        this.pricePerNight = pricePerNight;
        this.booked = false;
    }

    public int getRoomNumber() { return roomNumber; }
    public String getRoomType() { return roomType; }
    public double getPricePerNight() { return pricePerNight; }
    public boolean isBooked() { return booked; }
    public String getGuestName() { return guestName; }
    public int getGuests() { return guests; }
    public LocalDateTime getCheckInDate() { return checkInDate; }
    public LocalDateTime getCheckOutDate() { return checkOutDate; }
    public void setGuestName(String guestName) {
    this.guestName = guestName;
}

public void setGuests(int guests) {
    this.guests = guests;
}

public void setCheckInDate(LocalDateTime checkInDate) {
    this.checkInDate = checkInDate;
}

public void setCheckOutDate(LocalDateTime checkOutDate) {
    this.checkOutDate = checkOutDate;
}

public void setTotalAmount(double totalAmount) {
    this.totalAmount = totalAmount;
}

    public void setBooked(boolean booked) { this.booked = booked; }

    public void book(String guestName, int guests, LocalDateTime checkIn, LocalDateTime checkOut) {
        this.booked = true;
        this.guestName = guestName;
        this.guests = guests;
        this.checkInDate = checkIn;
        this.checkOutDate = checkOut;
    }

    public void cancelBooking() {
        this.booked = false;
        this.guestName = null;
        this.guests = 0;
        this.checkInDate = null;
        this.checkOutDate = null;
    }

    public double calculateTotal(LocalDateTime checkIn, LocalDateTime checkOut) {
        long nights = ChronoUnit.DAYS.between(checkIn, checkOut);
        if (nights <= 0) nights = 1;
        double total = nights * pricePerNight;
        return total + total * 0.12; 
    }

    public double getTotalAmount() {
        if (checkInDate == null || checkOutDate == null) return 0;
        return calculateTotal(checkInDate, checkOutDate);
    }

    // check if room is available for given date range
    public boolean isAvailable(LocalDateTime checkIn, LocalDateTime checkOut) {
        if (!booked) return true;
        return checkOut.isBefore(checkInDate) || checkIn.isAfter(checkOutDate);
    }
}
