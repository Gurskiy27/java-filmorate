
package ru.yandex.practicum.filmorate.user;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.JdbcTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import ru.yandex.practicum.filmorate.model.User;
import ru.yandex.practicum.filmorate.storage.user.UserDbStorage;

import java.time.LocalDate;
import java.util.Collection;

import static org.assertj.core.api.Assertions.assertThat;

@JdbcTest
@Import(UserDbStorage.class)
class UserDbStorageTest {

    @Autowired
    private UserDbStorage userStorage;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    private User createUser(String email, String login, String name) {
        User user = new User();
        user.setEmail(email);
        user.setLogin(login);
        user.setName(name);
        user.setBirthday(LocalDate.of(1995, 5, 15));

        return userStorage.add(user);
    }

    @Test
    void shouldReturnAllUsers() {
        User firstUser = createUser(
                "first@example.com", "firstlogin", "Первый"
        );
        User secondUser = createUser(
                "second@example.com", "secondlogin", "Второй"
        );

        Collection<User> users = userStorage.getAll();

        assertThat(users)
                .extracting(User::getId)
                .contains(firstUser.getId(), secondUser.getId());
    }

    @Test
    void shouldReturnFriends() {
        User firstUser = createUser(
                "first@example.com", "firstlogin", "Первый"
        );
        User secondUser = createUser(
                "second@example.com", "secondlogin", "Второй"
        );

        jdbcTemplate.update(
                "INSERT INTO friends (user_id, friend_id) VALUES (?, ?)",
                firstUser.getId(),
                secondUser.getId()
        );

        User foundUser = userStorage.getById(firstUser.getId());

        assertThat(foundUser.getFriends())
                .contains(secondUser.getId());
    }
}
