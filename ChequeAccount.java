import java.math.BigDecimal;
import java.time.LocalDate;

public class ChequeAccount extends Account implements Withdrawable {
    private final Employer employer;

    public ChequeAccount(long number, String customer, String branch, LocalDate opened,
                         BigDecimal balance, Employer employer) {
        super(number, customer, branch, opened, balance, null);
        this.employer = employer;
    }

    public Employer getEmployer() { return employer; }

    @Override
    public void withdraw(BigDecimal amount) { debit(amount); }

    @Override
    public boolean canWithdraw(BigDecimal amount) { return hasFunds(amount); }

    @Override
    public String getAccountType() { return "Cheque"; }
}
