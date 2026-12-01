import java.math.BigDecimal;
import java.time.YearMonth;

public interface InterestBearing {
    BigDecimal calculateInterest();
    void payInterest(YearMonth month);
}
