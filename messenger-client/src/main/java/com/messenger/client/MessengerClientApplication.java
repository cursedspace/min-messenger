package com.messenger.client;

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
        show("/fxml/login.fxml", "Логин", 280, 350, false);
    }

    public static void showRegister() throws Exception {
        show("/fxml/register.fxml", "Регистрация", 600, 450, false);
    }

    public static void showChat(Long userId, String login, String displayName) throws Exception {
        FXMLLoader loader = new FXMLLoader(MessengerClientApplication.class.getResource("/fxml/chat.fxml"));
        Parent root = loader.load();
        UiAnimations.install(root);
        ChatController controller = loader.getController();
        controller.setCurrentUser(userId, login, displayName);

        stage.setTitle("MIN — Чаты (" + login + ")");
        stage.setScene(new Scene(root, 900, 600));
        stage.setMinWidth(650);
        stage.setMinHeight(500);
        stage.setResizable(true);
        stage.centerOnScreen();
        stage.show();
    }

    private static void show(String fxml, String title, double width, double height, boolean resizable) throws Exception {
        FXMLLoader loader = new FXMLLoader(MessengerClientApplication.class.getResource(fxml));
        Parent root = loader.load();
        UiAnimations.install(root);
        stage.setTitle(title);
        stage.setScene(new Scene(root, width, height));
        stage.setResizable(resizable);
        stage.centerOnScreen();
        stage.show();
    }
}
