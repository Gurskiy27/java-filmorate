
package ru.yandex.practicum.filmorate.storage.film;

import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Primary;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowCallbackHandler;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;
import ru.yandex.practicum.filmorate.exception.NotFoundException;
import ru.yandex.practicum.filmorate.model.Director;
import ru.yandex.practicum.filmorate.model.Film;
import ru.yandex.practicum.filmorate.model.Genre;
import ru.yandex.practicum.filmorate.model.Mpa;
import ru.yandex.practicum.filmorate.storage.director.DirectorStorage;
import ru.yandex.practicum.filmorate.storage.genre.GenreStorage;
import ru.yandex.practicum.filmorate.storage.mpa.MpaStorage;

import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Repository
@Primary
@RequiredArgsConstructor
public class FilmDbStorage implements FilmStorage {

    private final JdbcTemplate jdbc;
    private final GenreStorage genreStorage;
    private final MpaStorage mpaStorage;
    private final DirectorStorage directorStorage;

    private static final String BASE_SELECT = """
            SELECT f.id,
                   f.name,
                   f.description,
                   f.release_date,
                   f.duration,
                   m.id AS mpa_id,
                   m.name AS mpa_name,
                   d.id AS director_id,
                   d.name AS director_name
            FROM films f
            JOIN mpa m ON f.mpa_id = m.id
            LEFT JOIN film_directors fd ON fd.film_id = f.id
            LEFT JOIN directors d ON fd.director_id = d.id
            """;

    /**
     * Преобразует одну строку SQL в объект Film.
     * Жанры и лайки загружаются отдельно пакетными запросами.
     */
    private Film mapFilmRow(java.sql.ResultSet rs, int rowNum)
            throws java.sql.SQLException {

        Film film = new Film();

        film.setId(rs.getInt("id"));
        film.setName(rs.getString("name"));
        film.setDescription(rs.getString("description"));
        film.setReleaseDate(rs.getDate("release_date").toLocalDate());
        film.setDuration(rs.getInt("duration"));

        Mpa mpa = new Mpa();
        mpa.setId(rs.getInt("mpa_id"));
        mpa.setName(rs.getString("mpa_name"));
        film.setMpa(mpa);

        film.setDirectors(new LinkedHashSet<>());
        film.setGenres(new LinkedHashSet<>());
        film.setLikes(new LinkedHashSet<>());

        Integer directorId = rs.getObject("director_id", Integer.class);

        if (directorId != null) {
            Director director = new Director();
            director.setId(directorId);
            director.setName(rs.getString("director_name"));
            film.getDirectors().add(director);
        }

        return film;
    }

    /**
     * Загружает фильмы, объединяет строки одного фильма
     * и пакетно получает жанры и лайки.
     */
    private List<Film> queryFilms(String sql, Object... params) {

        List<Film> rows = jdbc.query(sql, this::mapFilmRow, params);

        Map<Integer, Film> films = new LinkedHashMap<>();

        for (Film row : rows) {
            Film film = films.computeIfAbsent(row.getId(), id -> row);

            if (film != row && row.getDirectors() != null) {
                film.getDirectors().addAll(row.getDirectors());
            }
        }

        List<Film> result = new ArrayList<>(films.values());

        enrichFilms(result);

        return result;
    }

    /**
     * Пакетно загружает жанры и лайки для списка фильмов.
     */
    private void enrichFilms(List<Film> films) {

        if (films.isEmpty()) {
            return;
        }

        Map<Integer, Film> filmsById = new LinkedHashMap<>();

        for (Film film : films) {
            filmsById.put(film.getId(), film);
        }

        String placeholders = films.stream()
                .map(film -> "?")
                .collect(Collectors.joining(", "));

        Object[] filmIds = films.stream()
                .map(Film::getId)
                .toArray();

        String genresSql = """
                SELECT fg.film_id, g.id, g.name
                FROM film_genres fg
                JOIN genres g ON fg.genre_id = g.id
                WHERE fg.film_id IN (%s)
                ORDER BY fg.film_id, g.id
                """.formatted(placeholders);

        jdbc.query(
                genresSql,
                (RowCallbackHandler) rs -> {
                    Film film = filmsById.get(rs.getInt("film_id"));

                    if (film != null) {
                        Genre genre = new Genre();
                        genre.setId(rs.getInt("id"));
                        genre.setName(rs.getString("name"));
                        film.getGenres().add(genre);
                    }
                },
                filmIds
        );

        String likesSql = """
                SELECT film_id, user_id
                FROM film_likes
                WHERE film_id IN (%s)
                ORDER BY film_id, user_id
                """.formatted(placeholders);

        jdbc.query(
                likesSql,
                (RowCallbackHandler) rs -> {
                    Film film = filmsById.get(rs.getInt("film_id"));

                    if (film != null) {
                        film.getLikes().add(rs.getInt("user_id"));
                    }
                },
                filmIds
        );
    }

    @Override
    @Transactional
    public Film add(Film film) {

        mpaStorage.findById(film.getMpa().getId());

        String sql = """
                INSERT INTO films
                    (name, description, release_date, duration, mpa_id)
                VALUES (?, ?, ?, ?, ?)
                """;

        KeyHolder keyHolder = new GeneratedKeyHolder();

        jdbc.update(connection -> {
            PreparedStatement ps = connection.prepareStatement(
                    sql,
                    Statement.RETURN_GENERATED_KEYS
            );

            ps.setString(1, film.getName());
            ps.setString(2, film.getDescription());
            ps.setDate(3, Date.valueOf(film.getReleaseDate()));
            ps.setInt(4, film.getDuration());
            ps.setInt(5, film.getMpa().getId());

            return ps;
        }, keyHolder);

        int id = keyHolder.getKey().intValue();
        film.setId(id);

        updateGenres(film);
        updateDirectors(film);

        return getById(id);
    }

    @Override
    public Collection<Film> getByDirector(int idDirector) {

        String sql = BASE_SELECT + """
                WHERE EXISTS (
                    SELECT 1
                    FROM film_directors fd2
                    WHERE fd2.film_id = f.id
                      AND fd2.director_id = ?
                )
                ORDER BY f.id, d.id
                """;

        return queryFilms(sql, idDirector);
    }

    @Override
    @Transactional
    public Film update(Film film) {

        mpaStorage.findById(film.getMpa().getId());

        String sql = """
                UPDATE films
                SET name = ?,
                    description = ?,
                    release_date = ?,
                    duration = ?,
                    mpa_id = ?
                WHERE id = ?
                """;

        int rowsUpdated = jdbc.update(
                sql,
                film.getName(),
                film.getDescription(),
                Date.valueOf(film.getReleaseDate()),
                film.getDuration(),
                film.getMpa().getId(),
                film.getId()
        );

        if (rowsUpdated == 0) {
            throw new NotFoundException(
                    "Фильм с id " + film.getId() + " не найден"
            );
        }

        updateGenres(film);
        updateDirectors(film);

        return getById(film.getId());
    }

    @Override
    public Film getById(int id) {

        String sql = BASE_SELECT + """
                WHERE f.id = ?
                ORDER BY d.id
                """;

        return queryFilms(sql, id)
                .stream()
                .findFirst()
                .orElseThrow(() -> new NotFoundException(
                        "Фильм с id " + id + " не найден"
                ));
    }

    @Override
    public Collection<Film> getAll() {

        String sql = BASE_SELECT + """
                ORDER BY f.id, d.id
                """;

        return queryFilms(sql);
    }

    @Override
    public List<Film> searchFilms(String query, String by) {

        String searchType = by == null ? "" : by.trim().toLowerCase();

        String condition;

        switch (searchType) {
            case "title" ->
                    condition = "LOWER(f.name) LIKE LOWER(?)";

            case "director" ->
                    condition = """
                            EXISTS (
                                SELECT 1
                                FROM film_directors fd2
                                JOIN directors d2 ON fd2.director_id = d2.id
                                WHERE fd2.film_id = f.id
                                  AND LOWER(d2.name) LIKE LOWER(?)
                            )
                            """;

            case "director,title", "title,director" ->
                    condition = """
                            (
                                LOWER(f.name) LIKE LOWER(?)
                                OR EXISTS (
                                    SELECT 1
                                    FROM film_directors fd2
                                    JOIN directors d2 ON fd2.director_id = d2.id
                                    WHERE fd2.film_id = f.id
                                      AND LOWER(d2.name) LIKE LOWER(?)
                                )
                            )
                            """;

            default -> throw new IllegalArgumentException(
                    "Параметр by должен быть title, director или title,director"
            );
        }

        String sql = BASE_SELECT + """
                WHERE
                """ + condition + """
                ORDER BY (
                    SELECT COUNT(*)
                    FROM film_likes fl
                    WHERE fl.film_id = f.id
                ) DESC, f.id, d.id
                """;

        String searchQuery = "%" + query.trim().toLowerCase() + "%";

        if ("director,title".equals(searchType)
                || "title,director".equals(searchType)) {
            return queryFilms(sql, searchQuery, searchQuery);
        }

        return queryFilms(sql, searchQuery);
    }

    @Override
    public List<Film> getFilmsByDirector(int directorId, String sortBy) {

        String orderBy;

        if ("year".equals(sortBy)) {
            orderBy = "f.release_date ASC, f.id, d.id";
        } else if ("likes".equals(sortBy)) {
            orderBy = """
                    (SELECT COUNT(*)
                     FROM film_likes fl
                     WHERE fl.film_id = f.id) DESC, f.id, d.id
                    """;
        } else {
            throw new IllegalArgumentException(
                    "Параметр sortBy должен быть year или likes"
            );
        }

        String sql = BASE_SELECT + """
                WHERE EXISTS (
                    SELECT 1
                    FROM film_directors fd2
                    WHERE fd2.film_id = f.id
                      AND fd2.director_id = ?
                )
                ORDER BY
                """ + orderBy;

        return queryFilms(sql, directorId);
    }

    @Override
    public List<Film> getCommonFilms(int userId, int friendId) {

        String sql = BASE_SELECT + """
                JOIN film_likes fl1 ON f.id = fl1.film_id
                JOIN film_likes fl2 ON f.id = fl2.film_id
                WHERE fl1.user_id = ?
                  AND fl2.user_id = ?
                ORDER BY (
                    SELECT COUNT(*)
                    FROM film_likes fl
                    WHERE fl.film_id = f.id
                ) DESC, f.id, d.id
                """;

        return queryFilms(sql, userId, friendId);
    }

    @Override
    public List<Film> getRecommendations(int userId) {

        String sql = BASE_SELECT + """
                JOIN film_likes recommendation_like
                    ON f.id = recommendation_like.film_id
                WHERE recommendation_like.user_id = (
                    SELECT other_like.user_id
                    FROM film_likes target_like
                    JOIN film_likes other_like
                        ON target_like.film_id = other_like.film_id
                    WHERE target_like.user_id = ?
                      AND other_like.user_id <> ?
                    GROUP BY other_like.user_id
                    ORDER BY COUNT(*) DESC, other_like.user_id
                    LIMIT 1
                )
                AND NOT EXISTS (
                    SELECT 1
                    FROM film_likes target_like
                    WHERE target_like.film_id = f.id
                      AND target_like.user_id = ?
                )
                ORDER BY f.id, d.id
                """;

        return queryFilms(sql, userId, userId, userId);
    }

    @Override
    public void addLike(int filmId, int userId) {

        String sql = """
                MERGE INTO film_likes (film_id, user_id)
                KEY (film_id, user_id)
                VALUES (?, ?)
                """;

        jdbc.update(sql, filmId, userId);
    }

    @Override
    public void removeLike(int filmId, int userId) {

        String sql = """
                DELETE FROM film_likes
                WHERE film_id = ? AND user_id = ?
                """;

        jdbc.update(sql, filmId, userId);
    }

    /**
     * Полностью обновляет связи фильма с жанрами.
     */
    private void updateGenres(Film film) {

        if (film.getGenres() != null) {
            for (Genre genre : film.getGenres()) {
                genreStorage.findById(genre.getId());
            }
        }

        jdbc.update(
                "DELETE FROM film_genres WHERE film_id = ?",
                film.getId()
        );

        if (film.getGenres() == null || film.getGenres().isEmpty()) {
            return;
        }

        String insertSql = """
                INSERT INTO film_genres (film_id, genre_id)
                VALUES (?, ?)
                """;

        for (Genre genre : film.getGenres()) {
            jdbc.update(insertSql, film.getId(), genre.getId());
        }
    }

    /**
     * Полностью обновляет связи фильма с режиссёрами.
     */
    private void updateDirectors(Film film) {

        jdbc.update(
                "DELETE FROM film_directors WHERE film_id = ?",
                film.getId()
        );

        if (film.getDirectors() == null || film.getDirectors().isEmpty()) {
            return;
        }

        String insertSql = """
                INSERT INTO film_directors (film_id, director_id)
                VALUES (?, ?)
                """;

        for (Director director : film.getDirectors()) {
            directorStorage.getById(director.getId());

            jdbc.update(
                    insertSql,
                    film.getId(),
                    director.getId()
            );
        }
    }

    @Override
    public void delete(int id) {

        int deleted = jdbc.update(
                "DELETE FROM films WHERE id = ?",
                id
        );

        if (deleted == 0) {
            throw new NotFoundException(
                    "Фильм с ID = " + id + " не найден!"
            );
        }
    }
}
