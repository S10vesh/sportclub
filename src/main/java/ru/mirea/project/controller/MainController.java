package ru.mirea.project.controller;

import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.collections.*;
import javafx.collections.transformation.*;
import javafx.concurrent.Task;
import javafx.fxml.*;
import javafx.scene.Parent;
import javafx.scene.control.*;
import javafx.stage.FileChooser;
import ru.mirea.project.Main;
import ru.mirea.project.model.*;
import ru.mirea.project.repository.*;
import ru.mirea.project.service.BookingService;
import ru.mirea.project.util.*;
import java.io.File;
import java.sql.Connection;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.function.Consumer;

public class MainController {
    @FXML private TableView<Client> clientsTable;
    @FXML private TableColumn<Client, String> nameColumn, phoneColumn, emailColumn, membershipColumn, activeColumn;
    @FXML private TableView<Booking> table;
    @FXML private TableColumn<Booking, String> clientColumn, coachColumn, statusColumn, trainingColumn, categoryColumn;
    @FXML private TableColumn<Booking, LocalDateTime> dateColumn;
    @FXML private TableColumn<Booking, Integer> durationColumn;
    @FXML private TextField search;
    @FXML private ComboBox<String> statusFilter;
    @FXML private ComboBox<Client> clientFilter;
    @FXML private Label summary, clientDetails;
    @FXML private javafx.scene.layout.VBox content;
    private final ObservableList<Booking> rows = FXCollections.observableArrayList();
    private final FilteredList<Booking> filtered = new FilteredList<>(rows);
    private List<Client> clients = List.of();
    private final Map<Long, Client> clientsById = new HashMap<>();
    private final ru.mirea.project.service.EmailVerificationService emailVerification =
            new ru.mirea.project.service.EmailVerificationService(new ru.mirea.project.service.GmailEmailSender());
    @FXML public void initialize() {
        nameColumn.setCellValueFactory(c -> new ReadOnlyObjectWrapper<>(c.getValue().getFullName()));
        phoneColumn.setCellValueFactory(c -> new ReadOnlyObjectWrapper<>(c.getValue().getPhone()));
        emailColumn.setCellValueFactory(c -> new ReadOnlyObjectWrapper<>(c.getValue().getEmail()));
        membershipColumn.setCellValueFactory(c -> new ReadOnlyObjectWrapper<>(c.getValue().getMembershipType()));
        activeColumn.setCellValueFactory(c -> new ReadOnlyObjectWrapper<>(c.getValue().isActive() ? "Да" : "Нет"));
        clientsTable.setPlaceholder(new Label("Клиентов пока нет."));
        clientColumn.setCellValueFactory(c -> new ReadOnlyObjectWrapper<>(clientName(c.getValue())));
        coachColumn.setCellValueFactory(c -> new ReadOnlyObjectWrapper<>(c.getValue().getCoachName()));
        trainingColumn.setCellValueFactory(c -> new ReadOnlyObjectWrapper<>(c.getValue().getTrainingName()));
        categoryColumn.setCellValueFactory(c -> new ReadOnlyObjectWrapper<>(c.getValue().getCategory()));
        statusColumn.setCellValueFactory(c -> new ReadOnlyObjectWrapper<>(c.getValue().getStatus().getDescription()));
        dateColumn.setCellValueFactory(c -> new ReadOnlyObjectWrapper<>(c.getValue().getTrainingDate()));
        dateColumn.setCellFactory(c -> new TableCell<>() {
            @Override protected void updateItem(LocalDateTime value, boolean empty) {
                super.updateItem(value, empty);
                setText(empty || value == null ? null : value.format(DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm")));
            }
        });
        durationColumn.setCellValueFactory(c -> new ReadOnlyObjectWrapper<>(c.getValue().getDurationMinutes()));
        SortedList<Booking> sorted = new SortedList<>(filtered);
        sorted.comparatorProperty().bind(table.comparatorProperty()); table.setItems(sorted);
        table.setPlaceholder(new Label("Записей нет. Измените фильтры или добавьте тренировку."));
        statusFilter.getItems().add("Все статусы");
        for (BookingStatus status : BookingStatus.values()) statusFilter.getItems().add(status.getDescription());
        statusFilter.getSelectionModel().selectFirst();
        clientFilter.setConverter(new javafx.util.StringConverter<>() {
            public String toString(Client c) { return c == null ? "Все клиенты" : clientLabel(c); }
            public Client fromString(String s) { throw new UnsupportedOperationException(); }
        });
        clientFilter.setPromptText("Все клиенты");
        search.textProperty().addListener((o, a, b) -> filter());
        statusFilter.valueProperty().addListener((o, a, b) -> filter());
        clientFilter.valueProperty().addListener((o, a, b) -> filter());
        table.getSelectionModel().selectedItemProperty().addListener((o, a, b) -> showClient(b));
    }
    private String clientName(Booking b) {
        Client c = clientsById.get(b.getClientId()); return c == null ? "Клиент недоступен" : c.getFullName();
    }
    private void showClient(Booking b) {
        Client c = b == null ? null : clientsById.get(b.getClientId());
        clientDetails.setText(c == null ? "Выберите запись для просмотра данных клиента."
                : "Клиент: " + c.getFullName() + " | Телефон: " + Objects.toString(c.getPhone(), "—")
                + " | Email: " + Objects.toString(c.getEmail(), "—") + " | Абонемент: " + c.getMembershipType()
                + " | " + (c.isActive() ? "Активен" : "Неактивен"));
    }
    private String clientLabel(Client c) { return c.getFullName() + " · " + Objects.toString(c.getPhone(), "") + " · " + Objects.toString(c.getEmail(), ""); }
    private void filter() {
        String query = search.getText().strip().toLowerCase(Locale.ROOT);
        filtered.setPredicate(b -> {
            Client c = clientsById.get(b.getClientId());
            String text = clientName(b) + " " + b.getCoachName() + " " + b.getTrainingName() + " " + b.getCategory() + " " + (c == null ? "" : c.getPhone() + " " + c.getEmail());
            return text.toLowerCase(Locale.ROOT).contains(query)
                    && (statusFilter.getValue() == null || statusFilter.getSelectionModel().getSelectedIndex() == 0 || b.getStatus().getDescription().equals(statusFilter.getValue()))
                    && (clientFilter.getValue() == null || b.getClientId() == clientFilter.getValue().getId());
        });
        summary.setText("Показано: " + filtered.size() + " из " + rows.size() + ". Сортировка: нажмите заголовок столбца; Shift — несколько столбцов.");
    }
    @FXML private void reset() { search.clear(); statusFilter.getSelectionModel().selectFirst(); clientFilter.getSelectionModel().selectFirst(); table.getSortOrder().clear(); }
    private record Snapshot(List<Booking> bookings, List<Client> clients) { }
    private Snapshot load(Connection connection) {
        return new Snapshot(service(connection).getAll(), new JdbcClientRepository(connection).findAll());
    }
    private void display(Snapshot data) {
        Client selectedClient = clientFilter.getValue();
        Client selectedRow = clientsTable.getSelectionModel().getSelectedItem();
        clients = data.clients(); clientsById.clear(); clients.forEach(c -> clientsById.put(c.getId(), c));
        clientFilter.getItems().clear(); clientFilter.getItems().add(null); clientFilter.getItems().addAll(clients);
        clientFilter.setValue(selectedClient == null ? null : clientsById.get(selectedClient.getId()));
        clientsTable.getItems().setAll(clients); clientsTable.sort();
        if (selectedRow != null) clientsTable.getSelectionModel().select(clientsById.get(selectedRow.getId()));
        rows.setAll(data.bookings()); filter(); showClient(table.getSelectionModel().getSelectedItem());
    }
    @FXML public void refresh() { background(() -> { try (Connection c = DatabaseManager.getConnection()) { return load(c); } }, this::display); }
    private BookingService service(Connection c) { return new BookingService(new JdbcBookingRepository(c), new JdbcClientRepository(c)); }
    @FXML private void add() { editForm(null); }
    @FXML private void deleteClient() {
        Client client = selectedClient();
        if (client == null) return;
            Alert confirm = new Alert(Alert.AlertType.CONFIRMATION,
                    "Удалить клиента «" + client.getFullName() + "»?\nТелефон: " + client.getPhone()
                            + "\nКлиента можно удалить, только если у него нет записей на тренировки.",
                    ButtonType.YES, ButtonType.NO);
            confirm.initOwner(content.getScene().getWindow());
            confirm.setHeaderText("Подтверждение удаления клиента");
            if (confirm.showAndWait().orElse(ButtonType.NO) != ButtonType.YES) return;
            background(() -> {
                try (Connection c = DatabaseManager.getConnection()) {
                    new ru.mirea.project.service.ClientService(new JdbcClientRepository(c)).deleteClient(client.getId());
                }
                return true;
            }, deleted -> refresh());
    }
    private Client selectedClient() {
        Client client = clientsTable.getSelectionModel().getSelectedItem();
        if (client == null) Dialogs.message(Alert.AlertType.INFORMATION, content.getScene().getWindow(),
                "Выбор клиента", "Сначала выберите клиента в таблице.").show();
        return client;
    }
    @FXML private void addClient() { clientForm(null); }
    @FXML private void editClient() {
        Client client = selectedClient();
        if (client != null) clientForm(client);
    }
    private void clientForm(Client original) {
        try {
            FXMLLoader loader = new FXMLLoader(Main.class.getResource("client-form.fxml"));
            Parent form = loader.load();
            ClientFormController controller = loader.getController();
            controller.populate(original);
            controller.configureVerification(emailVerification);
            Dialog<Void> dialog = new Dialog<>();
            dialog.initOwner(content.getScene().getWindow());
            dialog.setTitle(original == null ? "Добавить клиента" : "Редактировать клиента");
            dialog.getDialogPane().setContent(form);
            dialog.getDialogPane().getStylesheets().add(Main.class.getResource("style.css").toExternalForm());
            ButtonType save = new ButtonType("Сохранить", ButtonBar.ButtonData.OK_DONE);
            dialog.getDialogPane().getButtonTypes().addAll(save, ButtonType.CANCEL);
            dialog.setOnCloseRequest(e -> { if (dialog.getDialogPane().isDisable()) e.consume(); });
            dialog.setOnHidden(e -> controller.close());
            dialog.getDialogPane().lookupButton(save).addEventFilter(javafx.event.ActionEvent.ACTION, event -> {
                event.consume();
                if (controller.isSending()) return;
                Client value = controller.read();
                boolean requireCode = controller.needsVerification();
                UUID ticket = controller.verificationTicket();
                String code = controller.enteredCode();
                dialog.getDialogPane().setDisable(true);
                background(() -> {
                    try (Connection c = DatabaseManager.getConnection()) {
                        var service = new ru.mirea.project.service.ClientService(new JdbcClientRepository(c));
                        java.util.function.Supplier<Client> saveClient = () -> original == null
                                ? service.createClient(value) : service.updateClient(value);
                        return requireCode ? emailVerification.verifyAndSave(ticket, value.getEmail(), code, saveClient)
                                : saveClient.get();
                    }
                }, saved -> {
                    dialog.getDialogPane().setDisable(false); dialog.close();
                    refresh();
                    javafx.application.Platform.runLater(() -> Dialogs.message(Alert.AlertType.INFORMATION,
                            content.getScene().getWindow(), "Клиент сохранён",
                            "Клиент «" + saved.getFullName() + "» сохранён.").show());
                }, () -> dialog.getDialogPane().setDisable(false));
            });
            dialog.showAndWait();
        } catch (Exception e) { Dialogs.error(e); }
    }
    @FXML private void edit() { Booking b = selected(); if (b != null) editForm(b); }
    private Booking selected() {
        Booking b = table.getSelectionModel().getSelectedItem();
        if (b == null) { Alert a = new Alert(Alert.AlertType.INFORMATION, "Сначала выберите запись в таблице."); a.showAndWait(); }
        return b;
    }
    private void editForm(Booking booking) {
        try {
            FXMLLoader loader = new FXMLLoader(Main.class.getResource("booking-form.fxml"));
            Parent form = loader.load();
            BookingFormController controller = loader.getController(); controller.populate(clients, booking);
            Dialog<Void> dialog = new Dialog<>(); dialog.initOwner(content.getScene().getWindow());
            dialog.setTitle(booking == null ? "Новая запись" : "Редактирование записи");
            dialog.getDialogPane().setContent(form);
            dialog.getDialogPane().getStylesheets().add(Main.class.getResource("style.css").toExternalForm());
            ButtonType save = new ButtonType("Сохранить", ButtonBar.ButtonData.OK_DONE);
            dialog.getDialogPane().getButtonTypes().addAll(save, ButtonType.CANCEL);
            dialog.getDialogPane().lookupButton(save).addEventFilter(javafx.event.ActionEvent.ACTION, event -> {
                event.consume();
                try {
                    Booking value = controller.read(); dialog.getDialogPane().setDisable(true);
                    background(() -> {
                        try (Connection c = DatabaseManager.getConnection()) {
                            if (booking == null) service(c).createBooking(value); else service(c).updateBooking(value);
                        }
                        return value;
                    }, saved -> { dialog.getDialogPane().setDisable(false); dialog.close(); refresh(); },
                       () -> dialog.getDialogPane().setDisable(false));
                } catch (Exception e) { dialog.getDialogPane().setDisable(false); Dialogs.error(e); }
            });
            dialog.showAndWait();
        } catch (Exception e) { Dialogs.error(e); }
    }
    @FXML private void delete() {
        Booking b = selected(); if (b == null) return;
        Alert alert = new Alert(Alert.AlertType.CONFIRMATION, "Удалить запись клиента «" + clientName(b) + "» к тренеру «" + b.getCoachName() + "»?", ButtonType.YES, ButtonType.NO);
        alert.setHeaderText("Подтверждение удаления");
        if (alert.showAndWait().orElse(ButtonType.NO) != ButtonType.YES) return;
        background(() -> { try (Connection c = DatabaseManager.getConnection()) {
            if (!service(c).delete(b.getId())) throw new ru.mirea.project.exception.EntityNotFoundException("Запись уже удалена.");
            return true;
        } }, result -> refresh());
    }
    @FXML private void statistics() {
        BookingStatistics s = BookingService.statistics(List.copyOf(table.getItems()));
        Alert alert = new Alert(Alert.AlertType.INFORMATION, String.format(
                "Текущий набор с учётом фильтров\n\nВсего записей: %d\nЗапланировано: %d\nПодтверждено: %d\nЗавершено: %d\nОтменено: %d\nОбщая длительность: %d мин.\nСредняя длительность: %.1f мин.",
                s.total(), s.planned(), s.confirmed(), s.completed(), s.cancelled(), s.totalMinutes(), s.averageMinutes()));
        alert.setHeaderText("Статистика тренировок"); alert.showAndWait();
    }
    @FXML private void export() {
        FileChooser chooser = new FileChooser(); chooser.setTitle("Экспорт текущей таблицы");
        chooser.setInitialFileName("bookings_report.xlsx");
        chooser.getExtensionFilters().add(new FileChooser.ExtensionFilter("Excel (*.xlsx)", "*.xlsx"));
        File file = chooser.showSaveDialog(content.getScene().getWindow()); if (file == null) return;
        List<Booking> snapshot = List.copyOf(table.getItems());
        background(() -> { ExcelExporter.exportBookingsToExcel(snapshot, file.getAbsolutePath()); return file; },
                saved -> { Alert a = new Alert(Alert.AlertType.INFORMATION, "Экспортировано записей: " + snapshot.size() + "\n" + saved); a.setHeaderText("Файл сохранён"); a.showAndWait(); });
    }
    @FunctionalInterface private interface Work<T> { T run() throws Exception; }
    private <T> void background(Work<T> work, Consumer<T> success) { background(work, success, () -> { }); }
    private <T> void background(Work<T> work, Consumer<T> success, Runnable failure) {
        content.setDisable(true);
        Task<T> task = new Task<>() { @Override protected T call() throws Exception { return work.run(); } };
        task.setOnSucceeded(e -> { content.setDisable(false); success.accept(task.getValue()); });
        task.setOnFailed(e -> { content.setDisable(false); failure.run(); Dialogs.error(task.getException()); });
        Thread thread = new Thread(task, "fitness-database"); thread.setDaemon(true); thread.start();
    }
}
