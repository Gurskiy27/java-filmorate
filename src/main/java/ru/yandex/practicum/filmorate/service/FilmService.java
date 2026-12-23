package ru.yandex.practicum.filmorate.service;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import ru.yandex.practicum.filmorate.exception.ValidationException;
import ru.yandex.practicum.filmorate.model.EventType;
import ru.yandex.practicum.filmorate.model.Film;
import ru.yandex.practicum.filmorate.model.Operation;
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
    private final EventService eventService;
    private final DirectorService directorService;

    public FilmService(FilmStorage filmStorage,
                       UserStorage userStorage,
                       EventService eventService,
                       DirectorService directorService) {
        this.filmStorage = filmStorage;
        this.userStorage = userStorage;
        this.eventService = eventService;
        this.directorService = directorService;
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

        log.info("Обновление фильма с ID {}", film.getId());

        return filmStorage.update(film);
    }

    public Film getFilmById(int id) {
        return filmStorage.getById(id);
    }

    public Collection<Film> getFilms() {
        return filmStorage.getAll();
    }

    public Collection<Film> getFilmsByDirector(int directorId, String sortBy) {
        directorService.getByIdDirector(directorId);

        if (sortBy == null) {
            return filmStorage.getByDirector(directorId);
        }

        if (sortBy.isBlank()) {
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

        Collection<Film> films = filmStorage.getByDirector(directorId);

        if (sortType.equals("year")) {
            return films.stream().sorted(
                    Comparator.comparingInt(
                            (Film film) -> film.getReleaseDate().getYear()
                    ).thenComparing(Film::getId)
            ).toList();
        } else {
            return films.stream().sorted(
                    Comparator.comparingInt(
                            (Film film) -> film.getLikes().size()
                    ).reversed().thenComparing(Film::getId)
            ).toList();
        }
    }

    public Film addLike(int filmId, int userId) {
        Film film = filmStorage.getById(filmId);
        userStorage.getById(userId);

        boolean alreadyLiked = film.getLikes().contains(userId);

        if (!alreadyLiked) {
            filmStorage.addLike(filmId, userId);
            eventService.addEvent(
                    userId,
                    EventType.LIKE,
                    Operation.ADD,
                    filmId
            );
        }

        return filmStorage.getById(filmId);
    }

    public Film removeLike(int filmId, int userId) {
        filmStorage.getById(filmId);
        userStorage.getById(userId);

        filmStorage.removeLike(filmId, userId);

        eventService.addEvent(userId, EventType.LIKE, Operation.REMOVE, filmId);

        return filmStorage.getById(filmId);
    }

    public List<Film> getPopularFilms(Integer count, Integer genreId, Integer year) {
        int resultCount = count == null ? 10 : count;

        if (resultCount < 1) {
            throw new ValidationException(
                    "Параметр count должен быть больше 0"
            );
        }

        return filmStorage.getAll().stream()
                .filter(film -> genreId == null || film.getGenres().stream()
                        .anyMatch(genre -> genre.getId() == genreId))
                .filter(film -> year == null || film.getReleaseDate().getYear() == year)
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

    public List<Film> getCommonFilms(int userId, int friendId) {
        userStorage.getById(userId);
        userStorage.getById(friendId);

        log.info(
                "Получение общих фильмов пользователей {} и {}",
                userId,
                friendId
        );

        return filmStorage.getCommonFilms(userId, friendId);
    }

    public void deleteFilm(int id) {
        log.info("Удаление фильма с ID {}", id);
        filmStorage.delete(id);
    }
}