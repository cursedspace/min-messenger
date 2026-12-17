package com.messenger.client;

import javafx.animation.FadeTransition;
import javafx.animation.KeyFrame;
import javafx.animation.ParallelTransition;
import javafx.animation.Timeline;
import javafx.animation.TranslateTransition;
import javafx.application.Platform;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.fxml.FXML;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.shape.SVGPath;
import javafx.stage.FileChooser;

import java.io.File;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.time.Duration;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class ChatController {
    private static final String BASE_URL = "http://localhost:8080/api";
    private static final DateTimeFormatter TIME_FMT = DateTimeFormatter.ofPattern("HH:mm");
    private static final String TRASH_PATH =
            "M6 19c0 1.1.9 2 2 2h8c1.1 0 2-.9 2-2V7H6v12zM19 4h-3.5l-1-1h-5l-1 1H5v2h14V4z";

    @FXML
    private StackPane rootStack;
    @FXML
    private Label currentUserLabel;
    @FXML
    private ListView<ChatItem> chatListView;
    @FXML
    private Label activeChatTitle;
    @FXML
    private Label statusLabel;
    @FXML
    private ScrollPane messagesScroll;
    @FXML
    private VBox messagesBox;
    @FXML
    private TextField messageField;

    private final HttpClient httpClient = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(5))
            .build();

    private final ObservableList<ChatItem> chats = FXCollections.observableArrayList();
    private Long currentUserId;
    private String currentLogin = "demo";
    private String currentDisplayName = "demo";
    private Node overlay;
    private Timeline refreshTimeline;

    private record ChatItem(long id, String title, String lastMessage) {
        @Override
        public String toString() {
            return title;
        }
    }

    private record ChatMsg(long senderId, String author, String text, String time, boolean outgoing) {}

    @FXML
    public void initialize() {
        chatListView.setItems(chats);
        chatListView.setCellFactory(list -> new ChatCell());
        chatListView.getSelectionModel().selectedItemProperty().addListener((obs, oldVal, newVal) -> {
            if (newVal != null) {
                loadMessages(newVal);
            }
        });
    }

    public void setCurrentUser(Long userId, String login, String displayName) {
        this.currentUserId = userId;
        this.currentLogin = (login == null || login.isBlank()) ? "demo" : login.trim();
        this.currentDisplayName = (displayName == null || displayName.isBlank())
                ? this.currentLogin
                : displayName.trim();
        if (currentUserLabel != null) {
            currentUserLabel.setText("Здравствуйте, " + currentDisplayName);
        }
        showPlaceholder();
        loadChats(null);

        if (refreshTimeline != null) {
            refreshTimeline.stop();
        }
        refreshTimeline = new Timeline(new KeyFrame(
                javafx.util.Duration.seconds(3),
                e -> refreshChatsQuietly()
        ));
        refreshTimeline.setCycleCount(Timeline.INDEFINITE);
        refreshTimeline.play();
    }

    private void refreshChatsQuietly() {
        if (currentUserId == null || overlay != null) {
            return;
        }
        HttpRequest req = HttpRequest.newBuilder()
                .uri(URI.create(BASE_URL + "/chats?userId=" + currentUserId))
                .GET()
                .build();

        CompletableFuture.supplyAsync(() -> {
            try {
                return sendAllowingErrors(req);
            } catch (Exception e) {
                return new ApiClient.Response(0, "");
            }
        }).thenAccept(res -> {
            if (res.status() >= 400) {
                return;
            }
            List<ChatItem> parsed = parseChats(res.body());
            Platform.runLater(() -> {
                if (parsed.equals(new ArrayList<>(chats))) {
                    return;
                }
                ChatItem selected = chatListView.getSelectionModel().getSelectedItem();
                Long selectedId = selected == null ? null : selected.id();
                chats.setAll(parsed);
                if (chats.isEmpty()) {
                    activeChatTitle.setText("Выберите чат");
                    messagesBox.getChildren().clear();
                    showPlaceholder();
                    return;
                }
                ChatItem toSelect = null;
                if (selectedId != null) {
                    for (ChatItem item : chats) {
                        if (item.id() == selectedId) {
                            toSelect = item;
                            break;
                        }
                    }
                }
                if (toSelect == null) {
                    toSelect = chats.getFirst();
                }
                chatListView.getSelectionModel().select(toSelect);
            });
        });
    }

    private void loadChats(Long selectId) {
        if (currentUserId == null) {
            statusLabel.setText("Нет данных пользователя");
            return;
        }
        Long selectedId = selectId;
        if (selectedId == null) {
            ChatItem selected = chatListView.getSelectionModel().getSelectedItem();
            selectedId = selected == null ? null : selected.id();
        }
        final Long targetId = selectedId;

        statusLabel.setText("Загружаем чаты...");
        HttpRequest req = HttpRequest.newBuilder()
                .uri(URI.create(BASE_URL + "/chats?userId=" + currentUserId))
                .GET()
                .build();

        CompletableFuture.supplyAsync(() -> send(req))
                .thenAccept(body -> {
                    List<ChatItem> parsed = parseChats(body);
                    Platform.runLater(() -> {
                        chats.setAll(parsed);
                        if (chats.isEmpty()) {
                            activeChatTitle.setText("Выберите чат");
                            messagesBox.getChildren().clear();
                            showPlaceholder();
                            statusLabel.setText("Пока нет чатов");
                            return;
                        }
                        ChatItem toSelect = null;
                        if (targetId != null) {
                            for (ChatItem item : chats) {
                                if (item.id() == targetId) {
                                    toSelect = item;
                                    break;
                                }
                            }
                        }
                        if (toSelect == null) {
                            toSelect = chats.getFirst();
                        }
                        chatListView.getSelectionModel().select(toSelect);
                        statusLabel.setText("Чатов: " + parsed.size());
                    });
                })
                .exceptionally(ex -> {
                    Platform.runLater(() -> statusLabel.setText("Сервер недоступен"));
                    return null;
                });
    }

    private void loadMessages(ChatItem chat) {
        activeChatTitle.setText(chat.title());
        messagesBox.getChildren().clear();
        statusLabel.setText("Загружаем сообщения...");

        HttpRequest req = HttpRequest.newBuilder()
                .uri(URI.create(BASE_URL + "/chats/" + chat.id() + "/messages"))
                .GET()
                .build();

        CompletableFuture.supplyAsync(() -> send(req))
                .thenAccept(body -> {
                    List<ChatMsg> parsed = parseMessages(body);
                    Platform.runLater(() -> {
                        messagesBox.getChildren().clear();
                        for (ChatMsg msg : parsed) {
                            messagesBox.getChildren().add(renderBubble(msg));
                        }
                        statusLabel.setText("Сообщений: " + parsed.size());
                        scrollToBottom();
                    });
                })
                .exceptionally(ex -> {
                    Platform.runLater(() -> statusLabel.setText("Ошибка загрузки сообщений"));
                    return null;
                });
    }

    @FXML
    private void onSend() {
        String text = messageField.getText() == null ? "" : messageField.getText().trim();
        ChatItem chat = chatListView.getSelectionModel().getSelectedItem();
        if (text.isEmpty()) {
            return;
        }
        if (chat == null) {
            statusLabel.setText("Выберите чат");
            return;
        }

        String json = """
                {"senderId":%d,"senderName":"%s","text":"%s"}
                """.formatted(
                currentUserId == null ? 0L : currentUserId,
                ApiClient.escapeJson(currentDisplayName),
                ApiClient.escapeJson(text)
        );

        HttpRequest req = HttpRequest.newBuilder()
                .uri(URI.create(BASE_URL + "/chats/" + chat.id() + "/messages"))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(json, StandardCharsets.UTF_8))
                .build();

        CompletableFuture.supplyAsync(() -> sendAllowingErrors(req))
                .thenAccept(res -> Platform.runLater(() -> {
                    if (!res.ok()) {
                        statusLabel.setText(errorText(res));
                        return;
                    }
                    messageField.clear();
                    loadMessages(chat);
                    loadChats(chat.id());
                }))
                .exceptionally(ex -> {
                    Platform.runLater(() -> statusLabel.setText("Не удалось отправить"));
                    return null;
                });
    }

    @FXML
    private void onProfile() {
        if (overlay != null || currentUserId == null) {
            return;
        }
        CompletableFuture.supplyAsync(() -> ApiClient.get("/profile?userId=" + currentUserId))
                .thenAccept(res -> Platform.runLater(() -> {
                    if (!res.ok()) {
                        statusLabel.setText(errorText(res));
                        return;
                    }
                    String name = ApiClient.extractString(res.body(), "name");
                    String description = ApiClient.extractString(res.body(), "description");
                    showProfileOverlay(
                            name == null ? currentDisplayName : name,
                            description == null ? "" : description
                    );
                }))
                .exceptionally(ex -> {
                    Platform.runLater(() -> statusLabel.setText("Сервер недоступен"));
                    return null;
                });
    }

    private void showProfileOverlay(String name, String description) {
        if (overlay != null) {
            return;
        }
        Region line = new Region();
        line.getStyleClass().add("modal-line");

        Label title = new Label("Профиль");
        title.getStyleClass().add("modal-title");

        Label nameCaption = new Label("Имя:");
        nameCaption.getStyleClass().add("hint");
        TextField nameField = new TextField(name == null ? "" : name);
        nameField.getStyleClass().add("field");
        nameField.setPromptText("имя");

        Label descCaption = new Label("О себе:");
        descCaption.getStyleClass().add("hint");
        TextArea descArea = new TextArea(description == null ? "" : description);
        descArea.getStyleClass().add("field");
        descArea.setPromptText("расскажите о себе");
        descArea.setPrefRowCount(3);
        descArea.setWrapText(true);

        Label error = new Label();
        error.getStyleClass().add("error");
        error.setMinHeight(22);

        Button cancel = new Button("Отмена");
        cancel.getStyleClass().add("button-neon");
        Button save = new Button("Сохранить");
        save.getStyleClass().add("button-neon");
        cancel.setOnAction(e -> hideOverlay());
        save.setOnAction(e -> {
            String newName = nameField.getText() == null ? "" : nameField.getText().trim();
            String newDescription = descArea.getText() == null ? "" : descArea.getText().trim();
            if (newName.isEmpty()) {
                error.setText("Имя не может быть пустым");
                return;
            }
            if (newName.length() > 20) {
                error.setText("Имя не должно быть длиннее 20 символов");
                return;
            }
            if (newDescription.length() > 150) {
                error.setText("Описание не должно быть длиннее 150 символов");
                return;
            }
            error.setText("");
            saveProfile(newName, newDescription, error);
        });

        HBox buttons = new HBox(12, cancel, save);
        buttons.setAlignment(Pos.CENTER);

        VBox dialog = buildDialog(title, line, nameCaption, nameField, descCaption, descArea, error, buttons);
        dialog.setMaxWidth(420);
        showOverlay(dialog);
    }

    private void saveProfile(String newName, String newDescription, Label error) {
        String json = """
                {"userId":%d,"name":"%s","description":"%s"}
                """.formatted(
                currentUserId,
                ApiClient.escapeJson(newName),
                ApiClient.escapeJson(newDescription)
        );
        CompletableFuture.supplyAsync(() -> ApiClient.putJson("/profile", json))
                .thenAccept(res -> Platform.runLater(() -> {
                    if (!res.ok()) {
                        error.setText(errorText(res));
                        return;
                    }
                    currentDisplayName = newName;
                    currentUserLabel.setText("Здравствуйте, " + currentDisplayName);
                    hideOverlay();
                    ChatItem selected = chatListView.getSelectionModel().getSelectedItem();
                    loadChats(selected == null ? null : selected.id());
                    statusLabel.setText("Профиль сохранён");
                }))
                .exceptionally(ex -> {
                    Platform.runLater(() -> error.setText("Сервер недоступен"));
                    return null;
                });
    }

    @FXML
    private void onExport() {
        ChatItem chat = chatListView.getSelectionModel().getSelectedItem();
        if (chat == null) {
            statusLabel.setText("Выберите чат");
            return;
        }
        HttpRequest req = HttpRequest.newBuilder()
                .uri(URI.create(BASE_URL + "/chats/" + chat.id() + "/report.csv"))
                .GET()
                .build();
        CompletableFuture.supplyAsync(() -> sendAllowingErrors(req))
                .thenAccept(res -> Platform.runLater(() -> {
                    if (!res.ok()) {
                        statusLabel.setText(errorText(res));
                        return;
                    }
                    FileChooser chooser = new FileChooser();
                    chooser.setTitle("Экспорт отчёта");
                    chooser.setInitialFileName("chat-" + chat.id() + "-report.csv");
                    chooser.getExtensionFilters().add(
                            new FileChooser.ExtensionFilter("CSV", "*.csv")
                    );
                    File file = chooser.showSaveDialog(rootStack.getScene().getWindow());
                    if (file == null) {
                        return;
                    }
                    try {
                        Files.writeString(file.toPath(), res.body(), StandardCharsets.UTF_8);
                        statusLabel.setText("Отчёт сохранён: " + file.getName());
                    } catch (Exception e) {
                        statusLabel.setText("Не удалось сохранить файл");
                    }
                }))
                .exceptionally(ex -> {
                    Platform.runLater(() -> statusLabel.setText("Сервер недоступен"));
                    return null;
                });
    }

    @FXML
    private void onNewChat() {
        if (overlay != null) {
            return;
        }
        Label title = new Label("Добавить чат");
        title.getStyleClass().add("modal-title");
        title.setWrapText(true);

        Label prompt = new Label("Введите логин пользователя:");
        prompt.getStyleClass().add("hint");

        TextField loginField = new TextField();
        loginField.getStyleClass().add("field");
        loginField.setPromptText("логин");

        Label error = new Label();
        error.getStyleClass().add("error");
        error.setMinHeight(22);

        Button cancel = new Button("Отмена");
        cancel.getStyleClass().add("button-neon");
        Button add = new Button("Добавить");
        add.getStyleClass().add("button-neon");
        add.setDefaultButton(true);

        Runnable submit = () -> {
            String targetLogin = loginField.getText() == null ? "" : loginField.getText().trim();
            if (targetLogin.isEmpty()) {
                error.setText("Введите логин");
                return;
            }
            error.setText("");
            openChatByLogin(targetLogin, error);
        };
        add.setOnAction(e -> submit.run());
        loginField.setOnAction(e -> submit.run());
        cancel.setOnAction(e -> hideOverlay());

        HBox buttons = new HBox(12, cancel, add);
        buttons.setAlignment(Pos.CENTER);

        VBox dialog = buildDialog(title, prompt, loginField, error, buttons);
        showOverlay(dialog);
        Platform.runLater(loginField::requestFocus);
    }

    private void openChatByLogin(String targetLogin, Label error) {
        if (currentUserId == null) {
            error.setText("Нет данных пользователя");
            return;
        }
        String json = """
                {"userId":%d,"login":"%s"}
                """.formatted(currentUserId, ApiClient.escapeJson(targetLogin));

        HttpRequest req = HttpRequest.newBuilder()
                .uri(URI.create(BASE_URL + "/chats/open"))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(json, StandardCharsets.UTF_8))
                .build();

        CompletableFuture.supplyAsync(() -> sendAllowingErrors(req))
                .thenAccept(res -> Platform.runLater(() -> {
                    if (res.status() >= 400) {
                        error.setText(errorText(res));
                        return;
                    }
                    Long chatId = ApiClient.extractLong(res.body(), "id");
                    hideOverlay();
                    loadChats(chatId);
                }))
                .exceptionally(ex -> {
                    Platform.runLater(() -> error.setText("Сервер недоступен"));
                    return null;
                });
    }

    private void showDeleteConfirm(ChatItem chat) {
        if (overlay != null) {
            return;
        }
        Region line = new Region();
        line.getStyleClass().add("modal-line");

        Label title = new Label("Вы уверены, что хотите удалить?");
        title.getStyleClass().add("modal-title");
        title.setWrapText(true);

        Button cancel = new Button("Отмена");
        cancel.getStyleClass().add("button-neon");
        Button confirm = new Button("Подтвердить");
        confirm.getStyleClass().add("button-danger");
        cancel.setOnAction(e -> hideOverlay());
        confirm.setOnAction(e -> deleteChat(chat));

        HBox buttons = new HBox(12, cancel, confirm);
        buttons.setAlignment(Pos.CENTER);

        VBox dialog = buildDialog(line, title, buttons);
        showOverlay(dialog);
    }

    private void deleteChat(ChatItem chat) {
        if (currentUserId == null) {
            return;
        }
        HttpRequest req = HttpRequest.newBuilder()
                .uri(URI.create(BASE_URL + "/chats/" + chat.id() + "?userId=" + currentUserId))
                .DELETE()
                .build();

        CompletableFuture.supplyAsync(() -> sendAllowingErrors(req))
                .thenAccept(res -> Platform.runLater(() -> {
                    if (res.status() >= 400) {
                        statusLabel.setText(errorText(res));
                        hideOverlay();
                        return;
                    }
                    hideOverlay();
                    ChatItem selected = chatListView.getSelectionModel().getSelectedItem();
                    if (selected != null && selected.id() == chat.id()) {
                        chatListView.getSelectionModel().clearSelection();
                        messagesBox.getChildren().clear();
                        activeChatTitle.setText("Выберите чат");
                        showPlaceholder();
                    }
                    loadChats(null);
                }))
                .exceptionally(ex -> {
                    Platform.runLater(() -> {
                        statusLabel.setText("Сервер недоступен");
                        hideOverlay();
                    });
                    return null;
                });
    }

    @FXML
    private void onLogout() throws Exception {
        if (refreshTimeline != null) {
            refreshTimeline.stop();
        }
        MessengerClientApplication.showLogin();
    }

    private VBox buildDialog(Node... children) {
        VBox dialog = new VBox();
        dialog.getStyleClass().add("modal-dialog");
        dialog.setAlignment(Pos.CENTER);
        dialog.setSpacing(14);
        dialog.setMaxWidth(380);
        dialog.setMaxHeight(Region.USE_PREF_SIZE);
        dialog.setPadding(new Insets(22, 26, 22, 26));
        dialog.getChildren().addAll(children);
        return dialog;
    }

    private void showOverlay(VBox dialog) {
        StackPane layer = new StackPane(dialog);
        layer.getStyleClass().add("modal-overlay");
        layer.setAlignment(Pos.CENTER);
        layer.setOnMouseClicked(e -> e.consume());
        overlay = layer;
        rootStack.getChildren().add(layer);
    }

    private void hideOverlay() {
        if (overlay != null) {
            rootStack.getChildren().remove(overlay);
            overlay = null;
        }
    }

    private void showPlaceholder() {
        messagesBox.getChildren().clear();
        Label hint = new Label("Выберите, кому бы хотели написать");
        hint.getStyleClass().add("placeholder");
        VBox wrapper = new VBox(hint);
        wrapper.setAlignment(Pos.CENTER);
        wrapper.setMinHeight(260);
        VBox.setVgrow(wrapper, Priority.ALWAYS);
        messagesBox.getChildren().add(wrapper);
    }

    private String send(HttpRequest req) {
        ApiClient.Response res = sendAllowingErrors(req);
        if (!res.ok()) {
            throw new RuntimeException("HTTP " + res.status());
        }
        return res.body();
    }

    private ApiClient.Response sendAllowingErrors(HttpRequest req) {
        try {
            HttpResponse<String> res = httpClient.send(req, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            return new ApiClient.Response(res.statusCode(), res.body());
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }

    private String errorText(ApiClient.Response res) {
        String detail = ApiClient.extractString(res.body(), "detail");
        String message = ApiClient.extractString(res.body(), "message");
        if (detail != null && !detail.isBlank()) {
            return detail;
        }
        if (message != null && !message.isBlank()) {
            return message;
        }
        return ApiClient.errorMessage(res);
    }

    private HBox renderBubble(ChatMsg msg) {
        Label author = new Label(msg.author());
        author.getStyleClass().add("msg-author");

        Label body = new Label(msg.text());
        body.getStyleClass().add("msg-text");
        body.setWrapText(true);

        Label time = new Label(msg.time());
        time.getStyleClass().add("msg-time");

        VBox bubble = new VBox(3, author, body, time);
        bubble.getStyleClass().add(msg.outgoing() ? "bubble-out" : "bubble-in");
        bubble.setMaxWidth(460);

        HBox row = new HBox(bubble);
        row.setAlignment(msg.outgoing() ? Pos.CENTER_RIGHT : Pos.CENTER_LEFT);

        double offset = msg.outgoing() ? 16 : -16;
        row.setTranslateX(offset);
        row.setOpacity(0);
        FadeTransition fade = new FadeTransition(javafx.util.Duration.millis(200), row);
        fade.setFromValue(0);
        fade.setToValue(1);
        TranslateTransition slide = new TranslateTransition(javafx.util.Duration.millis(200), row);
        slide.setFromX(offset);
        slide.setToX(0);
        new ParallelTransition(fade, slide).play();
        return row;
    }

    private void scrollToBottom() {
        Platform.runLater(() -> messagesScroll.setVvalue(1.0));
    }

    private List<ChatItem> parseChats(String json) {
        List<ChatItem> result = new ArrayList<>();
        Matcher m = Pattern.compile("\\{[^{}]*\\}").matcher(json);
        while (m.find()) {
            String obj = m.group();
            Long id = ApiClient.extractLong(obj, "id");
            String title = ApiClient.extractString(obj, "title");
            String lastMessage = ApiClient.extractString(obj, "lastMessage");
            if (id != null) {
                result.add(new ChatItem(
                        id,
                        (title == null || title.isBlank()) ? "Чат #" + id : title,
                        lastMessage == null ? "" : lastMessage
                ));
            }
        }
        return result;
    }

    private List<ChatMsg> parseMessages(String json) {
        List<ChatMsg> result = new ArrayList<>();
        Matcher m = Pattern.compile("\\{[^{}]*\\}").matcher(json);
        while (m.find()) {
            String obj = m.group();
            Long senderId = ApiClient.extractLong(obj, "senderId");
            String author = ApiClient.extractString(obj, "senderName");
            String text = ApiClient.extractString(obj, "text");
            String sentAt = ApiClient.extractString(obj, "sentAt");
            if (text != null) {
                String who = (author == null || author.isBlank()) ? "user" : author;
                long sid = senderId == null ? -1L : senderId;
                boolean outgoing = currentUserId != null && sid == currentUserId;
                result.add(new ChatMsg(sid, who, text, formatTime(sentAt), outgoing));
            }
        }
        return result;
    }

    private static String formatTime(String sentAt) {
        if (sentAt != null && !sentAt.isBlank()) {
            try {
                OffsetDateTime dateTime = OffsetDateTime.parse(sentAt);
                return dateTime.atZoneSameInstant(ZoneId.systemDefault())
                        .toLocalTime()
                        .format(TIME_FMT);
            } catch (Exception ignored) {
            }
        }
        return LocalTime.now().format(TIME_FMT);
    }

    private final class ChatCell extends ListCell<ChatItem> {
        private final Label titleLabel = new Label();
        private final Label previewLabel = new Label();
        private final Region spacer = new Region();
        private final SVGPath trash = new SVGPath();
        private final VBox textBox = new VBox(2, titleLabel, previewLabel);
        private final HBox box = new HBox(8);

        private ChatCell() {
            titleLabel.getStyleClass().add("chat-cell-title");
            previewLabel.getStyleClass().add("chat-cell-preview");
            previewLabel.setMaxWidth(150);
            textBox.setMaxWidth(Double.MAX_VALUE);
            HBox.setHgrow(textBox, Priority.ALWAYS);
            HBox.setHgrow(spacer, Priority.ALWAYS);

            trash.setContent(TRASH_PATH);
            trash.getStyleClass().add("trash-icon");
            trash.setVisible(false);

            trash.setOnMousePressed(e -> e.consume());
            trash.setOnMouseClicked(e -> {
                e.consume();
                ChatItem item = getItem();
                if (item != null) {
                    showDeleteConfirm(item);
                }
            });

            box.setAlignment(Pos.CENTER_LEFT);
            box.getChildren().addAll(textBox, spacer, trash);

            hoverProperty().addListener((obs, wasHovered, isHovered) ->
                    trash.setVisible(isHovered && getItem() != null));
        }

        @Override
        protected void updateItem(ChatItem item, boolean empty) {
            super.updateItem(item, empty);
            if (empty || item == null) {
                setGraphic(null);
                setText(null);
                trash.setVisible(false);
                return;
            }
            setText(null);
            titleLabel.setText(item.title());
            previewLabel.setText(item.lastMessage() == null || item.lastMessage().isBlank()
                    ? "Нет сообщений"
                    : item.lastMessage());
            trash.setVisible(isHover());
            setGraphic(box);
        }
    }
}
