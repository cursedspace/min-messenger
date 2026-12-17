package com.messenger.client;

import javafx.application.Platform;
import javafx.fxml.FXML;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TextField;

import java.util.concurrent.CompletableFuture;

public class RegisterController {
    @FXML
    private TextField loginField;
    @FXML
    private TextField nameField;
    @FXML
    private TextField phoneField;
    @FXML
    private PasswordField passwordField;
    @FXML
    private Label errorLabel;

    @FXML
    private void onRegister() {
        String login = text(loginField);
        String name = text(nameField);
        String phone = text(phoneField);
        String password = passwordField.getText() == null ? "" : passwordField.getText();
        if (login.isBlank() || name.isBlank() || password.isBlank()) {
            errorLabel.setText("Заполните логин, имя и пароль");
            return;
        }

        errorLabel.setText("");
        String json = """
                {"login":"%s","password":"%s","name":"%s","phone":"%s"}
                """.formatted(
                ApiClient.escapeJson(login),
                ApiClient.escapeJson(password),
                ApiClient.escapeJson(name),
                ApiClient.escapeJson(phone)
        );

        CompletableFuture.supplyAsync(() -> ApiClient.postJson("/auth/register", json))
                .thenAccept(res -> Platform.runLater(() -> {
                    if (!res.ok()) {
                        errorLabel.setText(ApiClient.errorMessage(res));
                        return;
                    }
                    try {
                        MessengerClientApplication.showLogin();
                    } catch (Exception e) {
                        errorLabel.setText("Не удалось открыть вход: " + e.getMessage());
                    }
                }))
                .exceptionally(ex -> {
                    Platform.runLater(() -> errorLabel.setText("Сервер недоступен"));
                    return null;
                });
    }

    @FXML
    private void onCancel() throws Exception {
        MessengerClientApplication.showLogin();
    }

    private static String text(TextField field) {
        return field.getText() == null ? "" : field.getText().trim();
    }
}
