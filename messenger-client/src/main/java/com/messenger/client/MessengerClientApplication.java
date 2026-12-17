package com.example.messenger.client;

import javafx.application.Application;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.stage.Stage;

public class MessengerClientApplication extends Application {
    private static Stage stage;

    public static void main(String[] args) {
        launch(args);
    }

    @Override
    public void start(Stage primaryStage) throws Exception {
        stage = primaryStage;
        showLogin();
    }

    public static void showLogin() throws Exception {
        show("/fxml/login.fxml", "Логин", 280, 350);
    }

    public static void showRegister() throws Exception {
        show("/fxml/register.fxml", "Регистрация", 600, 450);
    }

    private static void show(String fxml, String title, double width, double height) throws Exception {
        FXMLLoader loader = new FXMLLoader(MessengerClientApplication.class.getResource(fxml));
        Parent root = loader.load();
        stage.setTitle(title);
        stage.setScene(new Scene(root, width, height));
        stage.setResizable(false);
        stage.centerOnScreen();
        stage.show();
    }
}
