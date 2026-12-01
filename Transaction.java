import java.math.BigDecimal;
import java.time.LocalDateTime;

public record Transaction(String transactionID, String type, BigDecimal amount,
                          BigDecimal balanceAfter, LocalDateTime date, String note) {
}
