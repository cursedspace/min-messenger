module messenger.client {
    requires javafx.controls;
    requires javafx.fxml;
    requires java.net.http;
    requires messenger.core;

    opens com.messenger.client to javafx.fxml;
    exports com.messenger.client;
}