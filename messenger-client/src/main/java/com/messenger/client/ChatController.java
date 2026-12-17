package com.messenger.client;

import javafx.animation.FadeTransition;
import javafx.animation.KeyFrame;
import javafx.animation.ParallelTransition;
import javafx.animation.PauseTransition;
import javafx.animation.Timeline;
import javafx.animation.TranslateTransition;
import javafx.application.Platform;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.event.EventHandler;
import javafx.fxml.FXML;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.geometry.Rectangle2D;
import javafx.geometry.Side;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ContextMenu;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import javafx.scene.control.MenuItem;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.control.Tooltip;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.input.Clipboard;
import javafx.scene.input.ClipboardContent;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.shape.Circle;
import javafx.scene.shape.SVGPath;
import javafx.scene.text.Text;
import javafx.stage.FileChooser;

import java.io.File;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class ChatController {
    private static final String BASE_URL = "http://localhost:8080/api";
    private static final DateTimeFormatter TIME_FMT = DateTimeFormatter.ofPattern("HH:mm");
    private static final String TRASH_PATH =
            "M6 19c0 1.1.9 2 2 2h8c1.1 0 2-.9 2-2V7H6v12zM19 4h-3.5l-1-1h-5l-1 1H5v2h14V4z";
    private static final String ARROW_PATH =
            "M4 11h12.17l-5.59-5.59L12 4l8 8-8 8-1.41-1.41L16.17 13H4z";
    private static final String PENCIL_PATH =
            "M3 17.25V21h3.75L17.81 9.94l-3.75-3.75L3 17.25zM20.71 7.04c.39-.39.39-1.02 0-1.41l-2.34-2.34a.9959.9959 0 0 0-1.41 0l-1.83 1.83 3.75 3.75 1.83-1.83z";
    private static final String PIN_PATH =
            "M16 9V4h1c.55 0 1-.45 1-1s-.45-1-1-1H7c-.55 0-1 .45-1 1s.45 1 1 1h1v5c0 1.66-1.34 3-3 3v2h5.97v7l1 1 1-1v-7H19v-2c-1.66 0-3-1.34-3-3z";
    private static final int MESSAGE_LIMIT = 1000;
    private static final int COUNTER_THRESHOLD = 700;
    private static final String[] MONTHS_GENITIVE = {
            "января", "февраля", "марта", "апреля", "мая", "июня",
            "июля", "августа", "сентября", "октября", "ноября", "декабря"
    };
    private static final String[] TYPING_FRAMES = {"•◦◦", "◦•◦", "◦◦•"};
    private static final long TYPING_REFRESH_MS = 500;

    @FXML
    private StackPane rootStack;
    @FXML
    private Label currentUserLabel;
    @FXML
    private StackPane sidebarAvatar;
    @FXML
    private ListView<ChatItem> chatListView;
    @FXML
    private StackPane chatHeaderAvatar;
    @FXML
    private Label activeChatTitle;
    @FXML
    private Label activeChatActivity;
    @FXML
    private Label statusLabel;
    @FXML
    private ScrollPane messagesScroll;
    @FXML
    private VBox messagesBox;
    @FXML
    private Label stickyDateLabel;
    @FXML
    private TextArea messageField;
    @FXML
    private Button sendButton;
    @FXML
    private StackPane inputFieldContainer;
    private Label charCounterLabel;
    @FXML
    private HBox replyBar;
    @FXML
    private Label replyBarCaption;
    @FXML
    private Label replyBarText;
    @FXML
    private Label typingStatusLabel;

    private final HttpClient httpClient = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(5))
            .build();

    private final ObservableList<ChatItem> chats = FXCollections.observableArrayList();
    private final Map<Long, ChatMsg> renderedMessages = new LinkedHashMap<>();
    private final Map<Long, BubbleRef> bubblesById = new HashMap<>();
    private final Map<String, Node> dateSeparators = new HashMap<>();

    private Long currentUserId;
    private String currentLogin = "demo";
    private String currentDisplayName = "demo";
    private Long currentChatId;
    private Node overlay;
    private RealtimeClient realtimeClient;
    private final Map<Long, PauseTransition> typingExpiry = new HashMap<>();

    private Long activeReferenceId;
    private Long editingMessageId;
    private Long replyToId;
    private VBox highlightedBubble;
    private ContextMenu messageMenu;
    private ContextMenu chatMenu;
    private Button unreadJumpButton;
    private boolean markingRead;
    private boolean pendingScrollToBottom;
    private Timeline inputTypingAnimation;
    private boolean inputTypingShown;
    private int inputTypingFrame;
    private Long lastTypingChatId;
    private long lastTypingSentAt;
    private boolean ownTypingSent;

    private Long currentPartnerId;
    private boolean partnerOnline;
    private String partnerLastActive;
    private boolean partnerHideActivity;
    private Label partnerCardActivityLabel;
    private Long partnerCardUserId;
    private Label ownProfileActivityLabel;
    private boolean ownProfileOnline;
    private String ownProfileLastActive;
    private boolean ownProfileHideActivity;
    private Timeline presenceRefreshTimeline;

    private record ChatItem(long id, String title, String lastMessage, int unreadCount, String avatarPath, boolean pinned, boolean typing) {
        @Override
        public String toString() {
            return title;
        }
    }

    private record ChatMsg(
            long id,
            long senderId,
            String author,
            String text,
            String time,
            boolean outgoing,
            long replyToId,
            String replyAuthor,
            String replyText,
            boolean edited,
            boolean read,
            long sentAtMillis,
            String dateKey,
            String dateLabel
    ) {}

    private static final class BubbleRef {
        HBox row;
        VBox bubble;
        Label quoteLabel;
        Label authorLabel;
        Label bodyLabel;
        Label timeLabel;
        Label editedLabel;
        Label checksLabel;
    }

    @FXML
    public void initialize() {
        chatListView.setItems(chats);
        chatListView.setCellFactory(list -> new ChatCell());
        SmoothScroll.install(chatListView);
        SmoothScroll.install(messagesScroll);

        messageField.setMinHeight(Region.USE_PREF_SIZE);
        messageField.setMaxHeight(150);
        charCounterLabel = new Label();
        charCounterLabel.getStyleClass().add("char-counter");
        charCounterLabel.setMouseTransparent(true);
        charCounterLabel.setVisible(false);
        inputFieldContainer.getChildren().add(charCounterLabel);
        StackPane.setAlignment(charCounterLabel, Pos.BOTTOM_RIGHT);
        StackPane.setMargin(charCounterLabel, new Insets(0, 26, 4, 0));
        setSendButtonIcon(false);
        messageField.textProperty().addListener((obs, oldText, newText) -> {
            updateInputHeight();
            updateCharCounter();
            handleOwnTyping(newText);
        });
        messageField.widthProperty().addListener((obs, oldWidth, newWidth) -> updateInputHeight());
        messageField.addEventFilter(KeyEvent.KEY_PRESSED, e -> {
            if (e.getCode() == KeyCode.ENTER && !e.isShiftDown()) {
                e.consume();
                onSend();
            }
        });
        Platform.runLater(this::updateInputHeight);

        if (stickyDateLabel != null) {
            StackPane.setAlignment(stickyDateLabel, Pos.TOP_CENTER);
            StackPane.setMargin(stickyDateLabel, new Insets(8, 0, 0, 0));
        }
        if (typingStatusLabel != null) {
            StackPane.setAlignment(typingStatusLabel, Pos.BOTTOM_LEFT);
            StackPane.setMargin(typingStatusLabel, new Insets(0, 0, 10, 18));
        }
        messagesScroll.vvalueProperty().addListener((obs, oldVal, newVal) -> updateStickyDate());
        chatListView.getSelectionModel().selectedItemProperty().addListener((obs, oldVal, newVal) -> {
            if (newVal != null) {
                loadMessages(newVal);
            }
            refreshInputTypingStatus();
        });

        unreadJumpButton = new Button();
        unreadJumpButton.getStyleClass().add("unread-jump");
        unreadJumpButton.setVisible(false);
        unreadJumpButton.setOnAction(e -> {
            scrollToBottom();
            if (currentChatId != null) {
                markChatRead(currentChatId);
            }
        });
        StackPane.setAlignment(unreadJumpButton, Pos.BOTTOM_RIGHT);
        StackPane.setMargin(unreadJumpButton, new Insets(0, 28, 96, 0));
        rootStack.getChildren().add(unreadJumpButton);

        rootStack.sceneProperty().addListener((obs, oldScene, newScene) -> {
            if (newScene == null) {
                return;
            }
            Runnable attach = () -> {
                if (newScene.getWindow() != null) {
                    newScene.getWindow().focusedProperty().addListener((o, was, now) -> {
                        if (now) {
                            markReadIfAtBottom();
                        }
                    });
                }
            };
            if (newScene.getWindow() != null) {
                attach.run();
            } else {
                newScene.windowProperty().addListener((o, ow, nw) -> attach.run());
            }
        });

        presenceRefreshTimeline = new Timeline(new KeyFrame(
                javafx.util.Duration.seconds(30),
                e -> refreshPresenceLabels()
        ));
        presenceRefreshTimeline.setCycleCount(Timeline.INDEFINITE);
        presenceRefreshTimeline.play();
    }

    public void setCurrentUser(Long userId, String login, String displayName) {
        this.currentUserId = userId;
        this.currentLogin = (login == null || login.isBlank()) ? "demo" : login.trim();
        this.currentDisplayName = (displayName == null || displayName.isBlank())
                ? this.currentLogin
                : displayName.trim();
        if (currentUserLabel != null) {
            currentUserLabel.setText(currentDisplayName);
        }
        setSidebarAvatar(currentDisplayName, null);
        loadMyAvatar();
        clearReferenceState(true);
        showPlaceholder();
        loadChats(null);
        startRealtime();
    }

    private void startRealtime() {
        if (currentUserId == null) {
            return;
        }
        if (realtimeClient != null) {
            realtimeClient.close();
        }
        realtimeClient = new RealtimeClient(currentUserId, new RealtimeClient.Listener() {
            @Override
            public void onConnected() {
                Platform.runLater(ChatController.this::resyncState);
            }

            @Override
            public void onEvent(String json) {
                Platform.runLater(() -> handleRealtimeEvent(json));
            }
        });
        realtimeClient.connect();
    }

    private void resyncState() {
        ChatItem selected = chatListView.getSelectionModel().getSelectedItem();
        Long target = selected != null ? selected.id() : currentChatId;
        loadChats(target);
        if (selected != null && (currentChatId == null || currentChatId != selected.id())) {
            loadMessages(selected);
        }
    }

    private void handleRealtimeEvent(String json) {
        String type = ApiClient.extractString(json, "type");
        if (type == null) {
            return;
        }
        Long chatId = ApiClient.extractLong(json, "chatId");
        switch (type) {
            case "message.created" -> {
                if (chatId != null) {
                    mergeMessages(chatId, parseMessages(json), true);
                }
            }
            case "message.updated" -> {
                if (chatId != null) {
                    mergeMessages(chatId, parseMessages(json), false);
                }
            }
            case "message.deleted" -> {
                Long messageId = ApiClient.extractLong(json, "messageId");
                if (chatId != null && messageId != null
                        && currentChatId != null && currentChatId.equals(chatId)) {
                    List<ChatMsg> remaining = new ArrayList<>();
                    for (ChatMsg msg : renderedMessages.values()) {
                        if (msg.id() != messageId) {
                            remaining.add(msg);
                        }
                    }
                    remaining.sort(ChatController::compareMessages);
                    applyMessages(chatId, remaining, false, false);
                }
            }
            case "chats.updated" -> applyChatsUpdate(parseChats(json), false);
            case "messages.read" -> {
                if (chatId != null && currentChatId != null && currentChatId.equals(chatId)) {
                    ChatItem selected = chatListView.getSelectionModel().getSelectedItem();
                    if (selected != null && selected.id() == chatId) {
                        loadMessages(selected);
                    }
                }
            }
            case "typing" -> {
                Long userId = ApiClient.extractLong(json, "userId");
                boolean typing = json.contains("\"typing\":true");
                if (chatId != null && userId != null) {
                    applyTypingEvent(chatId, userId, typing);
                }
            }
            case "presence" -> {
                Long userId = ApiClient.extractLong(json, "userId");
                if (userId != null) {
                    boolean online = json.contains("\"online\":true");
                    boolean hideActivity = json.contains("\"hideActivity\":true");
                    String lastActive = ApiClient.extractString(json, "lastActive");
                    applyPartnerPresence(userId, online, lastActive, hideActivity);
                }
            }
            default -> {
            }
        }
    }

    private void applyPartnerPresence(Long partnerId, boolean online, String lastActive, boolean hideActivity) {
        if (partnerId == null) {
            return;
        }
        if (currentPartnerId != null && currentPartnerId.equals(partnerId)) {
            partnerOnline = online;
            partnerLastActive = lastActive;
            partnerHideActivity = hideActivity;
            updateActivityLabel(activeChatActivity, online, lastActive, hideActivity);
        }
        if (partnerCardUserId != null && partnerCardUserId.equals(partnerId)) {
            updateActivityLabel(partnerCardActivityLabel, online, lastActive, hideActivity);
        }
    }

    private void refreshPresenceLabels() {
        if (currentPartnerId != null && activeChatActivity != null) {
            updateActivityLabel(activeChatActivity, partnerOnline, partnerLastActive, partnerHideActivity);
        }
        if (partnerCardUserId != null && partnerCardActivityLabel != null && currentPartnerId != null
                && partnerCardUserId.equals(currentPartnerId)) {
            updateActivityLabel(partnerCardActivityLabel, partnerOnline, partnerLastActive, partnerHideActivity);
        }
        if (ownProfileActivityLabel != null) {
            updateActivityLabel(ownProfileActivityLabel, ownProfileOnline, ownProfileLastActive, ownProfileHideActivity);
        }
    }

    private static void updateActivityLabel(
            Label label,
            boolean online,
            String lastActive,
            boolean hideActivity
    ) {
        if (label == null) {
            return;
        }
        label.setText(formatActivity(online, lastActive, hideActivity));
        label.getStyleClass().removeAll("activity-online", "activity-offline");
        label.getStyleClass().add(online ? "activity-online" : "activity-offline");
    }

    private void clearHeaderActivity() {
        currentPartnerId = null;
        partnerOnline = false;
        partnerLastActive = null;
        partnerHideActivity = false;
        if (activeChatActivity != null) {
            activeChatActivity.setText("");
            activeChatActivity.getStyleClass().removeAll("activity-online", "activity-offline");
        }
    }

    private static String formatActivity(boolean online, String lastActive, boolean hideActivity) {
        if (online) {
            return "В сети";
        }
        if (hideActivity) {
            return "Был(а) недавно";
        }
        OffsetDateTime active;
        try {
            active = lastActive == null || lastActive.isBlank() ? null : OffsetDateTime.parse(lastActive);
        } catch (Exception e) {
            active = null;
        }
        if (active == null) {
            return "Был(а) недавно";
        }
        var zone = ZoneId.systemDefault();
        var activeZoned = active.atZoneSameInstant(zone);
        var now = OffsetDateTime.now().atZoneSameInstant(zone);
        long seconds = Duration.between(activeZoned, now).getSeconds();
        if (seconds < 60) {
            return "Был(а) в сети только что";
        }
        if (seconds < 3600) {
            long minutes = seconds / 60;
            return "Был(а) в сети " + minutes + " " + plural(minutes, "минуту", "минуты", "минут") + " назад";
        }
        LocalDate today = now.toLocalDate();
        LocalDate date = activeZoned.toLocalDate();
        if (date.equals(today)) {
            return "Был(а) в сети сегодня в " + activeZoned.format(TIME_FMT);
        }
        if (date.equals(today.minusDays(1))) {
            return "Был(а) в сети вчера в " + activeZoned.format(TIME_FMT);
        }
        String dateText = date.getDayOfMonth() + " " + MONTHS_GENITIVE[date.getMonthValue() - 1];
        if (date.getYear() != today.getYear()) {
            dateText = dateText + " " + date.getYear();
        }
        return "Был(а) в сети " + dateText;
    }

    private static String plural(long value, String one, String few, String many) {
        long mod10 = value % 10;
        long mod100 = value % 100;
        if (mod10 == 1 && mod100 != 11) {
            return one;
        }
        if (mod10 >= 2 && mod10 <= 4 && (mod100 < 12 || mod100 > 14)) {
            return few;
        }
        return many;
    }

    private void applyTypingEvent(long chatId, long userId, boolean typing) {
        if (currentUserId != null && userId == currentUserId) {
            return;
        }
        boolean changed = false;
        for (int i = 0; i < chats.size(); i++) {
            ChatItem item = chats.get(i);
            if (item.id() == chatId && item.typing() != typing) {
                chats.set(i, new ChatItem(item.id(), item.title(), item.lastMessage(), item.unreadCount(),
                        item.avatarPath(), item.pinned(), typing));
                changed = true;
            }
        }
        scheduleTypingExpiry(chatId, typing);
        if (changed) {
            refreshInputTypingStatus();
        }
    }

    private void scheduleTypingExpiry(long chatId, boolean typing) {
        PauseTransition existing = typingExpiry.remove(chatId);
        if (existing != null) {
            existing.stop();
        }
        if (!typing) {
            return;
        }
        PauseTransition pause = new PauseTransition(javafx.util.Duration.seconds(4.5));
        pause.setOnFinished(e -> {
            typingExpiry.remove(chatId);
            applyTypingEvent(chatId, -1L, false);
        });
        typingExpiry.put(chatId, pause);
        pause.play();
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
            Platform.runLater(() -> applyChatsUpdate(parsed, true));
        });
    }

    private void applyChatsUpdate(List<ChatItem> parsed, boolean reloadSelectedIfSame) {
        ChatItem selected = chatListView.getSelectionModel().getSelectedItem();
        if (parsed.equals(new ArrayList<>(chats))) {
            if (reloadSelectedIfSame && selected != null && currentChatId != null) {
                loadMessages(selected);
            }
            refreshInputTypingStatus();
            return;
        }
        Long selectedId = selected == null ? null : selected.id();
        chats.setAll(parsed);
        syncTypingExpiry(parsed);
        if (chats.isEmpty()) {
            activeChatTitle.setText("Выберите чат");
            clearHeaderActivity();
            messagesBox.getChildren().clear();
            showPlaceholder();
            refreshInputTypingStatus();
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
        refreshInputTypingStatus();
    }

    private void syncTypingExpiry(List<ChatItem> items) {
        Set<Long> typingIds = new HashSet<>();
        for (ChatItem item : items) {
            if (item.typing()) {
                typingIds.add(item.id());
                if (!typingExpiry.containsKey(item.id())) {
                    scheduleTypingExpiry(item.id(), true);
                }
            }
        }
        for (Long chatId : new ArrayList<>(typingExpiry.keySet())) {
            if (!typingIds.contains(chatId)) {
                scheduleTypingExpiry(chatId, false);
            }
        }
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
                        syncTypingExpiry(parsed);
                        if (chats.isEmpty()) {
                            activeChatTitle.setText("Выберите чат");
                            clearHeaderActivity();
                            messagesBox.getChildren().clear();
                            showPlaceholder();
                            refreshInputTypingStatus();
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
                        refreshInputTypingStatus();
                        statusLabel.setText("Чатов: " + parsed.size());
                    });
                })
                .exceptionally(ex -> {
                    Platform.runLater(() -> statusLabel.setText("Сервер недоступен"));
                    return null;
                });
    }

    private void loadMessages(ChatItem chat) {
        boolean chatChanged = currentChatId == null || currentChatId != chat.id();
        if (chatChanged) {
            if (ownTypingSent && lastTypingChatId != null) {
                sendTyping(lastTypingChatId, false);
                ownTypingSent = false;
                lastTypingChatId = null;
            }
            clearReferenceState(true);
            currentChatId = chat.id();
            renderedMessages.clear();
            bubblesById.clear();
            dateSeparators.clear();
            messagesBox.getChildren().clear();
            if (stickyDateLabel != null) {
                stickyDateLabel.setVisible(false);
            }
            highlightedBubble = null;
            statusLabel.setText("Загружаем сообщения...");
            clearHeaderActivity();
            setHeaderAvatar(chat.title(), null);
            loadHeaderAvatar(chat.id(), chat.title());
        }
        activeChatTitle.setText(chat.title());

        HttpRequest req = HttpRequest.newBuilder()
                .uri(URI.create(BASE_URL + "/chats/" + chat.id() + "/messages"))
                .GET()
                .build();

        CompletableFuture.supplyAsync(() -> send(req))
                .thenAccept(body -> {
                    List<ChatMsg> parsed = parseMessages(body);
                    Platform.runLater(() -> applyMessages(chat.id(), parsed, chatChanged, false));
                })
                .exceptionally(ex -> {
                    Platform.runLater(() -> statusLabel.setText("Ошибка загрузки сообщений"));
                    return null;
                });
    }

    private void mergeMessages(long chatId, List<ChatMsg> incoming, boolean animateNew) {
        if (currentChatId == null || currentChatId != chatId) {
            return;
        }
        Map<Long, ChatMsg> merged = new LinkedHashMap<>(renderedMessages);
        for (ChatMsg msg : incoming) {
            merged.put(msg.id(), msg);
        }
        List<ChatMsg> list = new ArrayList<>(merged.values());
        list.sort(ChatController::compareMessages);
        applyMessages(chatId, list, false, animateNew);
    }

    private void applyMessages(long chatId, List<ChatMsg> parsed, boolean chatChanged, boolean animateNew) {
        if (currentChatId == null || currentChatId != chatId) {
            return;
        }
        boolean wasAtBottom = chatChanged || pendingScrollToBottom || messagesScroll.getVvalue() >= 0.999;
        double oldV = messagesScroll.getVvalue();
        double viewport = messagesScroll.getViewportBounds().getHeight();
        double oldContent = messagesBox.getBoundsInLocal().getHeight();
        double oldOffset = Math.max(0, oldV * Math.max(0, oldContent - viewport));

        Set<Long> newIds = new HashSet<>();
        for (ChatMsg msg : parsed) {
            newIds.add(msg.id());
        }

        Iterator<Map.Entry<Long, BubbleRef>> it = bubblesById.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<Long, BubbleRef> entry = it.next();
            long id = entry.getKey();
            if (!newIds.contains(id)) {
                BubbleRef ref = entry.getValue();
                if (activeReferenceId != null && activeReferenceId == id) {
                    clearReferenceState(true);
                }
                if (highlightedBubble == ref.bubble) {
                    highlightedBubble = null;
                }
                messagesBox.getChildren().remove(ref.row);
                renderedMessages.remove(id);
                it.remove();
            }
        }

        Iterator<Map.Entry<String, Node>> sepIt = dateSeparators.entrySet().iterator();
        while (sepIt.hasNext()) {
            Map.Entry<String, Node> entry = sepIt.next();
            String dateKey = entry.getKey();
            boolean hasMessages = false;
            for (ChatMsg msg : renderedMessages.values()) {
                if (msg.dateKey().equals(dateKey)) {
                    hasMessages = true;
                    break;
                }
            }
            if (!hasMessages) {
                messagesBox.getChildren().remove(entry.getValue());
                sepIt.remove();
            }
        }

        boolean newOutgoing = false;
        for (ChatMsg msg : parsed) {
            BubbleRef ref = bubblesById.get(msg.id());
            if (ref == null) {
                if (msg.outgoing()) {
                    newOutgoing = true;
                }
                ChatMsg successor = null;
                for (ChatMsg rendered : renderedMessages.values()) {
                    if (compareMessages(msg, rendered) < 0
                            && (successor == null || compareMessages(rendered, successor) < 0)) {
                        successor = rendered;
                    }
                }
                Node separator = null;
                if (!dateSeparators.containsKey(msg.dateKey())) {
                    separator = ensureDateSeparator(msg.dateKey(), msg.dateLabel());
                }
                ref = createBubble(msg, animateNew);
                bubblesById.put(msg.id(), ref);
                renderedMessages.put(msg.id(), msg);
                if (successor == null) {
                    if (separator != null) {
                        messagesBox.getChildren().add(separator);
                    }
                    messagesBox.getChildren().add(ref.row);
                } else {
                    Node beforeRow = bubblesById.get(successor.id()).row;
                    int rowIndex = messagesBox.getChildren().indexOf(beforeRow);
                    int insertIndex = rowIndex;
                    if (rowIndex > 0 && !msg.dateKey().equals(successor.dateKey())) {
                        Node prev = messagesBox.getChildren().get(rowIndex - 1);
                        if (prev.getStyleClass().contains("date-separator-row")) {
                            insertIndex = rowIndex - 1;
                        }
                    }
                    if (separator != null) {
                        messagesBox.getChildren().add(insertIndex, separator);
                        insertIndex++;
                    }
                    messagesBox.getChildren().add(insertIndex, ref.row);
                }
            } else {
                ChatMsg previous = renderedMessages.get(msg.id());
                if (!msg.equals(previous)) {
                    updateBubble(ref, msg);
                    renderedMessages.put(msg.id(), msg);
                }
            }
        }

        if (activeReferenceId != null) {
            highlightMessage(activeReferenceId);
        }
        statusLabel.setText("Сообщений: " + parsed.size());

        if (newOutgoing) {
            wasAtBottom = true;
        }
        int unreadIncoming = 0;
        for (ChatMsg msg : parsed) {
            if (!msg.outgoing() && !msg.read()) {
                unreadIncoming++;
            }
        }
        updateUnreadJumpBadge(unreadIncoming);
        if (wasAtBottom && overlay == null && unreadIncoming > 0 && isWindowFocused()) {
            markChatRead(chatId);
        }

        if (wasAtBottom) {
            scrollToBottom();
        } else {
            Platform.runLater(() -> {
                messagesBox.applyCss();
                messagesBox.layout();
                double newContent = messagesBox.getBoundsInLocal().getHeight();
                double newMax = newContent - viewport;
                if (newMax > 0) {
                    messagesScroll.setVvalue(Math.max(0, Math.min(1, oldOffset / newMax)));
                } else {
                    messagesScroll.setVvalue(oldV);
                }
                updateStickyDate();
            });
        }
        Platform.runLater(this::updateStickyDate);
    }

    private Node ensureDateSeparator(String dateKey, String dateLabel) {
        if (dateSeparators.containsKey(dateKey)) {
            return null;
        }
        HBox holder = new HBox();
        holder.setAlignment(Pos.CENTER);
        holder.getStyleClass().add("date-separator-row");
        holder.setMouseTransparent(true);
        Label label = new Label(dateLabel);
        label.getStyleClass().add("date-separator");
        holder.getChildren().add(label);
        holder.setUserData(dateKey);
        dateSeparators.put(dateKey, holder);
        return holder;
    }

    private static int compareMessages(ChatMsg a, ChatMsg b) {
        int byTime = Long.compare(a.sentAtMillis(), b.sentAtMillis());
        return byTime != 0 ? byTime : Long.compare(a.id(), b.id());
    }

    private void updateStickyDate() {
        if (stickyDateLabel == null) {
            return;
        }
        if (currentChatId == null || messagesBox.getChildren().isEmpty()) {
            stickyDateLabel.setVisible(false);
            return;
        }
        double contentHeight = messagesBox.getBoundsInLocal().getHeight();
        double viewportHeight = messagesScroll.getViewportBounds().getHeight();
        double maxScroll = contentHeight - viewportHeight;
        if (maxScroll <= 0) {
            stickyDateLabel.setVisible(false);
            return;
        }
        double scrollTop = messagesScroll.getVvalue() * maxScroll;
        if (scrollTop < 1) {
            stickyDateLabel.setVisible(false);
            return;
        }
        String dateKey = null;
        for (Node child : messagesBox.getChildren()) {
            if (!(child.getUserData() instanceof String key)) {
                continue;
            }
            if (child.getBoundsInParent().getMaxY() > scrollTop) {
                dateKey = key;
                break;
            }
        }
        if (dateKey == null) {
            stickyDateLabel.setVisible(false);
            return;
        }
        String label = null;
        for (ChatMsg msg : renderedMessages.values()) {
            if (msg.dateKey().equals(dateKey)) {
                label = msg.dateLabel();
                break;
            }
        }
        if (label == null) {
            stickyDateLabel.setVisible(false);
            return;
        }
        stickyDateLabel.setText(label);
        stickyDateLabel.setVisible(true);
    }

    private void setSendButtonIcon(boolean editMode) {
        if (sendButton == null) {
            return;
        }
        sendButton.getStyleClass().setAll("button-neon", "button-send-icon");
        SVGPath icon = new SVGPath();
        icon.setContent(editMode ? PENCIL_PATH : ARROW_PATH);
        icon.getStyleClass().add("send-icon");
        icon.setScaleX(1.05);
        icon.setScaleY(1.05);
        sendButton.setGraphic(icon);
        sendButton.setText("");
        sendButton.setTooltip(new Tooltip(editMode ? "Изменить" : "Отправить"));
    }

    private static String typingText(int frame) {
        return "печатает " + TYPING_FRAMES[Math.floorMod(frame, TYPING_FRAMES.length)];
    }

    private void handleOwnTyping(String text) {
        if (currentUserId == null) {
            return;
        }
        Long chatId = currentChatId;
        boolean shouldType = chatId != null && text != null && !text.isBlank() && editingMessageId == null;
        if (!shouldType) {
            if (ownTypingSent && lastTypingChatId != null) {
                sendTyping(lastTypingChatId, false);
                ownTypingSent = false;
                lastTypingChatId = null;
            }
            return;
        }
        long now = System.currentTimeMillis();
        if (ownTypingSent && lastTypingChatId != null && lastTypingChatId.equals(chatId)) {
            if (now - lastTypingSentAt >= 1000) {
                sendTyping(chatId, true);
                lastTypingSentAt = now;
            }
            return;
        }
        if (ownTypingSent && lastTypingChatId != null) {
            sendTyping(lastTypingChatId, false);
        }
        sendTyping(chatId, true);
        lastTypingChatId = chatId;
        lastTypingSentAt = now;
        ownTypingSent = true;
    }

    private void sendTyping(long chatId, boolean typing) {
        if (currentUserId == null) {
            return;
        }
        String json = """
                {"userId":%d,"typing":%s}
                """.formatted(currentUserId, typing);
        CompletableFuture.runAsync(() -> {
            try {
                HttpRequest req = HttpRequest.newBuilder()
                        .uri(URI.create(BASE_URL + "/chats/" + chatId + "/typing"))
                        .header("Content-Type", "application/json")
                        .POST(HttpRequest.BodyPublishers.ofString(json, StandardCharsets.UTF_8))
                        .build();
                httpClient.send(req, HttpResponse.BodyHandlers.discarding());
            } catch (Exception ignored) {
            }
        });
    }

    private void refreshInputTypingStatus() {
        if (typingStatusLabel == null) {
            return;
        }
        boolean typing = false;
        if (currentChatId != null) {
            for (ChatItem item : chats) {
                if (item.id() == currentChatId && item.typing()) {
                    typing = true;
                    break;
                }
            }
        }
        if (!typing) {
            inputTypingShown = false;
            if (inputTypingAnimation != null) {
                inputTypingAnimation.stop();
            }
            typingStatusLabel.setVisible(false);
            typingStatusLabel.setManaged(false);
            return;
        }
        typingStatusLabel.setText(typingText(inputTypingFrame));
        typingStatusLabel.setVisible(true);
        typingStatusLabel.setManaged(true);
        if (inputTypingAnimation == null) {
            inputTypingAnimation = new Timeline(new KeyFrame(
                    javafx.util.Duration.millis(TYPING_REFRESH_MS),
                    e -> {
                        inputTypingFrame = (inputTypingFrame + 1) % TYPING_FRAMES.length;
                        if (typingStatusLabel.isVisible()) {
                            typingStatusLabel.setText(typingText(inputTypingFrame));
                        }
                    }
            ));
            inputTypingAnimation.setCycleCount(Timeline.INDEFINITE);
        }
        if (!inputTypingShown || inputTypingAnimation.getStatus() != javafx.animation.Animation.Status.RUNNING) {
            inputTypingShown = true;
            inputTypingAnimation.play();
        }
    }

    private void updateCharCounter() {
        if (charCounterLabel == null || messageField == null) {
            return;
        }
        int length = messageField.getText() == null ? 0 : messageField.getText().length();
        if (length < COUNTER_THRESHOLD) {
            charCounterLabel.setVisible(false);
            return;
        }
        charCounterLabel.setText(length + "/" + MESSAGE_LIMIT);
        charCounterLabel.getStyleClass().setAll("char-counter");
        if (length > MESSAGE_LIMIT) {
            charCounterLabel.getStyleClass().add("char-counter-over");
        }
        charCounterLabel.setVisible(true);
    }

    private void updateInputHeight() {
        if (messageField == null) {
            return;
        }
        String text = messageField.getText() == null ? "" : messageField.getText();
        Text measure = new Text();
        measure.setFont(messageField.getFont());
        double wrapWidth = messageField.getWidth() > 40 ? messageField.getWidth() - 22 : 400;
        measure.setWrappingWidth(wrapWidth);
        measure.setText(text.isEmpty() ? " " : text);
        double desired = Math.ceil(measure.getLayoutBounds().getHeight()) + 20;
        desired = Math.max(38, Math.min(150, desired));
        if (Math.abs(messageField.getPrefHeight() - desired) > 0.5) {
            messageField.setPrefHeight(desired);
        }
    }

    private boolean isWindowFocused() {
        return rootStack.getScene() != null
                && rootStack.getScene().getWindow() != null
                && rootStack.getScene().getWindow().isFocused();
    }

    private void markReadIfAtBottom() {
        if (currentChatId == null || overlay != null || !isWindowFocused()) {
            return;
        }
        if (messagesScroll.getVvalue() < 0.999) {
            return;
        }
        for (ChatMsg msg : renderedMessages.values()) {
            if (!msg.outgoing() && !msg.read()) {
                markChatRead(currentChatId);
                return;
            }
        }
    }

    private void markChatRead(long chatId) {
        if (currentUserId == null || markingRead) {
            return;
        }
        markingRead = true;
        HttpRequest req = HttpRequest.newBuilder()
                .uri(URI.create(BASE_URL + "/chats/" + chatId + "/read?userId=" + currentUserId))
                .POST(HttpRequest.BodyPublishers.noBody())
                .build();
        CompletableFuture.supplyAsync(() -> sendAllowingErrors(req))
                .thenAccept(res -> Platform.runLater(() -> {
                    markingRead = false;
                    if (currentChatId == null || currentChatId != chatId) {
                        return;
                    }
                    if (!res.ok()) {
                        return;
                    }
                    ChatItem selected = chatListView.getSelectionModel().getSelectedItem();
                    if (selected != null && selected.id() == chatId) {
                        loadMessages(selected);
                    }
                    refreshChatsQuietly();
                }))
                .exceptionally(ex -> {
                    Platform.runLater(() -> markingRead = false);
                    return null;
                });
    }

    private void updateUnreadJumpBadge(int count) {
        if (unreadJumpButton == null) {
            return;
        }
        if (count <= 0) {
            unreadJumpButton.setVisible(false);
            return;
        }
        unreadJumpButton.setText(count > 100 ? "99" : String.valueOf(count));
        unreadJumpButton.setVisible(true);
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

        if (editingMessageId != null) {
            String json = """
                    {"userId":%d,"text":"%s"}
                    """.formatted(
                    currentUserId == null ? 0L : currentUserId,
                    ApiClient.escapeJson(text)
            );
            HttpRequest req = HttpRequest.newBuilder()
                    .uri(URI.create(BASE_URL + "/messages/" + editingMessageId))
                    .header("Content-Type", "application/json")
                    .PUT(HttpRequest.BodyPublishers.ofString(json, StandardCharsets.UTF_8))
                    .build();
            CompletableFuture.supplyAsync(() -> sendAllowingErrors(req))
                    .thenAccept(res -> Platform.runLater(() -> {
                        if (!res.ok()) {
                            statusLabel.setText(errorText(res));
                            return;
                        }
                        clearReferenceState(true);
                        loadMessages(chat);
                        loadChats(chat.id());
                    }))
                    .exceptionally(ex -> {
                        Platform.runLater(() -> statusLabel.setText("Не удалось изменить сообщение"));
                        return null;
                    });
            return;
        }

        String replyPart = replyToId == null ? "null" : String.valueOf(replyToId);
        String json = """
                {"senderId":%d,"senderName":"%s","text":"%s","replyToId":%s}
                """.formatted(
                currentUserId == null ? 0L : currentUserId,
                ApiClient.escapeJson(currentDisplayName),
                ApiClient.escapeJson(text),
                replyPart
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
                    clearReferenceState(false);
                    messageField.clear();
                    List<ChatMsg> sent = parseMessages(res.body());
                    if (!sent.isEmpty()) {
                        mergeMessages(chat.id(), sent, true);
                    }
                }))
                .exceptionally(ex -> {
                    Platform.runLater(() -> statusLabel.setText("Не удалось отправить"));
                    return null;
                });
    }

    private void showMessageMenu(Node anchor, ChatMsg msg, double screenX, double screenY) {
        if (messageMenu != null) {
            messageMenu.hide();
            messageMenu = null;
        }
        ContextMenu menu = new ContextMenu();
        if (msg.outgoing()) {
            MenuItem deleteItem = new MenuItem("Удалить");
            deleteItem.setOnAction(e -> deleteMessage(msg));
            MenuItem editItem = new MenuItem("Изменить");
            editItem.setOnAction(e -> startEdit(msg));
            menu.getItems().addAll(deleteItem, editItem);
        }
        MenuItem replyItem = new MenuItem("Ответить");
        replyItem.setOnAction(e -> startReply(msg));
        menu.getItems().add(replyItem);

        closeMenuOnOutsideClick(menu, () -> {
            if (messageMenu == menu) {
                messageMenu = null;
            }
        });
        messageMenu = menu;
        menu.show(anchor, screenX, screenY);
    }

    private void closeMenuOnOutsideClick(ContextMenu menu, Runnable onHidden) {
        Scene scene = rootStack.getScene();
        EventHandler<MouseEvent> outsideClick = e -> menu.hide();
        if (scene != null) {
            scene.addEventFilter(MouseEvent.MOUSE_PRESSED, outsideClick);
        }
        menu.setOnHidden(e -> {
            if (scene != null) {
                scene.removeEventFilter(MouseEvent.MOUSE_PRESSED, outsideClick);
            }
            if (onHidden != null) {
                onHidden.run();
            }
        });
    }

    @FXML
    private void onChatHeaderClick() {
        if (overlay != null || currentUserId == null) {
            return;
        }
        ChatItem chat = chatListView.getSelectionModel().getSelectedItem();
        if (chat == null) {
            return;
        }
        HttpRequest req = HttpRequest.newBuilder()
                .uri(URI.create(BASE_URL + "/chats/" + chat.id() + "/partner?userId=" + currentUserId))
                .GET()
                .build();
        CompletableFuture.supplyAsync(() -> sendAllowingErrors(req))
                .thenAccept(res -> Platform.runLater(() -> {
                    if (!res.ok()) {
                        statusLabel.setText(errorText(res));
                        return;
                    }
                    showPartnerCard(res.body());
                }))
                .exceptionally(ex -> {
                    Platform.runLater(() -> statusLabel.setText("Сервер недоступен"));
                    return null;
                });
    }

    private void showPartnerCard(String json) {
        if (overlay != null) {
            return;
        }
        String name = ApiClient.extractString(json, "name");
        String login = ApiClient.extractString(json, "login");
        String phone = ApiClient.extractString(json, "phone");
        String description = ApiClient.extractString(json, "description");
        String avatarPath = ApiClient.extractString(json, "avatarPath");
        Long partnerId = ApiClient.extractLong(json, "userId");
        boolean online = json.contains("\"online\":true");
        boolean hideActivity = json.contains("\"hideActivity\":true");
        String lastActive = ApiClient.extractString(json, "lastActive");

        Label activityLabel = new Label();
        activityLabel.getStyleClass().add("partner-activity");
        partnerCardActivityLabel = activityLabel;
        partnerCardUserId = partnerId;
        if (currentPartnerId == null && partnerId != null) {
            currentPartnerId = partnerId;
        }
        applyPartnerPresence(partnerId, online, lastActive, hideActivity);
        updateActivityLabel(activityLabel, online, lastActive, hideActivity);

        if (name == null || name.isBlank()) {
            name = login == null || login.isBlank() ? "Пользователь" : login;
        }

        StackPane avatar = new StackPane();
        avatar.setMinSize(110, 110);
        avatar.setPrefSize(110, 110);
        avatar.setMaxSize(110, 110);

        Image avatarImage = avatarPath == null || avatarPath.isBlank() ? null : loadAvatarImage(avatarPath);
        if (avatarImage != null) {
            ImageView imageView = new ImageView(avatarImage);
            double side = Math.min(avatarImage.getWidth(), avatarImage.getHeight());
            imageView.setViewport(new Rectangle2D(
                    (avatarImage.getWidth() - side) / 2,
                    (avatarImage.getHeight() - side) / 2,
                    side,
                    side
            ));
            imageView.setFitWidth(110);
            imageView.setFitHeight(110);
            imageView.setPreserveRatio(false);
            imageView.setClip(new Circle(55, 55, 55));
            avatar.getChildren().add(imageView);
        } else {
            Label letter = new Label(name.trim().substring(0, 1).toUpperCase());
            letter.getStyleClass().add("avatar-fallback");
            letter.setMinSize(110, 110);
            letter.setPrefSize(110, 110);
            letter.setMaxSize(110, 110);
            letter.setAlignment(Pos.CENTER);
            avatar.getChildren().add(letter);
        }

        Label nameLabel = new Label(name);
        nameLabel.getStyleClass().add("partner-name");
        nameLabel.setWrapText(true);

        Label loginLabel = new Label(login == null ? "" : login);
        loginLabel.getStyleClass().add("partner-login");

        Label phoneLabel;
        if (phone == null || phone.isBlank()) {
            phoneLabel = new Label("Телефон не указан");
            phoneLabel.getStyleClass().add("partner-muted");
        } else {
            phoneLabel = new Label(phone);
            phoneLabel.getStyleClass().add("partner-phone");
            phoneLabel.setTooltip(new Tooltip("Нажмите, чтобы скопировать"));
            phoneLabel.setOnMouseClicked(e -> {
                ClipboardContent content = new ClipboardContent();
                content.putString(phone);
                Clipboard.getSystemClipboard().setContent(content);
                phoneLabel.setText(phone + " (скопировано)");
                PauseTransition pause = new PauseTransition(javafx.util.Duration.seconds(1.5));
                pause.setOnFinished(ev -> phoneLabel.setText(phone));
                pause.play();
                e.consume();
            });
        }

        VBox aboutBox = new VBox(4);
        aboutBox.getStyleClass().add("partner-about");
        Label aboutCaption = new Label("О себе");
        aboutCaption.getStyleClass().add("partner-section-caption");
        Label aboutText = new Label(description == null || description.isBlank() ? "Не указано" : description);
        aboutText.getStyleClass().add("partner-description");
        aboutText.setWrapText(true);
        aboutText.setMaxWidth(310);
        aboutBox.getChildren().addAll(aboutCaption, aboutText);

        VBox content = new VBox(8, avatar, nameLabel, loginLabel, activityLabel, phoneLabel, aboutBox);
        content.setAlignment(Pos.CENTER);
        content.setFillWidth(true);

        Button close = new Button("✕");
        close.getStyleClass().add("button-close-white");
        close.setOnAction(e -> hideOverlay());

        StackPane card = new StackPane(content, close);
        card.getStyleClass().addAll("modal-dialog", "partner-card");
        card.setPadding(new Insets(28, 30, 26, 30));
        card.setMaxWidth(400);
        card.setMaxHeight(Region.USE_PREF_SIZE);
        StackPane.setAlignment(close, Pos.TOP_RIGHT);
        StackPane.setMargin(close, new Insets(8, 12, 0, 0));

        StackPane layer = new StackPane(card);
        layer.getStyleClass().add("modal-overlay");
        layer.setAlignment(Pos.CENTER);
        layer.setOnMouseClicked(e -> {
            if (e.getTarget() == layer) {
                hideOverlay();
            }
        });
        overlay = layer;
        UiAnimations.install(layer);
        rootStack.getChildren().add(layer);
    }

    private void loadHeaderAvatar(long chatId, String fallbackName) {
        if (currentUserId == null) {
            return;
        }
        HttpRequest req = HttpRequest.newBuilder()
                .uri(URI.create(BASE_URL + "/chats/" + chatId + "/partner?userId=" + currentUserId))
                .GET()
                .build();
        CompletableFuture.supplyAsync(() -> sendAllowingErrors(req))
                .thenAccept(res -> Platform.runLater(() -> {
                    if (currentChatId == null || currentChatId != chatId) {
                        return;
                    }
                    if (!res.ok()) {
                        setHeaderAvatar(fallbackName, null);
                        return;
                    }
                    String name = ApiClient.extractString(res.body(), "name");
                    String avatarPath = ApiClient.extractString(res.body(), "avatarPath");
                    setHeaderAvatar(name == null || name.isBlank() ? fallbackName : name, avatarPath);
                    Long partnerId = ApiClient.extractLong(res.body(), "userId");
                    boolean online = res.body().contains("\"online\":true");
                    boolean hideActivity = res.body().contains("\"hideActivity\":true");
                    String lastActive = ApiClient.extractString(res.body(), "lastActive");
                    if (partnerId != null) {
                        currentPartnerId = partnerId;
                    }
                    applyPartnerPresence(partnerId, online, lastActive, hideActivity);
                }))
                .exceptionally(ex -> null);
    }

    private void setHeaderAvatar(String name, String avatarPath) {
        if (chatHeaderAvatar == null) {
            return;
        }
        chatHeaderAvatar.getChildren().setAll(createAvatarGraphic(name, avatarPath, 36, "chat-header-avatar-fallback"));
    }

    private void setSidebarAvatar(String name, String avatarPath) {
        if (sidebarAvatar == null) {
            return;
        }
        sidebarAvatar.getChildren().setAll(createAvatarGraphic(name, avatarPath, 40, "sidebar-avatar-fallback"));
    }

    private void loadMyAvatar() {
        if (currentUserId == null) {
            return;
        }
        String userId = String.valueOf(currentUserId);
        CompletableFuture.supplyAsync(() -> ApiClient.get("/profile?userId=" + userId))
                .thenAccept(res -> Platform.runLater(() -> {
                    if (!res.ok()) {
                        return;
                    }
                    String name = ApiClient.extractString(res.body(), "name");
                    String avatarPath = ApiClient.extractString(res.body(), "avatarPath");
                    String display = name == null || name.isBlank() ? currentDisplayName : name;
                    if (!display.equals(currentDisplayName)) {
                        currentDisplayName = display;
                        if (currentUserLabel != null) {
                            currentUserLabel.setText(currentDisplayName);
                        }
                    }
                    setSidebarAvatar(display, avatarPath);
                }))
                .exceptionally(ex -> null);
    }

    private static Node createAvatarGraphic(String name, String avatarPath, double size, String fallbackStyleClass) {
        Image avatarImage = avatarPath == null || avatarPath.isBlank() ? null : loadAvatarImage(avatarPath);
        if (avatarImage != null) {
            ImageView imageView = new ImageView(avatarImage);
            double side = Math.min(avatarImage.getWidth(), avatarImage.getHeight());
            imageView.setViewport(new Rectangle2D(
                    (avatarImage.getWidth() - side) / 2,
                    (avatarImage.getHeight() - side) / 2,
                    side,
                    side
            ));
            imageView.setFitWidth(size);
            imageView.setFitHeight(size);
            imageView.setPreserveRatio(false);
            imageView.setClip(new Circle(size / 2, size / 2, size / 2));
            return imageView;
        }
        Label letter = new Label(name == null || name.isBlank()
                ? "?"
                : name.trim().substring(0, 1).toUpperCase());
        letter.getStyleClass().add(fallbackStyleClass);
        letter.setMinSize(size, size);
        letter.setPrefSize(size, size);
        letter.setMaxSize(size, size);
        letter.setAlignment(Pos.CENTER);
        return letter;
    }

    private static Image loadAvatarImage(String path) {
        try {
            String url = path;
            if (!path.startsWith("http://") && !path.startsWith("https://") && !path.startsWith("file:")) {
                File file = new File(path);
                if (!file.exists()) {
                    return null;
                }
                url = file.toURI().toString();
            }
            Image image = new Image(url, false);
            return image.isError() ? null : image;
        } catch (Exception e) {
            return null;
        }
    }

    private void startEdit(ChatMsg msg) {
        if (!msg.outgoing()) {
            statusLabel.setText("Можно изменять только свои сообщения");
            return;
        }
        removeHighlight();
        editingMessageId = msg.id();
        replyToId = null;
        activeReferenceId = msg.id();
        showReplyBar("Редактирование сообщения", msg.author() + ": " + msg.text());
        highlightMessage(msg.id());
        messageField.setText(msg.text());
        setSendButtonIcon(true);
        Platform.runLater(() -> {
            messageField.requestFocus();
            messageField.positionCaret(messageField.getText().length());
        });
    }

    private void startReply(ChatMsg msg) {
        removeHighlight();
        if (editingMessageId != null) {
            messageField.clear();
        }
        editingMessageId = null;
        replyToId = msg.id();
        activeReferenceId = msg.id();
        showReplyBar("Ответ на сообщение", msg.author() + ": " + msg.text());
        highlightMessage(msg.id());
        setSendButtonIcon(false);
        Platform.runLater(messageField::requestFocus);
    }

    private void showReplyBar(String caption, String text) {
        replyBarCaption.setText(caption);
        replyBarText.setText(text);
        replyBar.setVisible(true);
        replyBar.setManaged(true);
    }

    @FXML
    private void onReplyBarClick() {
        if (activeReferenceId == null) {
            return;
        }
        scrollToMessage(activeReferenceId);
        highlightMessage(activeReferenceId);
    }

    @FXML
    private void onCancelReference() {
        clearReferenceState(true);
    }

    private void clearReferenceState(boolean clearInput) {
        removeHighlight();
        activeReferenceId = null;
        editingMessageId = null;
        replyToId = null;
        if (replyBar != null) {
            replyBar.setVisible(false);
            replyBar.setManaged(false);
        }
        if (sendButton != null) {
            setSendButtonIcon(false);
        }
        if (clearInput && messageField != null) {
            messageField.clear();
        }
    }

    private void highlightMessage(long messageId) {
        removeHighlight();
        BubbleRef ref = bubblesById.get(messageId);
        if (ref == null) {
            return;
        }
        VBox bubble = ref.bubble;
        if (!bubble.getStyleClass().contains("msg-highlight")) {
            bubble.getStyleClass().add("msg-highlight");
        }
        highlightedBubble = bubble;
    }

    private void removeHighlight() {
        if (highlightedBubble != null) {
            highlightedBubble.getStyleClass().remove("msg-highlight");
            highlightedBubble = null;
        }
    }

    private void scrollToMessage(long messageId) {
        BubbleRef ref = bubblesById.get(messageId);
        if (ref == null) {
            return;
        }
        Node row = ref.row;
        messagesBox.applyCss();
        messagesBox.layout();
        double contentHeight = messagesBox.getBoundsInLocal().getHeight();
        double viewportHeight = messagesScroll.getViewportBounds().getHeight();
        double maxScroll = contentHeight - viewportHeight;
        if (maxScroll <= 0) {
            messagesScroll.setVvalue(0);
            return;
        }
        double y = row.getBoundsInParent().getMinY();
        double value = y / maxScroll;
        messagesScroll.setVvalue(Math.max(0, Math.min(1, value)));
    }

    private void deleteMessage(ChatMsg msg) {
        if (!msg.outgoing()) {
            statusLabel.setText("Можно удалять только свои сообщения");
            return;
        }
        if (currentUserId == null || overlay != null) {
            return;
        }
        Region line = new Region();
        line.getStyleClass().add("modal-line");

        Label title = new Label("Вы уверены, что хотите удалить сообщение?");
        title.getStyleClass().add("modal-title");
        title.setWrapText(true);

        Button cancel = new Button("Отмена");
        cancel.getStyleClass().add("button-neon");
        Button confirm = new Button("Подтвердить");
        confirm.getStyleClass().add("button-danger");
        cancel.setOnAction(e -> hideOverlay());
        confirm.setOnAction(e -> {
            hideOverlay();
            performDeleteMessage(msg);
        });

        HBox buttons = new HBox(12, cancel, confirm);
        buttons.setAlignment(Pos.CENTER);

        VBox dialog = buildDialog(line, title, buttons);
        showOverlay(dialog);
    }

    private void performDeleteMessage(ChatMsg msg) {
        HttpRequest req = HttpRequest.newBuilder()
                .uri(URI.create(BASE_URL + "/messages/" + msg.id() + "?userId=" + currentUserId))
                .DELETE()
                .build();
        CompletableFuture.supplyAsync(() -> sendAllowingErrors(req))
                .thenAccept(res -> Platform.runLater(() -> {
                    if (!res.ok()) {
                        statusLabel.setText(errorText(res));
                        return;
                    }
                    if (activeReferenceId != null && activeReferenceId == msg.id()) {
                        clearReferenceState(true);
                    }
                    ChatItem chat = chatListView.getSelectionModel().getSelectedItem();
                    if (chat != null) {
                        loadMessages(chat);
                        loadChats(chat.id());
                    }
                }))
                .exceptionally(ex -> {
                    Platform.runLater(() -> statusLabel.setText("Не удалось удалить сообщение"));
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
                    String login = ApiClient.extractString(res.body(), "login");
                    String phone = ApiClient.extractString(res.body(), "phone");
                    String description = ApiClient.extractString(res.body(), "description");
                    String avatarPath = ApiClient.extractString(res.body(), "avatarPath");
                    boolean hideActivity = res.body().contains("\"hideActivity\":true");
                    boolean online = res.body().contains("\"online\":true");
                    String lastActive = ApiClient.extractString(res.body(), "lastActive");
                    showProfilePreview(
                            login == null || login.isBlank() ? currentLogin : login,
                            name == null ? currentDisplayName : name,
                            phone == null ? "" : phone,
                            description == null ? "" : description,
                            avatarPath == null ? "" : avatarPath,
                            hideActivity,
                            online,
                            lastActive
                    );
                }))
                .exceptionally(ex -> {
                    Platform.runLater(() -> statusLabel.setText("Сервер недоступен"));
                    return null;
                });
    }

    private void showProfilePreview(
            String login,
            String name,
            String phone,
            String description,
            String avatarPath,
            boolean hideActivity,
            boolean online,
            String lastActive
    ) {
        if (overlay != null) {
            return;
        }
        StackPane avatar = new StackPane();
        avatar.setMinSize(110, 110);
        avatar.setPrefSize(110, 110);
        avatar.setMaxSize(110, 110);

        Image avatarImage = avatarPath == null || avatarPath.isBlank() ? null : loadAvatarImage(avatarPath);
        if (avatarImage != null) {
            ImageView imageView = new ImageView(avatarImage);
            double side = Math.min(avatarImage.getWidth(), avatarImage.getHeight());
            imageView.setViewport(new Rectangle2D(
                    (avatarImage.getWidth() - side) / 2,
                    (avatarImage.getHeight() - side) / 2,
                    side,
                    side
            ));
            imageView.setFitWidth(110);
            imageView.setFitHeight(110);
            imageView.setPreserveRatio(false);
            imageView.setClip(new Circle(55, 55, 55));
            avatar.getChildren().add(imageView);
        } else {
            Label letter = new Label(name == null || name.isBlank()
                    ? "?"
                    : name.trim().substring(0, 1).toUpperCase());
            letter.getStyleClass().add("avatar-fallback");
            letter.setMinSize(110, 110);
            letter.setPrefSize(110, 110);
            letter.setMaxSize(110, 110);
            letter.setAlignment(Pos.CENTER);
            avatar.getChildren().add(letter);
        }

        Label nameLabel = new Label(name == null || name.isBlank() ? "Пользователь" : name);
        nameLabel.getStyleClass().add("partner-name");
        nameLabel.setWrapText(true);

        Label loginLabel = new Label(login == null ? "" : login);
        loginLabel.getStyleClass().add("partner-login");

        Label activityLabel = new Label();
        activityLabel.getStyleClass().add("partner-activity");
        ownProfileActivityLabel = activityLabel;
        ownProfileOnline = online;
        ownProfileLastActive = lastActive;
        ownProfileHideActivity = hideActivity;
        updateActivityLabel(activityLabel, online, lastActive, hideActivity);

        Label phoneLabel;
        if (phone == null || phone.isBlank()) {
            phoneLabel = new Label("Телефон не указан");
            phoneLabel.getStyleClass().add("partner-muted");
        } else {
            phoneLabel = new Label(phone);
            phoneLabel.getStyleClass().add("partner-phone");
            phoneLabel.setTooltip(new Tooltip("Нажмите, чтобы скопировать"));
            phoneLabel.setOnMouseClicked(e -> {
                ClipboardContent content = new ClipboardContent();
                content.putString(phone);
                Clipboard.getSystemClipboard().setContent(content);
                phoneLabel.setText(phone + " (скопировано)");
                PauseTransition pause = new PauseTransition(javafx.util.Duration.seconds(1.5));
                pause.setOnFinished(ev -> phoneLabel.setText(phone));
                pause.play();
                e.consume();
            });
        }

        VBox aboutBox = new VBox(4);
        aboutBox.getStyleClass().add("partner-about");
        Label aboutCaption = new Label("О себе");
        aboutCaption.getStyleClass().add("partner-section-caption");
        Label aboutText = new Label(description == null || description.isBlank() ? "Не указано" : description);
        aboutText.getStyleClass().add("partner-description");
        aboutText.setWrapText(true);
        aboutText.setMaxWidth(310);
        aboutBox.getChildren().addAll(aboutCaption, aboutText);

        VBox content = new VBox(8, avatar, nameLabel, loginLabel, activityLabel, phoneLabel, aboutBox);
        content.setAlignment(Pos.CENTER);
        content.setFillWidth(true);

        Button dots = new Button("⋯");
        dots.getStyleClass().add("button-dots");
        ContextMenu menu = new ContextMenu();
        MenuItem editItem = new MenuItem("Изменить");
        editItem.setOnAction(e -> {
            menu.hide();
            hideOverlay();
            showProfileEditOverlay(name, phone, description, avatarPath, hideActivity);
        });
        menu.getItems().add(editItem);
        closeMenuOnOutsideClick(menu, null);
        dots.setOnAction(e -> menu.show(dots, Side.BOTTOM, 0, 0));

        StackPane card = new StackPane(content, dots);
        card.getStyleClass().addAll("modal-dialog", "partner-card");
        card.setPadding(new Insets(28, 30, 26, 30));
        card.setMaxWidth(400);
        card.setMaxHeight(Region.USE_PREF_SIZE);
        StackPane.setAlignment(dots, Pos.TOP_RIGHT);
        StackPane.setMargin(dots, new Insets(8, 12, 0, 0));

        StackPane layer = new StackPane(card);
        layer.getStyleClass().add("modal-overlay");
        layer.setAlignment(Pos.CENTER);
        layer.setOnMouseClicked(e -> {
            if (e.getTarget() == layer) {
                hideOverlay();
            }
        });
        overlay = layer;
        UiAnimations.install(layer);
        rootStack.getChildren().add(layer);
    }

    private void showProfileEditOverlay(
            String name,
            String phone,
            String description,
            String avatarPath,
            boolean hideActivity
    ) {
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

        Label phoneCaption = new Label("Телефон:");
        phoneCaption.getStyleClass().add("hint");
        TextField phoneField = new TextField(phone == null ? "" : phone);
        phoneField.getStyleClass().add("field");
        phoneField.setPromptText("+7 900 000-00-00");

        Label avatarCaption = new Label("Аватарка:");
        avatarCaption.getStyleClass().add("hint");
        String[] selectedAvatar = {avatarPath == null ? "" : avatarPath};
        Label avatarStatus = new Label(selectedAvatar[0].isBlank()
                ? "Аватарка не выбрана"
                : "Аватарка: " + new File(selectedAvatar[0]).getName());
        avatarStatus.getStyleClass().add("hint");
        avatarStatus.setWrapText(true);
        Button chooseAvatar = new Button("Выбрать аватарку");
        chooseAvatar.getStyleClass().add("button-neon");

        Label descCaption = new Label("О себе:");
        descCaption.getStyleClass().add("hint");
        TextArea descArea = new TextArea(description == null ? "" : description);
        descArea.getStyleClass().add("field");
        descArea.setPromptText("расскажите о себе");
        descArea.setPrefRowCount(3);
        descArea.setWrapText(true);

        CheckBox hideActivityBox = new CheckBox("Не показывать мой статус активности");
        hideActivityBox.getStyleClass().add("activity-checkbox");
        hideActivityBox.setSelected(hideActivity);

        Label error = new Label();
        error.getStyleClass().add("error");
        error.setMinHeight(22);
        error.setWrapText(true);

        chooseAvatar.setOnAction(e -> {
            FileChooser chooser = new FileChooser();
            chooser.setTitle("Выберите аватарку");
            chooser.getExtensionFilters().add(
                    new FileChooser.ExtensionFilter("Изображения", "*.png", "*.jpg", "*.jpeg", "*.gif")
            );
            File chosen = chooser.showOpenDialog(rootStack.getScene().getWindow());
            if (chosen == null) {
                return;
            }
            Image image = new Image(chosen.toURI().toString(), false);
            if (image.isError() || image.getWidth() <= 0 || image.getHeight() <= 0) {
                error.setText("Не удалось открыть изображение");
                return;
            }
            if (Math.round(image.getWidth()) != Math.round(image.getHeight())) {
                error.setText("Аватарка должна быть квадратной (1:1). Обрежьте изображение и попробуйте снова.");
                return;
            }
            try {
                Path dir = Path.of(System.getProperty("user.home"), ".min-messenger", "avatars");
                Files.createDirectories(dir);
                String fileName = chosen.getName();
                int dot = fileName.lastIndexOf('.');
                String ext = dot >= 0 ? fileName.substring(dot).toLowerCase() : ".png";
                Path target = dir.resolve("avatar-" + currentUserId + "-" + System.currentTimeMillis() + ext);
                Files.copy(chosen.toPath(), target, StandardCopyOption.REPLACE_EXISTING);
                selectedAvatar[0] = target.toAbsolutePath().toString();
                avatarStatus.setText("Аватарка: " + fileName);
                error.setText("");
            } catch (Exception ex) {
                error.setText("Не удалось сохранить аватарку");
            }
        });

        Button cancel = new Button("Отмена");
        cancel.getStyleClass().add("button-neon");
        Button save = new Button("Сохранить");
        save.getStyleClass().add("button-neon");
        cancel.setOnAction(e -> hideOverlay());
        save.setOnAction(e -> {
            String newName = nameField.getText() == null ? "" : nameField.getText().trim();
            String newPhone = phoneField.getText() == null ? "" : phoneField.getText().trim();
            String newDescription = descArea.getText() == null ? "" : descArea.getText().trim();
            if (newName.isEmpty()) {
                error.setText("Имя не может быть пустым");
                return;
            }
            if (newName.length() > 20) {
                error.setText("Имя не должно быть длиннее 20 символов");
                return;
            }
            if (newPhone.length() > 20) {
                error.setText("Телефон не должен быть длиннее 20 символов");
                return;
            }
            if (newDescription.length() > 150) {
                error.setText("Описание не должно быть длиннее 150 символов");
                return;
            }
            error.setText("");
            saveProfile(newName, newPhone, newDescription, selectedAvatar[0], hideActivityBox.isSelected(), error);
        });

        HBox buttons = new HBox(12, cancel, save);
        buttons.setAlignment(Pos.CENTER);
        HBox avatarRow = new HBox(10, chooseAvatar, avatarStatus);
        avatarRow.setAlignment(Pos.CENTER_LEFT);

        VBox dialog = buildDialog(title, line,
                nameCaption, nameField,
                phoneCaption, phoneField,
                avatarCaption, avatarRow,
                descCaption, descArea,
                hideActivityBox,
                error, buttons);
        dialog.setMaxWidth(420);
        showOverlay(dialog);
    }

    private void saveProfile(
            String newName,
            String newPhone,
            String newDescription,
            String newAvatarPath,
            boolean hideActivity,
            Label error
    ) {
        String json = """
                {"userId":%d,"name":"%s","phone":"%s","description":"%s","avatarPath":"%s","hideActivity":%s}
                """.formatted(
                currentUserId,
                ApiClient.escapeJson(newName),
                ApiClient.escapeJson(newPhone),
                ApiClient.escapeJson(newDescription),
                ApiClient.escapeJson(newAvatarPath),
                hideActivity
        );
        CompletableFuture.supplyAsync(() -> ApiClient.putJson("/profile", json))
                .thenAccept(res -> Platform.runLater(() -> {
                    if (!res.ok()) {
                        error.setText(errorText(res));
                        return;
                    }
                    currentDisplayName = newName;
                    currentUserLabel.setText(currentDisplayName);
                    setSidebarAvatar(newName, newAvatarPath);
                    hideOverlay();
                    ChatItem selected = chatListView.getSelectionModel().getSelectedItem();
                    loadChats(selected == null ? null : selected.id());
                    boolean savedOnline = res.body().contains("\"online\":true");
                    String savedLastActive = ApiClient.extractString(res.body(), "lastActive");
                    showProfilePreview(
                            currentLogin,
                            newName,
                            newPhone,
                            newDescription,
                            newAvatarPath,
                            hideActivity,
                            savedOnline,
                            savedLastActive
                    );
                    statusLabel.setText("Профиль сохранён");
                }))
                .exceptionally(ex -> {
                    Platform.runLater(() -> error.setText("Сервер недоступен"));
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

    private void showChatMenu(Node anchor, ChatItem chat, double screenX, double screenY) {
        if (chatMenu != null) {
            chatMenu.hide();
            chatMenu = null;
        }
        ContextMenu menu = new ContextMenu();
        MenuItem pinItem = new MenuItem(chat.pinned() ? "Открепить" : "Закрепить");
        pinItem.setOnAction(e -> {
            if (!chat.pinned() && chats.stream().filter(ChatItem::pinned).count() >= 5) {
                statusLabel.setText("Можно закрепить не более 5 чатов");
                return;
            }
            pinChat(chat, !chat.pinned());
        });
        MenuItem hideItem = new MenuItem("Скрыть");
        hideItem.setOnAction(e -> showHideConfirm(chat));
        MenuItem deleteItem = new MenuItem("Удалить чат");
        deleteItem.setOnAction(e -> showDeleteConfirm(chat));
        MenuItem reportItem = new MenuItem("Экспорт отчёта (CSV)");
        reportItem.setOnAction(e -> exportChatReport(chat));
        menu.getItems().addAll(pinItem, hideItem, reportItem, deleteItem);
        closeMenuOnOutsideClick(menu, () -> {
            if (chatMenu == menu) {
                chatMenu = null;
            }
        });
        chatMenu = menu;
        menu.show(anchor, screenX, screenY);
    }

    private void exportChatReport(ChatItem chat) {
        if (rootStack.getScene() == null) {
            return;
        }
        FileChooser chooser = new FileChooser();
        chooser.setTitle("Сохранить отчёт");
        chooser.setInitialFileName("report-chat-" + chat.id() + ".csv");
        chooser.getExtensionFilters().add(new FileChooser.ExtensionFilter("CSV", "*.csv"));
        File target = chooser.showSaveDialog(rootStack.getScene().getWindow());
        if (target == null) {
            return;
        }
        HttpRequest req = HttpRequest.newBuilder()
                .uri(URI.create(BASE_URL + "/chats/" + chat.id() + "/report.csv"))
                .GET()
                .build();
        CompletableFuture.runAsync(() -> {
            try {
                HttpResponse<byte[]> res = httpClient.send(req, HttpResponse.BodyHandlers.ofByteArray());
                if (res.statusCode() < 200 || res.statusCode() >= 300) {
                    throw new RuntimeException("HTTP " + res.statusCode());
                }
                Files.write(target.toPath(), res.body());
            } catch (Exception e) {
                throw new RuntimeException(e);
            }
        }).thenAccept(v -> Platform.runLater(() -> statusLabel.setText("Отчёт сохранён: " + target.getName())))
                .exceptionally(ex -> {
                    Platform.runLater(() -> statusLabel.setText("Не удалось сохранить отчёт"));
                    return null;
                });
    }

    private void pinChat(ChatItem chat, boolean pinned) {
        if (currentUserId == null) {
            return;
        }
        String json = """
                {"userId":%d,"pinned":%s}
                """.formatted(currentUserId, pinned);
        CompletableFuture.supplyAsync(() -> ApiClient.putJson("/chats/" + chat.id() + "/pin", json))
                .thenAccept(res -> Platform.runLater(() -> {
                    if (!res.ok()) {
                        statusLabel.setText(errorText(res));
                        return;
                    }
                    loadChats(null);
                }))
                .exceptionally(ex -> {
                    Platform.runLater(() -> statusLabel.setText("Сервер недоступен"));
                    return null;
                });
    }

    private void showHideConfirm(ChatItem chat) {
        if (overlay != null) {
            return;
        }
        Region line = new Region();
        line.getStyleClass().add("modal-line");

        Label title = new Label("Скрыть чат «" + chat.title() + "»?");
        title.getStyleClass().add("modal-title");
        title.setWrapText(true);

        Button cancel = new Button("Отмена");
        cancel.getStyleClass().add("button-neon");
        Button confirm = new Button("Подтвердить");
        confirm.getStyleClass().add("button-neon");
        cancel.setOnAction(e -> hideOverlay());
        confirm.setOnAction(e -> {
            hideOverlay();
            hideChat(chat);
        });

        HBox buttons = new HBox(12, cancel, confirm);
        buttons.setAlignment(Pos.CENTER);

        VBox dialog = buildDialog(line, title, buttons);
        showOverlay(dialog);
    }

    private void hideChat(ChatItem chat) {
        if (currentUserId == null) {
            return;
        }
        HttpRequest req = HttpRequest.newBuilder()
                .uri(URI.create(BASE_URL + "/chats/" + chat.id() + "/hide?userId=" + currentUserId))
                .POST(HttpRequest.BodyPublishers.noBody())
                .build();
        CompletableFuture.supplyAsync(() -> sendAllowingErrors(req))
                .thenAccept(res -> Platform.runLater(() -> {
                    if (!res.ok()) {
                        statusLabel.setText(errorText(res));
                        return;
                    }
                    if (currentChatId != null && currentChatId == chat.id()) {
                        clearReferenceState(true);
                        currentChatId = null;
                        renderedMessages.clear();
                        bubblesById.clear();
                        messagesBox.getChildren().clear();
                        highlightedBubble = null;
                        updateUnreadJumpBadge(0);
                        chatListView.getSelectionModel().clearSelection();
                        activeChatTitle.setText("Выберите чат");
                        clearHeaderActivity();
                        setHeaderAvatar("?", null);
                        showPlaceholder();
                        loadChats(null);
                    } else {
                        loadChats(null);
                    }
                }))
                .exceptionally(ex -> {
                    Platform.runLater(() -> statusLabel.setText("Не удалось скрыть чат"));
                    return null;
                });
    }

    private void showDeleteConfirm(ChatItem chat) {
        if (overlay != null) {
            return;
        }
        Region line = new Region();
        line.getStyleClass().add("modal-line");

        Label title = new Label("Удалить чат «" + chat.title() + "»?");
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
                    if (currentChatId != null && currentChatId == chat.id()) {
                        clearReferenceState(true);
                        currentChatId = null;
                    }
                    ChatItem selected = chatListView.getSelectionModel().getSelectedItem();
                    if (selected != null && selected.id() == chat.id()) {
                        chatListView.getSelectionModel().clearSelection();
                        messagesBox.getChildren().clear();
                        renderedMessages.clear();
                        bubblesById.clear();
                        highlightedBubble = null;
                        activeChatTitle.setText("Выберите чат");
                        clearHeaderActivity();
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
        if (realtimeClient != null) {
            realtimeClient.close();
            realtimeClient = null;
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
        UiAnimations.install(layer);
        rootStack.getChildren().add(layer);
    }

    private void hideOverlay() {
        if (overlay != null) {
            rootStack.getChildren().remove(overlay);
            overlay = null;
        }
        partnerCardActivityLabel = null;
        partnerCardUserId = null;
        ownProfileActivityLabel = null;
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

    private BubbleRef createBubble(ChatMsg msg, boolean animate) {
        BubbleRef ref = new BubbleRef();
        VBox bubble = new VBox(3);
        bubble.getStyleClass().add(msg.outgoing() ? "bubble-out" : "bubble-in");
        bubble.setMaxWidth(460);
        ref.bubble = bubble;

        Label quote = new Label();
        quote.getStyleClass().add("msg-reply-quote");
        quote.setMaxWidth(430);
        quote.setWrapText(true);
        ref.quoteLabel = quote;
        if (msg.replyToId() > 0) {
            quote.setText(buildQuoteText(msg));
            bubble.getChildren().add(quote);
        }

        Label author = new Label(msg.author());
        author.getStyleClass().add("msg-author");
        ref.authorLabel = author;

        Label body = new Label(msg.text());
        body.getStyleClass().add("msg-text");
        body.setWrapText(true);
        ref.bodyLabel = body;

        Label edited = new Label("Ред.");
        edited.getStyleClass().add("msg-edited");
        edited.setVisible(msg.edited());
        edited.setManaged(msg.edited());
        ref.editedLabel = edited;

        Label time = new Label(msg.time());
        time.getStyleClass().add("msg-time");
        ref.timeLabel = time;

        Label checks = new Label();
        checks.getStyleClass().add("msg-check");
        if (msg.outgoing()) {
            checks.setText(msg.read() ? "✓✓" : "✓");
            checks.setVisible(true);
            checks.setManaged(true);
        } else {
            checks.setVisible(false);
            checks.setManaged(false);
        }
        ref.checksLabel = checks;

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        HBox bottom = new HBox(6, spacer, edited, time, checks);
        bottom.setAlignment(Pos.CENTER_RIGHT);

        bubble.getChildren().addAll(author, body, bottom);

        HBox row = new HBox(bubble);
        row.setAlignment(msg.outgoing() ? Pos.CENTER_RIGHT : Pos.CENTER_LEFT);
        row.setOnContextMenuRequested(e -> {
            ChatMsg current = renderedMessages.get(msg.id());
            if (current == null) {
                current = msg;
            }
            showMessageMenu(row, current, e.getScreenX(), e.getScreenY());
            e.consume();
        });
        ref.row = row;
        row.setUserData(msg.dateKey());

        if (activeReferenceId != null && activeReferenceId == msg.id()) {
            bubble.getStyleClass().add("msg-highlight");
            highlightedBubble = bubble;
        }

        if (animate) {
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
        }
        return ref;
    }

    private void updateBubble(BubbleRef ref, ChatMsg msg) {
        ref.bodyLabel.setText(msg.text());
        ref.timeLabel.setText(msg.time());
        ref.editedLabel.setVisible(msg.edited());
        ref.editedLabel.setManaged(msg.edited());
        if (ref.checksLabel != null) {
            if (msg.outgoing()) {
                ref.checksLabel.setText(msg.read() ? "✓✓" : "✓");
                ref.checksLabel.setVisible(true);
                ref.checksLabel.setManaged(true);
            } else {
                ref.checksLabel.setVisible(false);
                ref.checksLabel.setManaged(false);
            }
        }
        if (msg.replyToId() > 0) {
            ref.quoteLabel.setText(buildQuoteText(msg));
            if (!ref.bubble.getChildren().contains(ref.quoteLabel)) {
                ref.bubble.getChildren().add(0, ref.quoteLabel);
            }
        } else if (ref.bubble.getChildren().contains(ref.quoteLabel)) {
            ref.bubble.getChildren().remove(ref.quoteLabel);
        }
    }

    private static String buildQuoteText(ChatMsg msg) {
        String author = msg.replyAuthor() == null || msg.replyAuthor().isBlank()
                ? "user"
                : msg.replyAuthor();
        String quoted = msg.replyText() == null ? "" : msg.replyText();
        return author + ": " + quoted;
    }

    private void scrollToBottom() {
        pendingScrollToBottom = true;
        Platform.runLater(() -> {
            messagesBox.applyCss();
            messagesBox.layout();
            messagesScroll.layout();
            messagesScroll.setVvalue(messagesScroll.getVmax());
            Platform.runLater(() -> {
                messagesScroll.layout();
                messagesScroll.setVvalue(messagesScroll.getVmax());
                pendingScrollToBottom = false;
            });
        });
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
                Long unread = ApiClient.extractLong(obj, "unreadCount");
                String avatarPath = ApiClient.extractString(obj, "avatarPath");
                boolean pinned = obj.contains("\"pinned\":true");
                boolean typing = obj.contains("\"typing\":true");
                result.add(new ChatItem(
                        id,
                        (title == null || title.isBlank()) ? "Чат #" + id : title,
                        lastMessage == null ? "" : lastMessage,
                        unread == null ? 0 : unread.intValue(),
                        avatarPath == null ? "" : avatarPath,
                        pinned,
                        typing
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
            Long id = ApiClient.extractLong(obj, "id");
            Long senderId = ApiClient.extractLong(obj, "senderId");
            Long replyToId = ApiClient.extractLong(obj, "replyToId");
            String author = ApiClient.extractString(obj, "senderName");
            String text = ApiClient.extractString(obj, "text");
            String sentAt = ApiClient.extractString(obj, "sentAt");
            String replyAuthor = ApiClient.extractString(obj, "replyToAuthor");
            String replyText = ApiClient.extractString(obj, "replyToText");
            boolean edited = obj.contains("\"edited\":true");
            boolean read = obj.contains("\"read\":true");
            if (text != null) {
                String who = (author == null || author.isBlank()) ? "user" : author;
                long sid = senderId == null ? -1L : senderId;
                boolean outgoing = currentUserId != null && sid == currentUserId;
                LocalDate date = parseDate(sentAt);
                result.add(new ChatMsg(
                        id == null ? 0L : id,
                        sid,
                        who,
                        text,
                        formatTime(sentAt),
                        outgoing,
                        replyToId == null ? 0L : replyToId,
                        replyAuthor,
                        replyText,
                        edited,
                        read,
                        parseMillis(sentAt),
                        date.toString(),
                        formatDate(date)
                ));
            }
        }
        result.sort(ChatController::compareMessages);
        return result;
    }

    private static long parseMillis(String sentAt) {
        if (sentAt != null && !sentAt.isBlank()) {
            try {
                return OffsetDateTime.parse(sentAt).toInstant().toEpochMilli();
            } catch (Exception ignored) {
            }
        }
        return System.currentTimeMillis();
    }

    private static LocalDate parseDate(String sentAt) {
        if (sentAt != null && !sentAt.isBlank()) {
            try {
                return OffsetDateTime.parse(sentAt)
                        .atZoneSameInstant(ZoneId.systemDefault())
                        .toLocalDate();
            } catch (Exception ignored) {
            }
        }
        return LocalDate.now();
    }

    private static String formatDate(LocalDate date) {
        return date.getDayOfMonth() + " " + MONTHS_GENITIVE[date.getMonthValue() - 1];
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
        private final Label unreadBadge = new Label();
        private final StackPane avatarPane = new StackPane();
        private final Region spacer = new Region();
        private final SVGPath pinIcon = new SVGPath();
        private final VBox textBox = new VBox(2, titleLabel, previewLabel);
        private final HBox box = new HBox(8);
        private Timeline typingTimeline;
        private int typingFrame;
        private boolean showingTyping;

        private void startTyping() {
            showingTyping = true;
            if (!previewLabel.getStyleClass().contains("chat-cell-typing")) {
                previewLabel.getStyleClass().add("chat-cell-typing");
            }
            previewLabel.setText(typingText(typingFrame));
            if (typingTimeline == null) {
                typingTimeline = new Timeline(new KeyFrame(
                        javafx.util.Duration.millis(TYPING_REFRESH_MS),
                        e -> {
                            typingFrame = (typingFrame + 1) % TYPING_FRAMES.length;
                            if (showingTyping) {
                                previewLabel.setText(typingText(typingFrame));
                            }
                        }
                ));
                typingTimeline.setCycleCount(Timeline.INDEFINITE);
            }
            if (typingTimeline.getStatus() != javafx.animation.Animation.Status.RUNNING) {
                typingTimeline.play();
            }
        }

        private void stopTyping() {
            showingTyping = false;
            if (typingTimeline != null) {
                typingTimeline.stop();
            }
            previewLabel.getStyleClass().remove("chat-cell-typing");
        }

        private ChatCell() {
            titleLabel.getStyleClass().add("chat-cell-title");
            previewLabel.getStyleClass().add("chat-cell-preview");
            previewLabel.setMaxWidth(130);
            textBox.setMaxWidth(Double.MAX_VALUE);
            HBox.setHgrow(textBox, Priority.ALWAYS);
            HBox.setHgrow(spacer, Priority.ALWAYS);
            avatarPane.getStyleClass().add("chat-cell-avatar");
            avatarPane.setMinSize(36, 36);
            avatarPane.setPrefSize(36, 36);
            avatarPane.setMaxSize(36, 36);

            unreadBadge.getStyleClass().add("unread-badge");
            unreadBadge.setMouseTransparent(true);
            unreadBadge.setManaged(false);
            unreadBadge.setVisible(false);

            pinIcon.setContent(PIN_PATH);
            pinIcon.getStyleClass().add("pin-icon");
            pinIcon.setScaleX(0.8);
            pinIcon.setScaleY(0.8);
            pinIcon.setMouseTransparent(true);
            pinIcon.setVisible(false);
            pinIcon.setManaged(false);

            box.setAlignment(Pos.CENTER_LEFT);
            box.getChildren().addAll(avatarPane, textBox, spacer, pinIcon, unreadBadge);
            box.setOnContextMenuRequested(e -> {
                ChatItem item = getItem();
                if (item != null) {
                    showChatMenu(box, item, e.getScreenX(), e.getScreenY());
                    e.consume();
                }
            });
        }

        @Override
        protected void updateItem(ChatItem item, boolean empty) {
            super.updateItem(item, empty);
            if (empty || item == null) {
                stopTyping();
                setGraphic(null);
                setText(null);
                pinIcon.setVisible(false);
                pinIcon.setManaged(false);
                unreadBadge.setVisible(false);
                unreadBadge.setManaged(false);
                avatarPane.getChildren().clear();
                return;
            }
            setText(null);
            titleLabel.setText(item.title());
            pinIcon.setVisible(item.pinned());
            pinIcon.setManaged(item.pinned());
            avatarPane.getChildren().setAll(
                    createAvatarGraphic(item.title(), item.avatarPath(), 36, "chat-cell-avatar-fallback")
            );
            if (item.typing()) {
                startTyping();
            } else {
                stopTyping();
                previewLabel.setText(item.lastMessage() == null || item.lastMessage().isBlank()
                        ? "Нет сообщений"
                        : item.lastMessage());
            }
            if (item.unreadCount() > 0) {
                unreadBadge.setText(item.unreadCount() > 100 ? "99" : String.valueOf(item.unreadCount()));
                unreadBadge.setManaged(true);
                unreadBadge.setVisible(true);
            } else {
                unreadBadge.setManaged(false);
                unreadBadge.setVisible(false);
            }
            setGraphic(box);
        }
    }
}
