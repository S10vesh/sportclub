package ru.mirea.project.util;
import javafx.scene.control.Alert;
import javafx.scene.control.Label;
import javafx.scene.layout.Region;
import javafx.stage.Window;
import ru.mirea.project.exception.BusinessException;
import ru.mirea.project.exception.EntityNotFoundException;
public final class Dialogs {
    private Dialogs() { }
    public static Alert message(Alert.AlertType type, Window owner, String title, String text) {
        Alert alert = new Alert(type);
        if (owner != null) alert.initOwner(owner);
        alert.setTitle(title);
        alert.setHeaderText(title);
        Label label = new Label(text == null || text.isBlank() ? "Подробности сообщения отсутствуют." : text);
        label.setWrapText(true);
        label.setPrefWidth(460);
        label.setMinHeight(Region.USE_PREF_SIZE);
        alert.getDialogPane().setContent(label);
        alert.getDialogPane().setMinHeight(Region.USE_PREF_SIZE);
        return alert;
    }
    public static void error(Throwable error) {
        java.util.logging.Logger.getLogger(Dialogs.class.getName()).log(java.util.logging.Level.SEVERE, "Ошибка операции", error);
        String message = error instanceof BusinessException || error instanceof EntityNotFoundException
                ? error.getMessage()
                : "Не удалось выполнить операцию. Проверьте подключение к PostgreSQL, настройки database.properties и доступ к файлу. Подробности записаны в журнал.";
        Window owner = Window.getWindows().stream().filter(Window::isFocused).findFirst().orElse(null);
        message(Alert.AlertType.ERROR, owner, "Операция не выполнена", message).show();
    }
}
