package ru.mirea.project.util;
import javafx.scene.control.Alert;
import ru.mirea.project.exception.BusinessException;
import ru.mirea.project.exception.EntityNotFoundException;
public final class Dialogs {
    private Dialogs() { }
    public static void error(Throwable error) {
        java.util.logging.Logger.getLogger(Dialogs.class.getName()).log(java.util.logging.Level.SEVERE, "Ошибка операции", error);
        String message = error instanceof BusinessException || error instanceof EntityNotFoundException
                ? error.getMessage()
                : "Не удалось выполнить операцию. Проверьте подключение к PostgreSQL, настройки database.properties и доступ к файлу. Подробности записаны в журнал.";
        Alert alert = new Alert(Alert.AlertType.ERROR, message);
        alert.setHeaderText("Операция не выполнена"); alert.showAndWait();
    }
}
