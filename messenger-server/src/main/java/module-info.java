module messenger.server {
    requires messenger.core;
    requires spring.boot;
    requires spring.boot.autoconfigure;
    requires spring.context;
    requires spring.beans;
    requires spring.web;
    requires spring.core;

    opens com.example.messenger.server to spring.core, spring.beans, spring.context, spring.boot;
    exports com.example.messenger.server;
}
