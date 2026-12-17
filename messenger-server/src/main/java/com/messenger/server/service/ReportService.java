package com.messenger.server.service;

import com.messenger.server.entity.MessageEntity;
import com.messenger.server.repository.MessageRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class ReportService {

    private final MessageRepository messageRepository;

    public ReportService(MessageRepository messageRepository) {
        this.messageRepository = messageRepository;
    }

    public record SenderCount(String sender, long count) {}

    @Transactional(readOnly = true)
    public List<SenderCount> countBySender(Long chatId) {
        List<MessageEntity> messages = messageRepository.findByChatIdOrderBySentAtAsc(chatId);

        Map<String, Long> grouped = messages.stream()
                .filter(m -> m.getText() != null && !m.getText().isBlank())
                .map(m -> (m.getSenderName() == null || m.getSenderName().isBlank())
                        ? "unknown"
                        : m.getSenderName().trim())
                .collect(Collectors.groupingBy(Function.identity(), Collectors.counting()));

        return grouped.entrySet().stream()
                .sorted(Comparator
                        .comparing(Map.Entry<String, Long>::getValue, Comparator.reverseOrder())
                        .thenComparing(Map.Entry::getKey))
                .map(e -> new SenderCount(e.getKey(), e.getValue()))
                .toList();
    }

    @Transactional(readOnly = true)
    public String buildCsv(Long chatId) {
        List<SenderCount> rows = countBySender(chatId);
        long total = rows.stream()
                .mapToLong(SenderCount::count)
                .sum();

        StringBuilder csv = new StringBuilder();
        csv.append("Отправитель,Сообщений\n");
        for (SenderCount row : rows) {
            csv.append(escapeCsv(row.sender()))
                    .append(',')
                    .append(row.count())
                    .append('\n');
        }
        csv.append("Итого,").append(total).append('\n');
        return csv.toString();
    }

    private static String escapeCsv(String value) {
        if (value.contains(",") || value.contains("\"") || value.contains("\n")) {
            return "\"" + value.replace("\"", "\"\"") + "\"";
        }
        return value;
    }
}
