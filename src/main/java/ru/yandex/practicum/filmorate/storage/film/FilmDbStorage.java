
package ru.yandex.practicum.filmorate.storage.film;

import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Primary;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Repository;
import ru.yandex.practicum.filmorate.exception.NotFoundException;
import ru.yandex.practicum.filmorate.model.Film;
import ru.yandex.practicum.filmorate.model.Genre;
import ru.yandex.practicum.filmorate.storage.genre.GenreStorage;
import ru.yandex.practicum.filmorate.storage.mpa.MpaStorage;

import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.Set;

@Repository
@Primary
@RequiredArgsConstructor
public class FilmDbStorage implements FilmStorage {

    private final JdbcTemplate jdbc;
    private final GenreStorage genreStorage;
    private final MpaStorage mpaStorage;

    // Преобразование строки таблицы в объект Film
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
                       f.mpa_id
                FROM films f
                ORDER BY f.id
                """;

        return jdbc.query(sql, this::mapFilm);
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
        if (film.getGenres() == null) {
            return;
        }

        String sql = """
                INSERT INTO film_genres (film_id, genre_id)
                VALUES (?, ?)
                """;

        for (Genre genre : film.getGenres()) {
            genreStorage.findById(genre.getId());
            jdbc.update(sql, film.getId(), genre.getId());
        }
    }

    private void saveLikes(Film film) {
        if (film.getLikes() == null) {
            return;
        }

        String sql = """
                INSERT INTO film_likes (film_id, user_id)
                VALUES (?, ?)
                """;

        for (Integer userId : film.getLikes()) {
            jdbc.update(sql, film.getId(), userId);
        }
    }
}
