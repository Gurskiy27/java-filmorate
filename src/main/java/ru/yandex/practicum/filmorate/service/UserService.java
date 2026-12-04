package ru.yandex.practicum.filmorate.service;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import ru.yandex.practicum.filmorate.exception.ValidationException;
import ru.yandex.practicum.filmorate.model.User;
import ru.yandex.practicum.filmorate.storage.user.UserStorage;

import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

@Slf4j
@Service
public class UserService {

    private final UserStorage userStorage;

    public UserService(UserStorage userStorage) {
        this.userStorage = userStorage;
    }

    public User addUser(User user) {
        log.info("Добавление пользователя: {}", user.getLogin());

        if (user.getName() == null || user.getName().isBlank()) {
            user.setName(user.getLogin());
        }

        return userStorage.add(user);
    }

    public User updateUser(User user) {
        // Проверяем существование пользователя до обновления.
        userStorage.getById(user.getId());

        log.info("Обновление пользователя с ID {}", user.getId());

        if (user.getName() == null || user.getName().isBlank()) {
            user.setName(user.getLogin());
        }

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
        User friend = userStorage.getById(friendId);

        user.getFriends().add(friendId);
        friend.getFriends().add(userId);

        log.info("Пользователи {} и {} добавлены в друзья",
                userId, friendId);

        return user;
    }

    public User removeFriend(int userId, int friendId) {
        User user = userStorage.getById(userId);
        User friend = userStorage.getById(friendId);

        user.getFriends().remove(friendId);
        friend.getFriends().remove(userId);

        log.info("Пользователи {} и {} удалены из друзей",
                userId, friendId);

        return user;
    }

    public List<User> getFriends(int userId) {
        User user = userStorage.getById(userId);

        Set<Integer> existingIds = userStorage.getAll().stream()
                .map(User::getId)
                .collect(Collectors.toSet());

        return user.getFriends().stream()
                .filter(existingIds::contains)
                .map(userStorage::getById)
                .collect(Collectors.toList());
    }

    public List<User> getCommonFriends(int userId, int otherId) {
        User user = userStorage.getById(userId);
        User other = userStorage.getById(otherId);

        Set<Integer> existingIds = userStorage.getAll().stream()
                .map(User::getId)
                .collect(Collectors.toSet());

        return user.getFriends().stream()
                .filter(other.getFriends()::contains)
                .filter(existingIds::contains)
                .map(userStorage::getById)
                .collect(Collectors.toList());
    }
}