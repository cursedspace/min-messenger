module messenger.server {
    requires messenger.core;
    requires spring.boot;
    requires spring.boot.autoconfigure;
    requires spring.context;
    requires spring.beans;
    requires spring.web;
    requires spring.core;
    requires spring.data.commons;
    requires spring.data.jpa;
    requires spring.tx;
    requires spring.websocket;
    requires com.fasterxml.jackson.databind;
    requires jakarta.persistence;

    opens com.messenger.server to spring.core, spring.beans, spring.context, spring.boot;
    opens com.messenger.server.entity to org.hibernate.orm.core, spring.core;
    opens com.messenger.server.controller to spring.core, spring.beans, spring.context, spring.web;
    opens com.messenger.server.service to spring.core, spring.beans, spring.context, spring.tx, spring.web;
    opens com.messenger.server.validation to spring.core, spring.beans, spring.context;

    exports com.messenger.server;
    exports com.messenger.server.controller;
    exports com.messenger.server.exception;
    exports com.messenger.server.service;
    exports com.messenger.server.validation;
}