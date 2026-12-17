package ru.mirea.project;
import javafx.application.Platform;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.*;
import org.junit.jupiter.api.*;
import ru.mirea.project.controller.BookingFormController;
import ru.mirea.project.model.*;
import java.util.List;
import java.util.concurrent.*;
import static org.junit.jupiter.api.Assertions.*;

class FxmlTest {
    @BeforeAll static void startToolkit() throws Exception {
        CountDownLatch latch = new CountDownLatch(1);
        Platform.startup(latch::countDown);
        assertTrue(latch.await(15, TimeUnit.SECONDS));
    }
    @Test void loadsBothScreensAndReadsForm() throws Exception {
        FutureTask<Void> check = new FutureTask<>(() -> {
            Parent main = FXMLLoader.load(Main.class.getResource("main.fxml"));
            Scene scene = new Scene(main);
            scene.getStylesheets().add(Main.class.getResource("style.css").toExternalForm());
            main.applyCss(); main.layout();
            assertNotNull(main.lookup("#table"));
            TabPane tabs = (TabPane) main.lookup("#tabs");
            assertEquals(2, tabs.getTabs().size());
            assertEquals("Клиенты", tabs.getTabs().get(1).getText());
            tabs.getSelectionModel().select(1); main.applyCss(); main.layout();
            assertNotNull(main.lookup("#clientsTable"));
            FXMLLoader loader = new FXMLLoader(Main.class.getResource("booking-form.fxml"));
            Parent form = loader.load(); new Scene(form); form.applyCss();
            BookingFormController controller = loader.getController();
            Client client = new Client(1,"Анна","123","a@example.org");
            controller.populate(List.of(client), null);
            ((ComboBox<Client>)form.lookup("#client")).setValue(client);
            ((TextField)form.lookup("#coach")).setText("Тренер");
            ((TextField)form.lookup("#trainingName")).setText("Йога");
            ((TextField)form.lookup("#category")).setText("YOGA");
            ((TextField)form.lookup("#duration")).setText("90");
            Booking b = controller.read();
            assertEquals(90, b.getDurationMinutes()); assertEquals(10,b.getTrainingDate().getHour());
            ((TextField)form.lookup("#time")).setText("25:00");
            assertThrows(ru.mirea.project.exception.BusinessException.class, controller::read);
            FXMLLoader clientLoader = new FXMLLoader(Main.class.getResource("client-form.fxml"));
            Parent clientForm = clientLoader.load(); new Scene(clientForm); clientForm.applyCss();
            ((TextField)clientForm.lookup("#fullName")).setText("Новый клиент");
            ((TextField)clientForm.lookup("#phone")).setText("+79001234567");
            ((TextField)clientForm.lookup("#email")).setText("new@example.org");
            Client created = ((ru.mirea.project.controller.ClientFormController)clientLoader.getController()).read();
            assertEquals("Новый клиент",created.getFullName());
            assertEquals("BASIC",created.getMembershipType()); assertTrue(created.isActive());
            TextField nameField = (TextField) clientForm.lookup("#fullName");
            nameField.appendText("123!");
            assertEquals("Новый клиент", nameField.getText());
            TextField phoneField = (TextField) clientForm.lookup("#phone");
            phoneField.appendText("abc");
            assertEquals("+79001234567", phoneField.getText());
            var clientController = (ru.mirea.project.controller.ClientFormController) clientLoader.getController();
            TextField codeField = (TextField) clientForm.lookup("#verificationCode");
            codeField.setText("012345"); codeField.appendText("6"); codeField.appendText("abc");
            assertEquals("012345", codeField.getText());
            assertTrue(clientController.needsVerification());
            clientController.populate(new Client(17, "Иван Иванов", "79001234567", "ivan@mail.ru", "PREMIUM", false));
            Client edited = clientController.read();
            assertEquals(17, edited.getId()); assertEquals("Иван Иванов", edited.getFullName());
            assertEquals("PREMIUM", edited.getMembershipType()); assertFalse(edited.isActive());
            assertFalse(clientController.needsVerification());
            ((TextField) clientForm.lookup("#email")).setText("changed@mail.ru");
            assertTrue(clientController.needsVerification()); assertEquals("", codeField.getText());
            for (Alert.AlertType type : List.of(Alert.AlertType.INFORMATION, Alert.AlertType.ERROR)) {
                String message = "Клиент «Новый клиент» добавлен. Теперь его можно выбрать в форме тренировки.";
                Alert alert = ru.mirea.project.util.Dialogs.message(type, null, "Результат сохранения", message);
                try {
                    alert.show();
                    alert.getDialogPane().applyCss(); alert.getDialogPane().layout();
                    Label label = (Label) alert.getDialogPane().getContent();
                    assertEquals(message, label.getText());
                    assertTrue(label.isVisible());
                    assertTrue(label.getWidth() > 0);
                    assertTrue(label.getHeight() >= label.prefHeight(label.getWidth()));
                    assertNotNull(alert.getDialogPane().lookupButton(ButtonType.OK));
                } finally { alert.close(); }
            }
            return null;
        });
        Platform.runLater(check); check.get(20,TimeUnit.SECONDS);
    }
}
