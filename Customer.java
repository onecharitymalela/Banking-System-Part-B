public record Customer(String customerID, String firstName, String lastName,
                       String address, String phoneNumber, String email,
                       String nextOfKin, String role) {
    public String fullName() {
        return firstName + " " + lastName;
    }
}
