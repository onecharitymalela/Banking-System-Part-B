import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;

public class SavingsAccount extends Account implements InterestBearing {
    public SavingsAccount(long number, String customer, String branch, LocalDate opened,
                          BigDecimal balance, YearMonth lastPaid) {
        super(number, customer, branch, opened, balance, lastPaid);
    }

    @Override
    public BigDecimal calculateInterest() { return interest("0.0005"); }

    @Override
    public void payInterest(YearMonth month) { applyInterest(month, calculateInterest()); }

    @Override
    public String getAccountType() { return "Savings"; }
}
