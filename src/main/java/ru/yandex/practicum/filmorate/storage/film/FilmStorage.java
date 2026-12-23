
package ru.yandex.practicum.filmorate.storage.film;

import ru.yandex.practicum.filmorate.model.Film;

import java.util.Collection;
import java.util.List;

public interface FilmStorage {

    Film add(Film film);

    Film update(Film film);

    Film getById(int id);

    Collection<Film> getAll();

    Collection<Film> getByDirector(int idDirector);

    void addLike(int filmId, int userId);

    void removeLike(int filmId, int userId);

    List<Film> searchFilms(String query, String by);

    List<Film> getFilmsByDirector(int directorId, String sortBy);

    List<Film> getCommonFilms(int userId, int friendId);

    List<Film> getRecommendations(int userId);

    void delete(int id);
}
