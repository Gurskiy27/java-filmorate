
package ru.yandex.practicum.filmorate.service;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import ru.yandex.practicum.filmorate.exception.ValidationException;
import ru.yandex.practicum.filmorate.model.Film;
import ru.yandex.practicum.filmorate.storage.film.FilmStorage;
import ru.yandex.practicum.filmorate.storage.user.UserStorage;

import java.util.Collection;
import java.util.Comparator;
import java.util.List;

@Slf4j
@Service
public class FilmService {

    private final FilmStorage filmStorage;
    private final UserStorage userStorage;

    public FilmService(FilmStorage filmStorage, UserStorage userStorage) {
        this.filmStorage = filmStorage;
        this.userStorage = userStorage;
    }

    public Film addFilm(Film film) {
        log.info("Добавление фильма: {}", film.getName());
        return filmStorage.add(film);
    }

    public Film updateFilm(Film film) {
        Film oldFilm = filmStorage.getById(film.getId());

        if (film.getLikes() == null || film.getLikes().isEmpty()) {
            film.setLikes(oldFilm.getLikes());
        }

        if (film.getDirectors() == null || film.getDirectors().isEmpty()) {
            film.setDirectors(oldFilm.getDirectors());
        }

        log.info("Обновление фильма с ID {}", film.getId());

        return filmStorage.update(film);
    }

    public Film getFilmById(int id) {
        return filmStorage.getById(id);
    }

    public Collection<Film> getFilms() {
        return filmStorage.getAll();
    }

    public Film addLike(int filmId, int userId) {
        filmStorage.getById(filmId);
        userStorage.getById(userId);

        filmStorage.addLike(filmId, userId);

        return filmStorage.getById(filmId);
    }

    public Film removeLike(int filmId, int userId) {
        filmStorage.getById(filmId);
        userStorage.getById(userId);

        filmStorage.removeLike(filmId, userId);

        return filmStorage.getById(filmId);
    }

    public List<Film> getPopularFilms(Integer count) {
        int resultCount = count == null ? 10 : count;

        if (resultCount < 1) {
            throw new ValidationException(
                    "Параметр count должен быть больше 0"
            );
        }

        return filmStorage.getAll().stream()
                .sorted(
                        Comparator.comparingInt(
                                (Film film) -> film.getLikes().size()
                        ).reversed().thenComparing(Film::getId)
                )
                .limit(resultCount)
                .toList();
    }

    public List<Film> searchFilms(String query, String by) {
        if (query == null || query.isBlank()) {
            throw new ValidationException(
                    "Поисковый запрос не может быть пустым"
            );
        }

        if (by == null || by.isBlank()) {
            throw new ValidationException(
                    "Параметр by не может быть пустым"
            );
        }

        String searchType = by.trim().toLowerCase();

        if (!searchType.equals("title")
                && !searchType.equals("director")
                && !searchType.equals("director,title")
                && !searchType.equals("title,director")) {
            throw new ValidationException(
                    "Параметр by должен быть title, director или title,director"
            );
        }

        return filmStorage.searchFilms(query, searchType);
    }

    public List<Film> getFilmsByDirector(int directorId, String sortBy) {
        if (sortBy == null || sortBy.isBlank()) {
            throw new ValidationException(
                    "Параметр sortBy не может быть пустым"
            );
        }

        String sortType = sortBy.trim().toLowerCase();

        if (!sortType.equals("year") && !sortType.equals("likes")) {
            throw new ValidationException(
                    "Параметр sortBy должен быть year или likes"
            );
        }

        return filmStorage.getFilmsByDirector(directorId, sortType);
    }
}
