package ru.yandex.practicum.filmorate.service;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import ru.yandex.practicum.filmorate.exception.NotFoundException;
import ru.yandex.practicum.filmorate.model.Director;
import ru.yandex.practicum.filmorate.storage.director.DirectorStorage;

import java.util.Collection;

@Slf4j
@Service
public class DirectorService {

    private final DirectorStorage directorStorage;

    public DirectorService(DirectorStorage directorStorage) {
        this.directorStorage = directorStorage;
    }

    public Collection<Director> getDirectors() {
        return directorStorage.getAll();
    }

    public Director getByIdDirector(int id) {
        return directorStorage.getById(id);
    }

    public Director addDirector(Director director) {
        log.info("Добавление режиссера: {}", director.getName());
        return directorStorage.add(director);
    }

    public Director updateDirector(Director director) {
        Director oldDirector = getByIdDirector(director.getId());

        if (director.getName() == null || director.getName().isBlank()) {
            director.setName(oldDirector.getName());
        }

        log.info("Обновление режиссера с ID {}", director.getId());
        return directorStorage.update(director);
    }

    public void removeDirector(int id) {
        if (directorStorage.remove(id) <= 0) {
            throw new NotFoundException("Режиссер с ID " + id + " не найден");
        }
    }
}
