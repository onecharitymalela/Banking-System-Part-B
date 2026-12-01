import java.nio.file.Path;
import javafx.application.Application;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.stage.Stage;

public class BankingApp {
    public static void main(String[] args) {
        Application.launch(Window.class, args);
    }

    public static class Window extends Application {
        private Database database;
        private Stage stage;
        private LoginController login;

        @Override
        public void start(Stage window) throws Exception {
            stage = window;
            String path = Path.of(System.getProperty("bank.db", "banking")).toAbsolutePath().toString();
            database = new Database("jdbc:h2:file:" + path);
            DemoData.load(database);
            login = new LoginController(database);
            stage.setTitle("Banking System");
            stage.setMinWidth(850);
            stage.setMinHeight(650);
            showLogin();
            stage.show();
        }

        private void showLogin() {
            show(new LoginView(login, this::dashboard).content());
        }

        private void dashboard(Customer customer) {
            AccountController controller = new AccountController(database, customer);
            show(new AccountView(controller, login, this::showLogin).content());
        }

        private void show(Parent content) {
            if (stage.getScene() == null) {
                Scene scene = new Scene(content, 1040, 720);
                scene.getStylesheets().add(BankingApp.class.getResource("/banking.css").toExternalForm());
                stage.setScene(scene);
            } else {
                stage.getScene().setRoot(content);
            }
        }
    }
}
