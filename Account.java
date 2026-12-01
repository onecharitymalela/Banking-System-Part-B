import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.YearMonth;

public abstract class Account {
    private final long accountNumber;
    private final String customerID;
    private final String branch;
    private final LocalDate dateOpened;
    private BigDecimal balance;
    private YearMonth lastPaid;

    protected Account(long accountNumber, String customerID, String branch,
                      LocalDate dateOpened, BigDecimal balance, YearMonth lastPaid) {
        this.accountNumber = accountNumber;
        this.customerID = customerID;
        this.branch = branch;
        this.dateOpened = dateOpened;
        this.balance = balance;
        this.lastPaid = lastPaid;
    }

    public void deposit(BigDecimal amount) {
        deposit(amount, "");
    }

    public void deposit(BigDecimal amount, String note) {
        requirePositive(amount);
        credit(amount);
    }

    protected void credit(BigDecimal amount) {
        BigDecimal result = balance.add(amount);
        if (result.compareTo(new BigDecimal("999999999999.99")) > 0) {
            throw new IllegalArgumentException("The balance limit would be exceeded.");
        }
        balance = result;
    }

    protected void debit(BigDecimal amount) {
        requirePositive(amount);
        if (!hasFunds(amount)) {
            throw new IllegalArgumentException("Insufficient funds.");
        }
        balance = balance.subtract(amount);
    }

    protected boolean hasFunds(BigDecimal amount) {
        return amount != null && amount.signum() > 0 && balance.compareTo(amount) >= 0;
    }

    public static void requirePositive(BigDecimal amount) {
        if (amount == null || amount.signum() <= 0 || amount.scale() > 2) {
            throw new IllegalArgumentException("Enter a positive amount with up to two decimal places.");
        }
    }

    protected BigDecimal interest(String rate) {
        return balance.multiply(new BigDecimal(rate)).setScale(2, RoundingMode.HALF_UP);
    }

    protected void applyInterest(YearMonth month, BigDecimal amount) {
        if (month.isBefore(YearMonth.from(dateOpened)) ||
            (lastPaid != null && !month.isAfter(lastPaid))) {
            throw new IllegalArgumentException("Interest is already settled for that month.");
        }
        credit(amount);
        lastPaid = month;
    }

    public long getAccountNumber() { return accountNumber; }
    public String getCustomerID() { return customerID; }
    public String getBranch() { return branch; }
    public LocalDate getDateOpened() { return dateOpened; }
    public BigDecimal getBalance() { return balance; }
    public YearMonth getLastPaid() { return lastPaid; }
    public abstract String getAccountType();
}
