package ru.yandex.practicum.filmorate.storage.user;

import org.springframework.stereotype.Component;
import ru.yandex.practicum.filmorate.exception.NotFoundException;
import ru.yandex.practicum.filmorate.model.User;

import java.util.Collection;
import java.util.HashMap;
import java.util.Map;

@Component
public class InMemoryUserStorage implements UserStorage {

    private final Map<Integer, User> users = new HashMap<>();

    private int nextId = 1;

    @Override
    public User add(User user) {
        user.setId(nextId++);
        users.put(user.getId(), user);
        return user;
    }

    @Override
    public User update(User user) {
        if (!users.containsKey(user.getId())) {
            throw new NotFoundException(
                    "Пользователь с ID " + user.getId() + " не найден"
            );
        }

        users.put(user.getId(), user);
        return user;
    }

    @Override
    public User getById(int id) {
        User user = users.get(id);

        if (user == null) {
            throw new NotFoundException(
                    "Пользователь с ID " + id + " не найден"
            );
        }

        return user;
    }

    @Override
    public Collection<User> getAll() {
        return users.values();
    }

    @Override
    public void delete(int id) {
        if (users.remove(id) == null) {
            throw new NotFoundException(
                    "Пользователь с ID " + id + " не найден"
            );
        }

        // Удаляем ID пользователя из списков друзей остальных пользователей.
        for (User user : users.values()) {
            user.getFriends().remove(id);
        }
    }
}