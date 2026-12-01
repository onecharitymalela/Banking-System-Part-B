import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.atomic.AtomicReference;
import javafx.application.Platform;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ComboBox;
import javafx.scene.control.DialogPane;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.stage.Stage;
import javafx.stage.Window;

public class BankingIntegrationTest {
    public static void main(String[] args) throws Exception {
        Path folder = Files.createTempDirectory("banking-test-");
        Path location = folder.resolve("test");
        String url = "jdbc:h2:file:" + location.toAbsolutePath();
        try {
            Database database = new Database(url);
            DemoData.load(database);
            LoginController login = new LoginController(database);
            login.register("TEST01", "Test", "Customer", "Gaborone", "70000001",
                "test@demo.test", "Test Contact", "Testing2026");
            rejects(() -> login.login("test@demo.test", "incorrect"), "incorrect");
            Customer user = login.login("test@demo.test", "Testing2026");
            AccountController january = new AccountController(database, user, clock("2026-01-15"));
            rejects(() -> january.open("Investment", "Main", "499.99", "", "", ""), "500.00");
            rejects(() -> january.open("Cheque", "Main", "0", "", "", ""), "Employer");
            rejects(() -> january.open("Savings", "Main", "0", "", "", ""), "Source of income");
            long savings = january.open("Savings", "Main", "1000", "Salary", "", "");
            long investment = january.open("Investment", "Main", "500", "", "", "");
            long cheque = january.open("Cheque", "Main", "0", "", "Demo Ltd", "Gaborone");
            rejects(() -> january.deposit(savings, "0", ""), "positive");
            rejects(() -> january.withdraw(savings, "10"), "Savings");
            rejects(() -> january.withdraw(investment, "510"), "Insufficient");
            rejects(() -> january.transfer(investment, Long.MAX_VALUE, "10"), "active account");
            checkBalance(database, user, investment, "500.00");
            january.transfer(investment, savings, "100");
            january.close(cheque);
            check(january.accounts().size() == 2, "Closed account should disappear");
            rejects(() -> january.updateBranch(savings, "Other"), "teller");
            Customer teller = login.login("teller@demo.test", "Teller2026");
            AccountController staff = new AccountController(database, teller, clock("2026-01-15"));
            staff.selectCustomer("TEST01");
            staff.updateBranch(savings, "North");
            check(staff.history(savings).size() == 2, "Teller can view the statement");
            AccountController other = new AccountController(database, login.login("customer10@demo.test",
                "Demo2026"), clock("2026-01-15"));
            rejects(() -> other.deposit(savings, "10", ""), "active account");

            Database reopened = new Database(url);
            AccountController february = new AccountController(reopened, user, clock("2026-02-01"));
            february.accounts();
            february.accounts();
            checkBalance(reopened, user, savings, "1100.55");
            checkBalance(reopened, user, investment, "420.00");
            check(february.history(investment).stream().filter(
                entry -> "Interest".equals(entry.type())).count() == 1, "One January interest entry");
            check(february.accounts().get(0).getBranch().equals("North"), "Branch persisted");
            System.out.println("PASS: model, controller and H2 persistence");

            checkGui(reopened, user, savings);
            checkBalance(new Database(url), user, savings, "1125.55");
            System.out.println("PASS: JavaFX sign-in and deposit with persisted balance and visible history");
        } finally {
            Files.deleteIfExists(folder.resolve("test.mv.db"));
            Files.deleteIfExists(folder.resolve("test.trace.db"));
            Files.deleteIfExists(folder);
        }
    }

    private static void checkGui(Database database, Customer user, long savings) throws Exception {
        AtomicReference<Throwable> failure = new AtomicReference<>();
        CountDownLatch done = new CountDownLatch(1);
        Platform.startup(() -> {});
        Platform.runLater(() -> {
            Stage stage = new Stage();
            try {
                LoginController login = new LoginController(database);
                LoginView view = new LoginView(login, signedIn -> stage.getScene().setRoot(
                    new AccountView(new AccountController(database, signedIn, clock("2026-02-01")),
                        login, () -> {}).content()));
                stage.setScene(new Scene(view.content(), 1040, 720));
                stage.getScene().getStylesheets().add(
                    BankingApp.class.getResource("/banking.css").toExternalForm());
                stage.show();
                Parent loginRoot = stage.getScene().getRoot();
                ((TextField) loginRoot.lookup("#email")).setText(user.email());
                ((TextField) loginRoot.lookup("#password")).setText("Testing2026");
                ((Button) loginRoot.lookup("#signIn")).fire();
                Parent dashboard = stage.getScene().getRoot();
                dashboard.applyCss();
                dashboard.layout();
                ComboBox<?> accounts = (ComboBox<?>) dashboard.lookup(".combo-box");
                check(((Account) accounts.getValue()).getAccountNumber() == savings, "Savings selected");

                Platform.runLater(() -> {
                    Window dialogWindow = null;
                    try {
                        dialogWindow = Window.getWindows().stream().filter(window -> window != stage)
                            .filter(window -> window.getScene().getRoot() instanceof DialogPane)
                            .findFirst().orElseThrow();
                        DialogPane dialog = (DialogPane) dialogWindow.getScene().getRoot();
                        TextField amount = (TextField) dialog.lookup(".text-field");
                        amount.setText("25");
                        Button confirm = (Button) dialog.getButtonTypes().stream()
                            .filter(type -> type.getButtonData() == ButtonBar.ButtonData.OK_DONE)
                            .map(dialog::lookupButton).findFirst().orElseThrow();
                        confirm.fire();
                        check(!dialogWindow.isShowing(), "Deposit dialog confirmed");
                    } catch (Throwable exception) {
                        failure.set(exception);
                        if (dialogWindow != null) {
                            dialogWindow.hide();
                        } else {
                            for (Window window : Window.getWindows().toArray(Window[]::new)) {
                                if (window != stage) {
                                    window.hide();
                                }
                            }
                        }
                    }
                });
                Button deposit = dashboard.lookupAll(".button").stream()
                    .filter(Button.class::isInstance).map(Button.class::cast)
                    .filter(button -> button.getText().equals("Deposit")).findFirst().orElseThrow();
                deposit.fire();
                TableView<?> history = (TableView<?>) dashboard.lookup(".table-view");
                Transaction latest = (Transaction) history.getItems().get(0);
                check("Deposit".equals(latest.type()), "Deposit visible in history");
                check(latest.amount().compareTo(new BigDecimal("25.00")) == 0, "Deposit amount visible");
            } catch (Throwable exception) {
                failure.compareAndSet(null, exception);
            } finally {
                stage.close();
                done.countDown();
            }
        });
        try {
            if (!done.await(45, java.util.concurrent.TimeUnit.SECONDS)) {
                throw new AssertionError("JavaFX test timed out");
            }
            if (failure.get() != null) {
                throw new AssertionError("JavaFX user flow failed", failure.get());
            }
        } finally {
            Platform.exit();
        }
    }

    private static Clock clock(String date) {
        return Clock.fixed(Instant.parse(date + "T12:00:00Z"), ZoneOffset.UTC);
    }

    private static void checkBalance(Database database, Customer user, long number, String expected) {
        BigDecimal value = database.transaction(dao -> dao.account(user.customerID(), number).getBalance());
        check(value.compareTo(new BigDecimal(expected)) == 0, "Expected " + expected + " but found " + value);
    }

    private static void rejects(Runnable operation, String message) {
        try {
            operation.run();
            throw new AssertionError("Expected rejection: " + message);
        } catch (IllegalArgumentException exception) {
            check(exception.getMessage().contains(message), exception.getMessage());
        }
    }

    private static void check(boolean result, String message) {
        if (!result) {
            throw new AssertionError(message);
        }
    }
}
