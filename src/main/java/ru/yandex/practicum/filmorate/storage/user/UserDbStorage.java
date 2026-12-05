
package ru.yandex.practicum.filmorate.storage.user;

import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Primary;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Repository;
import ru.yandex.practicum.filmorate.exception.NotFoundException;
import ru.yandex.practicum.filmorate.model.User;

import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.Statement;
import java.util.Collection;
import java.util.HashSet;

@Repository
@Primary
@RequiredArgsConstructor
public class UserDbStorage implements UserStorage {

    private final JdbcTemplate jdbc;

    private final RowMapper<User> userMapper = (rs, rowNum) -> {
        User user = new User();

        user.setId(rs.getInt("id"));
        user.setEmail(rs.getString("email"));
        user.setLogin(rs.getString("login"));
        user.setName(rs.getString("name"));
        user.setBirthday(
                rs.getDate("birthday").toLocalDate()
        );

        user.setFriends(getFriends(user.getId()));

        return user;
    };

    @Override
    public User add(User user) {
        String sql = """
                INSERT INTO users (email, login, name, birthday)
                VALUES (?, ?, ?, ?)
                """;

        KeyHolder keyHolder = new GeneratedKeyHolder();

        jdbc.update(connection -> {
            PreparedStatement statement = connection.prepareStatement(
                    sql, Statement.RETURN_GENERATED_KEYS
            );

            statement.setString(1, user.getEmail());
            statement.setString(2, user.getLogin());
            statement.setString(3, user.getName());
            statement.setDate(
                    4, Date.valueOf(user.getBirthday())
            );

            return statement;
        }, keyHolder);

        user.setId(keyHolder.getKey().intValue());

        saveFriends(user);

        return getById(user.getId());
    }

    @Override
    public User update(User user) {
        String sql = """
                UPDATE users
                SET email = ?,
                    login = ?,
                    name = ?,
                    birthday = ?
                WHERE id = ?
                """;

        int updated = jdbc.update(
                sql,
                user.getEmail(),
                user.getLogin(),
                user.getName(),
                Date.valueOf(user.getBirthday()),
                user.getId()
        );

        if (updated == 0) {
            throw new NotFoundException(
                    "Пользователь с ID " + user.getId() + " не найден"
            );
        }

        jdbc.update(
                "DELETE FROM friends WHERE user_id = ?",
                user.getId()
        );

        saveFriends(user);

        return getById(user.getId());
    }

    @Override
    public User getById(int id) {
        String sql = "SELECT * FROM users WHERE id = ?";

        return jdbc.query(sql, userMapper, id)
                .stream()
                .findFirst()
                .orElseThrow(() -> new NotFoundException(
                        "Пользователь с ID " + id + " не найден"
                ));
    }

    @Override
    public Collection<User> getAll() {
        return jdbc.query(
                "SELECT * FROM users ORDER BY id",
                userMapper
        );
    }

    @Override
    public void delete(int id) {
        int deleted = jdbc.update(
                "DELETE FROM users WHERE id = ?",
                id
        );

        if (deleted == 0) {
            throw new NotFoundException(
                    "Пользователь с ID " + id + " не найден"
            );
        }
    }

    private HashSet<Integer> getFriends(int userId) {
        String sql = """
                SELECT friend_id
                FROM friends
                WHERE user_id = ?
                """;

        return new HashSet<>(
                jdbc.queryForList(sql, Integer.class, userId)
        );
    }

    private void saveFriends(User user) {
        if (user.getFriends() == null) {
            return;
        }

        String sql = """
                INSERT INTO friends (user_id, friend_id)
                VALUES (?, ?)
                """;

        for (Integer friendId : user.getFriends()) {
            jdbc.update(sql, user.getId(), friendId);
        }
    }
}
