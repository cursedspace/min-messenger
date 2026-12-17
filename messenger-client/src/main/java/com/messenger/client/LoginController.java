package com.example.messenger.client;

import com.example.messenger.core.AppInfo;
import javafx.fxml.FXML;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TextField;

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
            errorLabel.setText("Введите логин или пароль");
            return;
        }
        errorLabel.setText(AppInfo.NAME + ": окно готово. Вход на сервер подключим следующим шагом.");
    }

    @FXML
    private void onRegister() throws Exception {
        MessengerClientApplication.showRegister();
    }
}
