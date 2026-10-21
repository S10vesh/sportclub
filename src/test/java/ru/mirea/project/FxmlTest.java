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
            return null;
        });
        Platform.runLater(check); check.get(20,TimeUnit.SECONDS);
    }
}
