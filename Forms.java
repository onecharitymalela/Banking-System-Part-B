import javafx.event.ActionEvent;
import javafx.geometry.Insets;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TextField;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.Priority;

final class Forms {
    private Forms() {}

    static GridPane grid() {
        GridPane grid = new GridPane();
        grid.setHgap(16);
        grid.setVgap(12);
        grid.setPadding(new Insets(16, 8, 12, 8));
        return grid;
    }

    static TextField field(GridPane grid, int row, String label) {
        TextField field = new TextField();
        add(grid, row, label, field);
        return field;
    }

    static void add(GridPane grid, int row, String label, Node input) {
        Label caption = new Label(label);
        caption.setLabelFor(input);
        grid.addRow(row, caption, input);
        GridPane.setHgrow(input, Priority.ALWAYS);
    }

    static Dialog<ButtonType> dialog(Node parent, String title, GridPane form, Runnable save) {
        Dialog<ButtonType> dialog = new Dialog<>();
        dialog.initOwner(parent.getScene().getWindow());
        dialog.setTitle(title);
        dialog.setHeaderText(title);
        Label error = new Label();
        error.getStyleClass().add("error");
        error.setWrapText(true);
        form.add(error, 0, form.getRowCount(), 2, 1);
        dialog.getDialogPane().setContent(form);
        dialog.getDialogPane().setPrefWidth(510);
        dialog.getDialogPane().getStylesheets().add(Forms.class.getResource("/banking.css").toExternalForm());
        dialog.getDialogPane().getButtonTypes().addAll(ButtonType.OK, ButtonType.CANCEL);
        Button confirm = (Button) dialog.getDialogPane().lookupButton(ButtonType.OK);
        confirm.getStyleClass().add("primary");
        confirm.addEventFilter(ActionEvent.ACTION, event -> {
            try {
                save.run();
            } catch (RuntimeException exception) {
                error.setText(exception.getMessage());
                event.consume();
            }
        });
        return dialog;
    }

    static boolean register(Node parent, LoginController controller) {
        GridPane form = grid();
        TextField id = field(form, 0, "Customer ID");
        TextField first = field(form, 1, "First name");
        TextField last = field(form, 2, "Surname");
        TextField address = field(form, 3, "Address");
        TextField phone = field(form, 4, "Phone");
        TextField email = field(form, 5, "Email");
        TextField kin = field(form, 6, "Next of kin");
        PasswordField password = new PasswordField();
        add(form, 7, "Password", password);
        return dialog(parent, "Register customer", form, () -> controller.register(
            id.getText(), first.getText(), last.getText(), address.getText(), phone.getText(),
            email.getText(), kin.getText(), password.getText())).showAndWait().orElse(ButtonType.CANCEL)
            == ButtonType.OK;
    }
}
