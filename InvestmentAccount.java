import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;

public class InvestmentAccount extends Account implements InterestBearing, Withdrawable {
    public static final BigDecimal MIN_DEPOSIT = new BigDecimal("500.00");

    public InvestmentAccount(long number, String customer, String branch, LocalDate opened,
                             BigDecimal balance, YearMonth lastPaid) {
        super(number, customer, branch, opened, balance, lastPaid);
    }

    @Override
    public BigDecimal calculateInterest() { return interest("0.05"); }

    @Override
    public void payInterest(YearMonth month) { applyInterest(month, calculateInterest()); }

    @Override
    public void withdraw(BigDecimal amount) { debit(amount); }

    @Override
    public boolean canWithdraw(BigDecimal amount) { return hasFunds(amount); }

    @Override
    public String getAccountType() { return "Investment"; }
}
