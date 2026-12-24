
package ru.yandex.practicum.filmorate.storage.event;

import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Primary;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;
import ru.yandex.practicum.filmorate.model.Event;
import ru.yandex.practicum.filmorate.model.EventType;
import ru.yandex.practicum.filmorate.model.Operation;

import java.util.List;

@Repository
@Primary
@RequiredArgsConstructor
public class EventDbStorage implements EventStorage {

    private final JdbcTemplate jdbc;

    private final RowMapper<Event> eventMapper = (rs, rowNum) -> {
        Event event = new Event();

        event.setEventId(rs.getInt("id"));
        event.setTimestamp(rs.getLong("timestamp"));
        event.setUserId(rs.getInt("user_id"));
        event.setEventType(EventType.valueOf(rs.getString("event_type")));
        event.setOperation(Operation.valueOf(rs.getString("operation")));
        event.setEntityId(rs.getInt("entity_id"));

        return event;
    };

    @Override
    public void add(int userId, EventType eventType,
                    Operation operation, int entityId) {
        String sql = """
                INSERT INTO events
                    (user_id, event_type, operation, entity_id, timestamp)
                VALUES (?, ?, ?, ?, ?)
                """;

        jdbc.update(
                sql,
                userId,
                eventType.name(),
                operation.name(),
                entityId,
                System.currentTimeMillis()
        );
    }

    @Override
    public List<Event> getByUserId(int userId) {
        String sql = """
                SELECT id, user_id, event_type, operation, entity_id, timestamp
                FROM events
                WHERE user_id = ?
                ORDER BY timestamp DESC, id DESC
                """;

        return jdbc.query(sql, eventMapper, userId);
    }
}
