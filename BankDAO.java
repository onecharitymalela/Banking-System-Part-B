import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public class BankDAO {
    private final Connection connection;

    public BankDAO(Connection connection) {
        this.connection = connection;
    }

    public void addCustomer(Customer customer, String hash) throws SQLException {
        try (var query = connection.prepareStatement("INSERT INTO customers VALUES (?,?,?,?,?,?,?,?,?)")) {
            query.setString(1, customer.customerID());
            query.setString(2, customer.firstName());
            query.setString(3, customer.lastName());
            query.setString(4, customer.address());
            query.setString(5, customer.phoneNumber());
            query.setString(6, customer.email());
            query.setString(7, customer.nextOfKin());
            query.setString(8, hash);
            query.setString(9, customer.role());
            query.executeUpdate();
        }
    }

    public Customer login(String email, String password) throws SQLException {
        try (var query = connection.prepareStatement("SELECT * FROM customers WHERE email=?")) {
            query.setString(1, email);
            try (var rows = query.executeQuery()) {
                if (rows.next() && Passwords.matches(password, rows.getString("password_hash"))) {
                    return readCustomer(rows);
                }
            }
        }
        return null;
    }

    public Customer findCustomer(String id) throws SQLException {
        try (var query = connection.prepareStatement("SELECT * FROM customers WHERE customer_id=?")) {
            query.setString(1, id);
            try (var rows = query.executeQuery()) {
                return rows.next() ? readCustomer(rows) : null;
            }
        }
    }

    private Customer readCustomer(ResultSet row) throws SQLException {
        return new Customer(row.getString("customer_id"), row.getString("first_name"),
            row.getString("last_name"), row.getString("address"), row.getString("phone"),
            row.getString("email"), row.getString("next_of_kin"), row.getString("role"));
    }

    public long addAccount(String owner, String type, String branch, LocalDate opened, Employer employer)
            throws SQLException {
        String sql = """
            INSERT INTO accounts (customer_id, account_type, branch, opened, balance, employer_name,
                                  employer_address) VALUES (?,?,?,?,0,?,?)
            """;
        try (var query = connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            query.setString(1, owner);
            query.setString(2, type);
            query.setString(3, branch);
            query.setObject(4, opened);
            query.setString(5, employer == null ? null : employer.companyName());
            query.setString(6, employer == null ? null : employer.address());
            query.executeUpdate();
            try (var keys = query.getGeneratedKeys()) {
                keys.next();
                return keys.getLong(1);
            }
        }
    }

    public List<Account> accounts(String owner) throws SQLException {
        List<Account> accounts = new ArrayList<>();
        try (var query = connection.prepareStatement("""
                SELECT * FROM accounts WHERE customer_id=? AND closed=FALSE ORDER BY account_number
                """)) {
            query.setString(1, owner);
            try (var rows = query.executeQuery()) {
                while (rows.next()) {
                    accounts.add(readAccount(rows));
                }
            }
        }
        return accounts;
    }

    public Account account(String owner, long number) throws SQLException {
        try (var query = connection.prepareStatement("""
                SELECT * FROM accounts WHERE customer_id=? AND account_number=? AND closed=FALSE FOR UPDATE
                """)) {
            query.setString(1, owner);
            query.setLong(2, number);
            try (var rows = query.executeQuery()) {
                if (rows.next()) {
                    return readAccount(rows);
                }
            }
        }
        throw new IllegalArgumentException("Select an active account.");
    }

    private Account readAccount(ResultSet row) throws SQLException {
        long number = row.getLong("account_number");
        String customer = row.getString("customer_id");
        String branch = row.getString("branch");
        LocalDate opened = row.getObject("opened", LocalDate.class);
        BigDecimal balance = row.getBigDecimal("balance");
        String paid = row.getString("last_paid");
        YearMonth lastPaid = paid == null ? null : YearMonth.parse(paid);
        return switch (row.getString("account_type")) {
            case "Savings" -> new SavingsAccount(number, customer, branch, opened, balance, lastPaid);
            case "Investment" -> new InvestmentAccount(number, customer, branch, opened, balance, lastPaid);
            case "Cheque" -> new ChequeAccount(number, customer, branch, opened, balance,
                new Employer(row.getString("employer_name"), row.getString("employer_address")));
            default -> throw new SQLException("Unknown account type.");
        };
    }

    public void save(Account account) throws SQLException {
        try (var query = connection.prepareStatement(
                "UPDATE accounts SET balance=?, last_paid=? WHERE account_number=?")) {
            query.setBigDecimal(1, account.getBalance());
            YearMonth lastPaid = account.getLastPaid();
            query.setString(2, lastPaid == null ? null : lastPaid.toString());
            query.setLong(3, account.getAccountNumber());
            query.executeUpdate();
        }
    }

    public void updateBranch(Account account, String branch) throws SQLException {
        try (var query = connection.prepareStatement("UPDATE accounts SET branch=? WHERE account_number=?")) {
            query.setString(1, branch);
            query.setLong(2, account.getAccountNumber());
            query.executeUpdate();
        }
    }

    public void close(Account account) throws SQLException {
        try (var query = connection.prepareStatement("UPDATE accounts SET closed=TRUE WHERE account_number=?")) {
            query.setLong(1, account.getAccountNumber());
            query.executeUpdate();
        }
    }

    public void record(Account account, String type, BigDecimal amount, LocalDateTime date,
                       String note) throws SQLException {
        try (var query = connection.prepareStatement("""
                INSERT INTO transactions (reference_no,account_number,entry_type,amount,
                                          balance_after,entry_date,note) VALUES (?,?,?,?,?,?,?)
                """)) {
            query.setString(1, UUID.randomUUID().toString());
            query.setLong(2, account.getAccountNumber());
            query.setString(3, type);
            query.setBigDecimal(4, amount);
            query.setBigDecimal(5, account.getBalance());
            query.setObject(6, date);
            query.setString(7, note);
            query.executeUpdate();
        }
    }

    public List<Transaction> history(long number) throws SQLException {
        List<Transaction> entries = new ArrayList<>();
        try (var query = connection.prepareStatement(
                "SELECT * FROM transactions WHERE account_number=? ORDER BY sequence_no DESC")) {
            query.setLong(1, number);
            try (var rows = query.executeQuery()) {
                while (rows.next()) {
                    entries.add(new Transaction(rows.getString("reference_no"), rows.getString("entry_type"),
                        rows.getBigDecimal("amount"), rows.getBigDecimal("balance_after"),
                        rows.getObject("entry_date", LocalDateTime.class), rows.getString("note")));
                }
            }
        }
        return entries;
    }
}
