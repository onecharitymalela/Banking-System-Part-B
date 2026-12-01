import java.util.function.Consumer;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Parent;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TextField;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;

public class LoginView {
    private final StackPane root;

    public LoginView(LoginController controller, Consumer<Customer> signedIn) {
        Label title = new Label("Banking System");
        title.getStyleClass().add("title");
        Label subtitle = new Label("Sign in to manage your accounts.");
        subtitle.getStyleClass().add("muted");
        TextField email = new TextField();
        email.setId("email");
        email.setPromptText("name@example.com");
        PasswordField password = new PasswordField();
        password.setId("password");
        password.setPromptText("Enter password");
        Label emailLabel = new Label("Email");
        emailLabel.setLabelFor(email);
        Label passwordLabel = new Label("Password");
        passwordLabel.setLabelFor(password);
        Label status = new Label();
        status.getStyleClass().add("error");
        status.setWrapText(true);

        Button login = new Button("Sign in");
        login.setId("signIn");
        login.setDefaultButton(true);
        login.setMaxWidth(Double.MAX_VALUE);
        login.getStyleClass().add("primary");
        login.setOnAction(event -> {
            try {
                signedIn.accept(controller.login(email.getText(), password.getText()));
                password.clear();
            } catch (RuntimeException exception) {
                status.getStyleClass().setAll("label", "error");
                status.setText(exception.getMessage());
            }
        });

        Button register = new Button("Register customer");
        register.setMaxWidth(Double.MAX_VALUE);
        register.setOnAction(event -> {
            if (Forms.register(register, controller)) {
                status.setText("Customer registered. You can now sign in.");
                status.getStyleClass().setAll("success");
            }
        });

        VBox card = new VBox(14, title, subtitle, new VBox(5, emailLabel, email),
            new VBox(5, passwordLabel, password), login, register, status);
        card.setPadding(new Insets(36));
        card.setMaxSize(430, VBox.USE_PREF_SIZE);
        card.getStyleClass().add("card");
        root = new StackPane(card);
        root.getStyleClass().add("login-background");
        root.setAlignment(Pos.CENTER);
    }

    public Parent content() { return root; }
}
