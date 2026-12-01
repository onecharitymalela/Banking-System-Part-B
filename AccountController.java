import java.math.BigDecimal;
import java.sql.SQLException;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.util.List;

public class AccountController {
    private final Database database;
    private final Customer user;
    private final Clock clock;
    private String owner;

    public AccountController(Database database, Customer user) {
        this(database, user, Clock.systemDefaultZone());
    }

    AccountController(Database database, Customer user, Clock clock) {
        this.database = database;
        this.user = user;
        this.clock = clock;
        owner = isTeller() ? null : user.customerID();
    }

    public boolean isTeller() { return "TELLER".equals(user.role()); }
    public String name() { return user.fullName(); }

    public Customer selectCustomer(String id) {
        requireTeller();
        Customer customer = database.transaction(dao -> dao.findCustomer(id.trim()));
        if (customer == null || !"CUSTOMER".equals(customer.role())) {
            throw new IllegalArgumentException("Customer ID was not found.");
        }
        owner = customer.customerID();
        return customer;
    }

    private void requireTeller() {
        if (!isTeller()) {
            throw new IllegalArgumentException("Bank teller access is required.");
        }
    }

    private String owner() {
        if (owner == null) {
            throw new IllegalArgumentException("Find a customer first.");
        }
        return owner;
    }

    public long open(String type, String branch, String initial, String income,
                     String company, String companyAddress) {
        String customer = owner();
        String accountBranch = LoginController.required(branch, "Branch", 100);
        BigDecimal amount = money(initial);
        if (amount.signum() < 0) {
            throw new IllegalArgumentException("The opening deposit cannot be negative.");
        }
        Employer employer = null;
        switch (type) {
            case "Savings" -> LoginController.required(income, "Source of income", 160);
            case "Investment" -> {
                if (amount.compareTo(InvestmentAccount.MIN_DEPOSIT) < 0) {
                    throw new IllegalArgumentException("Investment requires an opening deposit of BWP 500.00.");
                }
            }
            case "Cheque" -> employer = new Employer(LoginController.required(company, "Employer", 160),
                LoginController.required(companyAddress, "Employer address", 250));
            default -> throw new IllegalArgumentException("Select an account type.");
        }
        Employer details = employer;
        return database.transaction(dao -> {
            long number = dao.addAccount(customer, type, accountBranch, LocalDate.now(clock), details);
            if (amount.signum() > 0) {
                Account account = dao.account(customer, number);
                account.deposit(amount);
                record(dao, account, "Opening deposit", amount, "");
            }
            return number;
        });
    }

    public List<Account> accounts() {
        if (owner == null) {
            return List.of();
        }
        return database.transaction(dao -> {
            List<Account> accounts = dao.accounts(owner);
            for (int index = 0; index < accounts.size(); index++) {
                Account account = dao.account(owner, accounts.get(index).getAccountNumber());
                settle(dao, account);
                accounts.set(index, account);
            }
            return accounts;
        });
    }

    public void deposit(long number, String input, String note) {
        BigDecimal amount = money(input);
        String details = note == null ? "" : note.trim();
        if (details.length() > 250) {
            throw new IllegalArgumentException("Use a note of up to 250 characters.");
        }
        database.transaction(dao -> {
            Account account = active(dao, number);
            account.deposit(amount, details);
            record(dao, account, "Deposit", amount, details);
            return null;
        });
    }

    public void withdraw(long number, String input) {
        BigDecimal amount = money(input);
        database.transaction(dao -> {
            Account account = active(dao, number);
            withdrawal(account).withdraw(amount);
            record(dao, account, "Withdrawal", amount, "");
            return null;
        });
    }

    public void transfer(long source, long target, String input) {
        if (source == target) {
            throw new IllegalArgumentException("Select a different destination account.");
        }
        BigDecimal amount = money(input);
        database.transaction(dao -> {
            Account lower = active(dao, Math.min(source, target));
            Account higher = active(dao, Math.max(source, target));
            Account from = source < target ? lower : higher;
            Account to = source < target ? higher : lower;
            withdrawal(from).withdraw(amount);
            to.deposit(amount);
            record(dao, from, "Transfer out", amount, "To " + target);
            record(dao, to, "Transfer in", amount, "From " + source);
            return null;
        });
    }

    public List<Transaction> history(long number) {
        return database.transaction(dao -> {
            active(dao, number);
            return dao.history(number);
        });
    }

    public BigDecimal estimateInterest(long number) {
        return database.transaction(dao -> {
            Account account = active(dao, number);
            if (account instanceof InterestBearing bearing) {
                return bearing.calculateInterest();
            }
            throw new IllegalArgumentException("Cheque accounts do not earn monthly interest.");
        });
    }

    public void updateBranch(long number, String branch) {
        requireTeller();
        String value = LoginController.required(branch, "Branch", 100);
        database.transaction(dao -> {
            dao.updateBranch(active(dao, number), value);
            return null;
        });
    }

    public void close(long number) {
        database.transaction(dao -> {
            Account account = active(dao, number);
            if (!"Cheque".equals(account.getAccountType())) {
                throw new IllegalArgumentException("Only cheque accounts can be closed here.");
            }
            if (account.getBalance().signum() != 0) {
                throw new IllegalArgumentException("Withdraw the remaining balance before closing.");
            }
            dao.close(account);
            return null;
        });
    }

    private void settle(BankDAO dao, Account account) throws SQLException {
        if (!(account instanceof InterestBearing bearing)) {
            return;
        }
        YearMonth current = YearMonth.now(clock);
        YearMonth next = account.getLastPaid() == null ? YearMonth.from(account.getDateOpened())
            : account.getLastPaid().plusMonths(1);
        while (next.isBefore(current)) {
            BigDecimal amount = bearing.calculateInterest();
            bearing.payInterest(next);
            dao.save(account);
            if (amount.signum() > 0) {
                dao.record(account, "Interest", amount, LocalDateTime.now(clock), "For " + next);
            }
            next = next.plusMonths(1);
        }
    }

    private Account active(BankDAO dao, long number) throws SQLException {
        Account account = dao.account(owner(), number);
        settle(dao, account);
        return account;
    }

    private void record(BankDAO dao, Account account, String type, BigDecimal amount,
                        String note) throws SQLException {
        dao.save(account);
        dao.record(account, type, amount, LocalDateTime.now(clock), note);
    }

    private Withdrawable withdrawal(Account account) {
        if (account instanceof Withdrawable withdrawable) {
            return withdrawable;
        }
        throw new IllegalArgumentException("Savings accounts do not allow withdrawals or outgoing transfers.");
    }

    private BigDecimal money(String input) {
        if (input == null || !input.trim().matches("-?\\d{1,12}(\\.\\d{1,2})?")) {
            throw new IllegalArgumentException("Enter a BWP amount with up to two decimal places.");
        }
        return new BigDecimal(input.trim()).setScale(2);
    }
}
