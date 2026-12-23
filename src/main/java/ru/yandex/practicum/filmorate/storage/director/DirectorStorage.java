package ru.yandex.practicum.filmorate.storage.director;

import ru.yandex.practicum.filmorate.model.Director;

import java.util.Collection;

public interface DirectorStorage {

    Collection<Director> getAll();

    Director getById(int id);

    Director add(Director director);

    Director update(Director director);

    int remove(int id);
}
