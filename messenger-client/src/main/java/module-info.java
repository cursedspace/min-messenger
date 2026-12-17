module messenger.client {
    requires javafx.controls;
    requires javafx.fxml;
    requires messenger.core;

    opens com.example.messenger.client to javafx.fxml;
    exports com.example.messenger.client;
}
