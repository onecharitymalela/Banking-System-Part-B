import java.math.BigDecimal;
import java.time.format.DateTimeFormatter;
import java.util.function.Function;
import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Parent;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

public class AccountView {
    private final AccountController controller;
    private final BorderPane root = new BorderPane();
    private final ComboBox<Account> accounts = new ComboBox<>();
    private final TableView<Transaction> history = new TableView<>();
    private final Label balance = new Label("—");
    private final Label branch = new Label("Select or open an account");
    private final Label status = new Label();

    public AccountView(AccountController controller, LoginController login, Runnable logout) {
        this.controller = controller;
        Label bank = new Label("Banking System");
        bank.getStyleClass().add("brand");
        Label name = new Label(controller.name() + (controller.isTeller() ? "  /  Teller" : ""));
        name.getStyleClass().add("header-name");
        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        HBox header = new HBox(16, bank, spacer, name, button("Sign out", logout));
        header.setAlignment(Pos.CENTER_LEFT);
        header.getStyleClass().add("header");
        root.setTop(header);

        Label title = new Label("Accounts");
        title.getStyleClass().add("title");
        accounts.setPromptText("Select an account");
        accounts.setPrefWidth(260);
        accounts.setCellFactory(list -> accountCell());
        accounts.setButtonCell(accountCell());
        accounts.setOnAction(event -> perform(this::showSelected));
        Button open = button("Open account", this::open);
        open.getStyleClass().add("primary");
        HBox selection = new HBox(12, accounts, open);
        selection.setAlignment(Pos.CENTER_LEFT);
        balance.getStyleClass().add("balance");
        branch.getStyleClass().add("muted");
        VBox summary = new VBox(5, new Label("Available balance"), balance, branch);
        summary.getStyleClass().add("balance-card");

        FlowPane actions = new FlowPane(8, 8, button("Deposit", () -> amountDialog("Deposit")),
            button("Withdraw", () -> amountDialog("Withdraw")), button("Transfer", this::transfer),
            button("Estimate interest", this::interest), button("Close cheque", this::close));
        if (controller.isTeller()) {
            actions.getChildren().add(button("Update branch", this::updateBranch));
        }
        Label historyTitle = new Label("Transaction history");
        historyTitle.getStyleClass().add("section-title");
        configureHistory();
        status.setWrapText(true);
        VBox body = new VBox(14, title);
        if (controller.isTeller()) {
            TextField id = new TextField();
            id.setPromptText("Customer ID");
            Button find = button("Find customer", () -> {
                Customer customer = controller.selectCustomer(id.getText());
                title.setText("Accounts for " + customer.fullName());
                refresh(0);
            });
            body.getChildren().add(new HBox(8, id, find, button("Register customer", () -> {
                if (Forms.register(root, login)) {
                    message("Customer registered.", false);
                }
            })));
        }
        body.getChildren().addAll(selection, summary, actions, historyTitle, history, status);
        body.setPadding(new Insets(24, 32, 24, 32));
        VBox.setVgrow(history, Priority.ALWAYS);
        root.setCenter(body);
        perform(() -> refresh(0));
    }

    public Parent content() { return root; }

    private void configureHistory() {
        history.setPlaceholder(new Label("No transactions to display"));
        history.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        history.setPrefHeight(190);
        history.getColumns().add(column("Date", entry -> entry.date().format(
            DateTimeFormatter.ofPattern("dd MMM yyyy HH:mm")), 155));
        history.getColumns().add(column("Type", Transaction::type, 115));
        history.getColumns().add(column("Amount", entry -> currency(entry.amount()), 110));
        history.getColumns().add(column("Balance", entry -> currency(entry.balanceAfter()), 110));
        history.getColumns().add(column("Reference", Transaction::transactionID, 190));
        history.getColumns().add(column("Note", Transaction::note, 130));
    }

    private TableColumn<Transaction, String> column(String title, Function<Transaction, String> text,
                                                     int width) {
        TableColumn<Transaction, String> column = new TableColumn<>(title);
        column.setPrefWidth(width);
        column.setCellValueFactory(info -> new ReadOnlyStringWrapper(text.apply(info.getValue())));
        return column;
    }

    private ListCell<Account> accountCell() {
        return new ListCell<>() {
            @Override
            protected void updateItem(Account account, boolean empty) {
                super.updateItem(account, empty);
                setText(empty || account == null ? null :
                    account.getAccountType() + "  ·  " + account.getAccountNumber());
            }
        };
    }

    private Button button(String label, Runnable action) {
        Button button = new Button(label);
        button.setOnAction(event -> perform(action));
        return button;
    }

    private void perform(Runnable action) {
        try {
            message("", false);
            action.run();
        } catch (RuntimeException exception) {
            message(exception.getMessage(), true);
        }
    }

    private void message(String message, boolean error) {
        status.setText(message);
        status.getStyleClass().setAll("label", error ? "error" : "success");
    }

    private void refresh(long number) {
        accounts.getItems().setAll(controller.accounts());
        Account selected = accounts.getItems().stream()
            .filter(account -> account.getAccountNumber() == number).findFirst().orElse(null);
        if (selected != null) {
            accounts.setValue(selected);
        } else {
            accounts.getSelectionModel().selectFirst();
            if (accounts.getItems().isEmpty()) {
                accounts.setValue(null);
            }
        }
        showSelected();
    }

    private void showSelected() {
        Account account = accounts.getValue();
        if (account == null) {
            balance.setText("—");
            branch.setText("Select or open an account");
            history.getItems().clear();
            return;
        }
        history.getItems().setAll(controller.history(account.getAccountNumber()));
        balance.setText(currency(account.getBalance()));
        String details = account.getBranch() + " branch  ·  Opened " + account.getDateOpened();
        if (account instanceof ChequeAccount cheque) {
            details += "  ·  " + cheque.getEmployer().companyName();
        }
        branch.setText(details);
    }

    private long selectedNumber() {
        if (accounts.getValue() == null) {
            throw new IllegalArgumentException("Select an account first.");
        }
        return accounts.getValue().getAccountNumber();
    }

    private String currency(BigDecimal amount) { return "BWP " + amount.toPlainString(); }

    private void open() {
        GridPane grid = Forms.grid();
        ComboBox<String> type = new ComboBox<>();
        type.getItems().addAll("Savings", "Investment", "Cheque");
        type.setValue("Savings");
        Forms.add(grid, 0, "Account type", type);
        TextField branchField = Forms.field(grid, 1, "Branch");
        TextField amount = Forms.field(grid, 2, "Opening deposit (BWP)");
        amount.setText("0.00");
        TextField income = Forms.field(grid, 3, "Source of income");
        TextField company = Forms.field(grid, 4, "Employer name");
        TextField address = Forms.field(grid, 5, "Employer address");
        income.disableProperty().bind(type.valueProperty().isNotEqualTo("Savings"));
        company.disableProperty().bind(type.valueProperty().isNotEqualTo("Cheque"));
        address.disableProperty().bind(company.disableProperty());
        Label hint = new Label();
        hint.setWrapText(true);
        Runnable updateHint = () -> hint.setText(switch (type.getValue()) {
            case "Savings" -> "Monthly interest of 0.05%. Withdrawals are unavailable.";
            case "Investment" -> "Minimum opening deposit BWP 500.00. Monthly interest of 5%.";
            default -> "Enter your employment details to open a cheque account.";
        });
        updateHint.run();
        type.setOnAction(event -> updateHint.run());
        grid.add(hint, 0, 6, 2, 1);

        long[] opened = new long[1];
        if (confirmed("Open account", grid, () -> opened[0] = controller.open(type.getValue(),
                branchField.getText(), amount.getText(), income.getText(), company.getText(), address.getText()))) {
            refresh(opened[0]);
            message("Account " + opened[0] + " opened.", false);
        }
    }

    private void amountDialog(String action) {
        long number = selectedNumber();
        GridPane grid = Forms.grid();
        TextField amount = Forms.field(grid, 0, "Amount (BWP)");
        boolean deposit = "Deposit".equals(action);
        TextField note = deposit ? Forms.field(grid, 1, "Note (optional)") : null;
        if (confirmed(action, grid, () -> {
            if (deposit) {
                controller.deposit(number, amount.getText(), note.getText());
            } else {
                controller.withdraw(number, amount.getText());
            }
        })) {
            refresh(number);
            message(deposit ? "Deposit recorded." : "Withdrawal recorded.", false);
        }
    }

    private void transfer() {
        long source = selectedNumber();
        GridPane grid = Forms.grid();
        ComboBox<Account> target = new ComboBox<>();
        target.setCellFactory(list -> accountCell());
        target.setButtonCell(accountCell());
        accounts.getItems().stream().filter(account -> account.getAccountNumber() != source)
            .forEach(target.getItems()::add);
        target.getSelectionModel().selectFirst();
        Forms.add(grid, 0, "To your account", target);
        TextField amount = Forms.field(grid, 1, "Amount (BWP)");
        if (confirmed("Transfer funds", grid, () -> {
            if (target.getValue() == null) {
                throw new IllegalArgumentException("Select a destination account.");
            }
            controller.transfer(source, target.getValue().getAccountNumber(), amount.getText());
        })) {
            refresh(source);
            message("Transfer recorded.", false);
        }
    }

    private void interest() {
        BigDecimal estimate = controller.estimateInterest(selectedNumber());
        message("Estimated monthly interest at this balance is " + currency(estimate) + ".", false);
    }

    private void updateBranch() {
        long number = selectedNumber();
        GridPane grid = Forms.grid();
        TextField value = Forms.field(grid, 0, "Branch");
        value.setText(accounts.getValue().getBranch());
        if (confirmed("Update branch", grid, () -> controller.updateBranch(number, value.getText()))) {
            refresh(number);
            message("Branch updated.", false);
        }
    }

    private void close() {
        long number = selectedNumber();
        GridPane grid = Forms.grid();
        grid.add(new Label("Close cheque account " + number + "?"), 0, 0);
        if (confirmed("Close cheque account", grid, () -> controller.close(number))) {
            refresh(0);
            message("Cheque account closed.", false);
        }
    }

    private boolean confirmed(String title, GridPane grid, Runnable action) {
        return Forms.dialog(root, title, grid, action).showAndWait().orElse(ButtonType.CANCEL)
            == ButtonType.OK;
    }
}
