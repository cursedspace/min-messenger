package com.messenger.core;

import com.messenger.core.collections.MessageHistoryList;
import com.messenger.core.collections.OnlineUsersSet;
import com.messenger.core.collections.PendingMessagesQueue;
import com.messenger.core.collections.PriorityChatQueue;
import com.messenger.core.collections.UsersByLoginMap;
import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CollectionsTest {

    @Test
    void messageHistoryList() {
        MessageHistoryList list = new MessageHistoryList();
        list.add("первое");
        list.add("второе");
        assertEquals(2, list.size());
        assertTrue(list.contains("первое"));
        assertTrue(list.remove("первое"));
        assertEquals(1, list.size());
    }

    @Test
    void usersByLoginMap() {
        UsersByLoginMap map = new UsersByLoginMap();
        map.put("Alice", 2L);
        assertEquals(Optional.of(2L), map.findId("alice"));
        assertTrue(map.contains("ALICE"));
        assertTrue(map.remove("alice"));
        assertFalse(map.contains("alice"));
    }

    @Test
    void onlineUsersSet() {
        OnlineUsersSet set = new OnlineUsersSet();
        set.add("bob");
        set.add("alice");
        set.add("bob");
        assertEquals(2, set.size());
        assertEquals("alice", set.sorted().iterator().next());
        set.remove("bob");
        assertFalse(set.isOnline("bob"));
    }

    @Test
    void pendingMessagesQueue() {
        PendingMessagesQueue queue = new PendingMessagesQueue();
        queue.enqueue("один");
        queue.enqueue("два");
        assertEquals("один", queue.peek());
        assertEquals("один", queue.dequeue());
        assertEquals(1, queue.size());
        assertEquals("два", queue.dequeue());
        assertTrue(queue.isEmpty());
    }

    @Test
    void priorityChatQueue() {
        PriorityChatQueue queue = new PriorityChatQueue();
        queue.add(1, 1, "низкий");
        queue.add(2, 5, "высокий");
        queue.add(3, 3, "средний");
        assertEquals(2, queue.poll().chatId());
        assertEquals(3, queue.peek().chatId());
        assertEquals(2, queue.size());
    }
}
