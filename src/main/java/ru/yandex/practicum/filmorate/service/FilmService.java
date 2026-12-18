
package ru.yandex.practicum.filmorate.service;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import ru.yandex.practicum.filmorate.exception.ValidationException;
import ru.yandex.practicum.filmorate.model.Film;
import ru.yandex.practicum.filmorate.model.Genre;
import ru.yandex.practicum.filmorate.storage.film.FilmStorage;
import ru.yandex.practicum.filmorate.storage.user.UserStorage;

import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Set;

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

    public List<Film> getPopularFilms(Integer count, Integer genreId, Integer year ) {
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

    /*public List<Film> getPopularFilmsByYearGenre(Integer count, Integer genreId, Integer year) {
        return filmStorage.getAll().stream()
                .filter(film -> film.getReleaseDate().getYear() == year)
                .filter(film -> film.getGenres().stream()
                        .anyMatch()
                .sorted(
                        Comparator.comparingInt(
                                (Film film) -> film.getLikes().size()
                        ).reversed().thenComparing(Film::getId)
                )
                .limit(count)
                .toList();
    }*/
}
