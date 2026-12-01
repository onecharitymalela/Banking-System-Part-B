import java.util.Locale;

public class LoginController {
    private final Database database;

    public LoginController(Database database) {
        this.database = database;
    }

    public Customer login(String email, String password) {
        String normalized = email.trim().toLowerCase(Locale.ROOT);
        Customer customer = database.transaction(dao -> dao.login(normalized, password));
        if (customer == null) {
            throw new IllegalArgumentException("Email or password is incorrect.");
        }
        return customer;
    }

    public void register(String id, String first, String last, String address, String phone,
                         String email, String nextOfKin, String password) {
        String normalized = required(email, "Email", 160).toLowerCase(Locale.ROOT);
        if (!normalized.matches("[^ @]+@[^ @]+\\.[^ @]+")) {
            throw new IllegalArgumentException("Enter a valid email address.");
        }
        if (password.length() < 8 || password.length() > 128) {
            throw new IllegalArgumentException("Use a password with 8 to 128 characters.");
        }
        Customer customer = new Customer(required(id, "Customer ID", 40),
            required(first, "First name", 80), required(last, "Surname", 80),
            required(address, "Address", 250), required(phone, "Phone", 40), normalized,
            required(nextOfKin, "Next of kin", 160), "CUSTOMER");
        String hash = Passwords.hash(password);
        database.transaction(dao -> {
            dao.addCustomer(customer, hash);
            return null;
        });
    }

    static String required(String value, String name, int max) {
        if (value == null || value.isBlank() || value.trim().length() > max) {
            throw new IllegalArgumentException(name + " is required (maximum " + max + " characters).");
        }
        return value.trim();
    }
}
