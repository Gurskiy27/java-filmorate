
package ru.yandex.practicum.filmorate.storage.film;

import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Primary;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Repository;
import ru.yandex.practicum.filmorate.exception.NotFoundException;
import ru.yandex.practicum.filmorate.model.Film;
import ru.yandex.practicum.filmorate.model.Genre;
import ru.yandex.practicum.filmorate.model.Mpa;
import ru.yandex.practicum.filmorate.storage.genre.GenreStorage;
import ru.yandex.practicum.filmorate.storage.mpa.MpaStorage;

import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Repository
@Primary
@RequiredArgsConstructor
public class FilmDbStorage implements FilmStorage {

    private final JdbcTemplate jdbc;
    private final GenreStorage genreStorage;
    private final MpaStorage mpaStorage;

    private Film mapFilm(ResultSet rs, int rowNum) throws SQLException {
        Film film = new Film();

        film.setId(rs.getInt("film_id"));
        film.setName(rs.getString("name"));
        film.setDescription(rs.getString("description"));
        film.setReleaseDate(rs.getDate("release_date").toLocalDate());
        film.setDuration(rs.getInt("duration"));

        int mpaId = rs.getInt("mpa_id");
        film.setMpa(mpaStorage.findById(mpaId));

        film.setGenres(getGenres(film.getId()));
        film.setLikes(getLikes(film.getId()));

        return film;
    }

    @Override
    public Film add(Film film) {
        String sql = """
                INSERT INTO films
                (name, description, release_date, duration, mpa_id)
                VALUES (?, ?, ?, ?, ?)
                """;

        KeyHolder keyHolder = new GeneratedKeyHolder();

        jdbc.update(connection -> {
            PreparedStatement statement = connection.prepareStatement(
                    sql, Statement.RETURN_GENERATED_KEYS
            );

            statement.setString(1, film.getName());
            statement.setString(2, film.getDescription());
            statement.setDate(3, Date.valueOf(film.getReleaseDate()));
            statement.setInt(4, film.getDuration());
            statement.setInt(5, film.getMpa().getId());

            return statement;
        }, keyHolder);

        if (keyHolder.getKey() == null) {
            throw new RuntimeException("Не удалось получить ID фильма");
        }

        film.setId(keyHolder.getKey().intValue());

        saveGenres(film);
        saveLikes(film);

        return getById(film.getId());
    }

    @Override
    public Film update(Film film) {
        String sql = """
                UPDATE films
                SET name = ?,
                    description = ?,
                    release_date = ?,
                    duration = ?,
                    mpa_id = ?
                WHERE id = ?
                """;

        int updated = jdbc.update(
                sql,
                film.getName(),
                film.getDescription(),
                Date.valueOf(film.getReleaseDate()),
                film.getDuration(),
                film.getMpa().getId(),
                film.getId()
        );

        if (updated == 0) {
            throw new NotFoundException(
                    "Фильм с ID " + film.getId() + " не найден"
            );
        }

        jdbc.update(
                "DELETE FROM film_genres WHERE film_id = ?",
                film.getId()
        );

        jdbc.update(
                "DELETE FROM film_likes WHERE film_id = ?",
                film.getId()
        );

        saveGenres(film);
        saveLikes(film);

        return getById(film.getId());
    }

    @Override
    public Film getById(int id) {
        String sql = """
                SELECT f.id AS film_id,
                       f.name,
                       f.description,
                       f.release_date,
                       f.duration,
                       f.mpa_id
                FROM films f
                WHERE f.id = ?
                """;

        return jdbc.query(sql, this::mapFilm, id)
                .stream()
                .findFirst()
                .orElseThrow(() -> new NotFoundException(
                        "Фильм с ID " + id + " не найден"
                ));
    }

    @Override
    public Collection<Film> getAll() {
        String sql = """
                SELECT f.id AS film_id,
                       f.name,
                       f.description,
                       f.release_date,
                       f.duration,
                       m.id AS mpa_id,
                       m.name AS mpa_name,
                       g.id AS genre_id,
                       g.name AS genre_name,
                       fl.user_id
                FROM films f
                JOIN mpa m ON f.mpa_id = m.id
                LEFT JOIN film_genres fg ON f.id = fg.film_id
                LEFT JOIN genres g ON fg.genre_id = g.id
                LEFT JOIN film_likes fl ON f.id = fl.film_id
                ORDER BY f.id, g.id, fl.user_id
                """;

        Map<Integer, Film> films = new LinkedHashMap<>();

        jdbc.query(sql, (ResultSet rs) -> {
            int filmId = rs.getInt("film_id");

            Film film = films.get(filmId);

            if (film == null) {
                film = new Film();
                film.setId(filmId);
                film.setName(rs.getString("name"));
                film.setDescription(rs.getString("description"));
                film.setReleaseDate(
                        rs.getDate("release_date").toLocalDate()
                );
                film.setDuration(rs.getInt("duration"));

                Mpa mpa = new Mpa();
                mpa.setId(rs.getInt("mpa_id"));
                mpa.setName(rs.getString("mpa_name"));
                film.setMpa(mpa);

                film.setGenres(new LinkedHashSet<>());
                film.setLikes(new LinkedHashSet<>());

                films.put(filmId, film);
            }

            int genreId = rs.getInt("genre_id");
            if (!rs.wasNull()) {
                Genre genre = new Genre();
                genre.setId(genreId);
                genre.setName(rs.getString("genre_name"));
                film.getGenres().add(genre);
            }

            int userId = rs.getInt("user_id");
            if (!rs.wasNull()) {
                film.getLikes().add(userId);
            }
        });

        return new ArrayList<>(films.values());
    }

    @Override
    public void addLike(int filmId, int userId) {
        String sql = """
                INSERT INTO film_likes (film_id, user_id)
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

    private Set<Genre> getGenres(int filmId) {
        String sql = """
                SELECT genre_id
                FROM film_genres
                WHERE film_id = ?
                ORDER BY genre_id
                """;

        Set<Genre> genres = new LinkedHashSet<>();

        jdbc.query(sql, rs -> {
            genres.add(genreStorage.findById(rs.getInt("genre_id")));
        }, filmId);

        return genres;
    }

    private Set<Integer> getLikes(int filmId) {
        String sql = """
                SELECT user_id
                FROM film_likes
                WHERE film_id = ?
                """;

        return new LinkedHashSet<>(
                jdbc.queryForList(sql, Integer.class, filmId)
        );
    }

    private void saveGenres(Film film) {
        if (film.getGenres() == null || film.getGenres().isEmpty()) {
            return;
        }

        List<Integer> genreIds = film.getGenres().stream()
                .map(Genre::getId)
                .distinct()
                .toList();

        String placeholders = String.join(
                ",",
                java.util.Collections.nCopies(genreIds.size(), "?")
        );

        String sql = """
                INSERT INTO film_genres (film_id, genre_id)
                SELECT ?, id
                FROM genres
                WHERE id IN (%s)
                """.formatted(placeholders);

        Object[] params = new Object[genreIds.size() + 1];
        params[0] = film.getId();

        for (int i = 0; i < genreIds.size(); i++) {
            params[i + 1] = genreIds.get(i);
        }

        int inserted = jdbc.update(sql, params);

        if (inserted != genreIds.size()) {
            throw new NotFoundException(
                    "Один или несколько жанров не найдены"
            );
        }
    }

    private void saveLikes(Film film) {
        if (film.getLikes() == null || film.getLikes().isEmpty()) {
            return;
        }

        List<Integer> userIds = film.getLikes().stream()
                .distinct()
                .toList();

        String placeholders = String.join(
                ",",
                java.util.Collections.nCopies(userIds.size(), "(?, ?)")
        );

        String sql = """
                INSERT INTO film_likes (film_id, user_id)
                VALUES %s
                """.formatted(placeholders);

        List<Object> params = new ArrayList<>();

        for (Integer userId : userIds) {
            params.add(film.getId());
            params.add(userId);
        }

        jdbc.update(sql, params.toArray());
    }
}
