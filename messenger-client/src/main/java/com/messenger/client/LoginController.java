package com.messenger.client;

import javafx.application.Platform;
import javafx.fxml.FXML;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TextField;

import java.util.concurrent.CompletableFuture;

public class LoginController {
    @FXML
    private TextField loginField;
    @FXML
    private PasswordField passwordField;
    @FXML
    private Label errorLabel;

    @FXML
    private void onLogin() {
        String login = loginField.getText() == null ? "" : loginField.getText().trim();
        String password = passwordField.getText() == null ? "" : passwordField.getText();
        if (login.isBlank() || password.isBlank()) {
            errorLabel.setText("Введите логин и пароль");
            return;
        }

        errorLabel.setText("");
        String json = """
                {"login":"%s","password":"%s"}
                """.formatted(ApiClient.escapeJson(login), ApiClient.escapeJson(password));

        CompletableFuture.supplyAsync(() -> ApiClient.postJson("/auth/login", json))
                .thenAccept(res -> Platform.runLater(() -> {
                    if (!res.ok()) {
                        errorLabel.setText(ApiClient.errorMessage(res));
                        return;
                    }
                    Long userId = ApiClient.extractLong(res.body(), "id");
                    String actualLogin = ApiClient.extractString(res.body(), "login");
                    String name = ApiClient.extractString(res.body(), "name");
                    try {
                        MessengerClientApplication.showChat(
                                userId,
                                actualLogin == null ? login : actualLogin,
                                name == null || name.isBlank() ? login : name
                        );
                    } catch (Exception e) {
                        errorLabel.setText("Не удалось открыть чат: " + e.getMessage());
                    }
                }))
                .exceptionally(ex -> {
                    Platform.runLater(() -> errorLabel.setText("Сервер недоступен"));
                    return null;
                });
    }

    @FXML
    private void onRegister() throws Exception {
        MessengerClientApplication.showRegister();
    }
}
