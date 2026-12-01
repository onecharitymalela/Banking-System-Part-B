public record Employer(String companyName, String address) {
    public Employer {
        if (companyName == null || companyName.isBlank() || address == null || address.isBlank()) {
            throw new IllegalArgumentException("Enter the employer name and address.");
        }
    }

    public String getDetails() {
        return companyName + ", " + address;
    }
}
