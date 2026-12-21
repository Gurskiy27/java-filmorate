
package ru.yandex.practicum.filmorate.service;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import ru.yandex.practicum.filmorate.exception.ValidationException;
import ru.yandex.practicum.filmorate.model.Film;
import ru.yandex.practicum.filmorate.model.User;
import ru.yandex.practicum.filmorate.storage.film.FilmStorage;
import ru.yandex.practicum.filmorate.storage.user.UserStorage;

import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

@Slf4j
@Service
public class UserService {

    private final UserStorage userStorage;
    private final FilmStorage filmStorage;

    public UserService(UserStorage userStorage, FilmStorage filmStorage) {
        this.userStorage = userStorage;
        this.filmStorage = filmStorage;
    }

    public User addUser(User user) {
        log.info("Добавление пользователя: {}", user.getLogin());

        if (user.getName() == null || user.getName().isBlank()) {
            user.setName(user.getLogin());
        }

        return userStorage.add(user);
    }

    public User updateUser(User user) {
        User oldUser = userStorage.getById(user.getId());

        if (user.getName() == null || user.getName().isBlank()) {
            user.setName(user.getLogin());
        }

        user.setFriends(oldUser.getFriends());

        log.info("Обновление пользователя с ID {}", user.getId());

        return userStorage.update(user);
    }

    public User getUserById(int id) {
        return userStorage.getById(id);
    }

    public List<User> getUsers() {
        return List.copyOf(userStorage.getAll());
    }

    public User addFriend(int userId, int friendId) {
        if (userId == friendId) {
            throw new ValidationException(
                    "Нельзя добавить самого себя в друзья"
            );
        }

        User user = userStorage.getById(userId);
        userStorage.getById(friendId);

        user.getFriends().add(friendId);

        log.info("Пользователь {} добавил в друзья {}", userId, friendId);

        return userStorage.update(user);
    }

    public User removeFriend(int userId, int friendId) {
        User user = userStorage.getById(userId);
        userStorage.getById(friendId);

        user.getFriends().remove(friendId);

        log.info("Пользователь {} удалил из друзей {}", userId, friendId);

        return userStorage.update(user);
    }

    public List<User> getFriends(int userId) {
        User user = userStorage.getById(userId);

        return List.copyOf(userStorage.getByIds(user.getFriends()));
    }

    public List<User> getCommonFriends(int userId, int otherId) {
        User user = userStorage.getById(userId);
        User other = userStorage.getById(otherId);

        Set<Integer> commonIds = user.getFriends().stream()
                .filter(other.getFriends()::contains)
                .collect(Collectors.toSet());

        return List.copyOf(userStorage.getByIds(commonIds));
    }

    public List<Film> getRecommendations(int userId) {
        userStorage.getById(userId);

        log.info("Получение рекомендаций для пользователя {}", userId);

        return filmStorage.getRecommendations(userId);
    }
}
