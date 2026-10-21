package ru.mirea.project;
import javafx.application.Application;
import javafx.fxml.FXMLLoader;
import javafx.scene.Scene;
import javafx.stage.Stage;
public class Main extends Application {
    @Override public void start(Stage stage) throws Exception {
        FXMLLoader loader = new FXMLLoader(Main.class.getResource("main.fxml"));
        Scene scene = new Scene(loader.load(), 1100, 700);
        scene.getStylesheets().add(Main.class.getResource("style.css").toExternalForm());
        stage.setTitle("Фитнес-клуб — запись на тренировки");
        stage.setMinWidth(850); stage.setMinHeight(580);
        stage.setScene(scene); stage.show();
        ((ru.mirea.project.controller.MainController) loader.getController()).refresh();
    }
    public static void main(String[] args) { launch(args); }
}
