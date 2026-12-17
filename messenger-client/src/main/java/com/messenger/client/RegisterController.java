package com.example.messenger.client;

import javafx.fxml.FXML;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TextField;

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
        String password = passwordField.getText() == null ? "" : passwordField.getText();
        if (login.isBlank() || name.isBlank() || password.isBlank()) {
            errorLabel.setText("Заполните логин, имя и пароль");
            return;
        }
        errorLabel.setText("Регистрация на сервер будет на следующем шаге");
    }

    @FXML
    private void onCancel() throws Exception {
        MessengerClientApplication.showLogin();
    }

    private static String text(TextField field) {
        return field.getText() == null ? "" : field.getText().trim();
    }
}
