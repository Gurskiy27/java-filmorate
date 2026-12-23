```java
package ru.yandex.practicum.filmorate.storage.film;

import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Primary;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;
import ru.yandex.practicum.filmorate.exception.NotFoundException;
import ru.yandex.practicum.filmorate.model.Director;
import ru.yandex.practicum.filmorate.model.Film;
import ru.yandex.practicum.filmorate.model.Genre;
import ru.yandex.practicum.filmorate.model.Mpa;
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

@Repository
@Primary
@RequiredArgsConstructor
public class FilmDbStorage implements FilmStorage {

    private final JdbcTemplate jdbc;
    private final GenreStorage genreStorage;
    private final MpaStorage mpaStorage;

    private Film mapFilm(java.sql.ResultSet rs, int rowNum)
            throws java.sql.SQLException {
        Film film = new Film();
        film.setId(rs.getInt("id"));
        film.setName(rs.getString("name"));
        film.setDescription(rs.getString("description"));
        film.setReleaseDate(rs.getDate("release_date").toLocalDate());
        film.setDuration(rs.getInt("duration"));

        int mpaId = rs.getInt("mpa_id");
        film.setMpa(mpaStorage.findById(mpaId));

        film.setDirectors(new LinkedHashSet<>());

        Director director = new Director();
        if (rs.getInt("id_director") > 0) {
            director.setId(rs.getInt("id_director"));
            director.setName(rs.getString("name_director));
            film.getDirectors().add(director);
        }

        film.setGenres(new LinkedHashSet<>(getGenres(film.getId())));
        film.setLikes(new LinkedHashSet<>(getLikes(film.getId())));

        return film;
    }

    @Override
    @Transactional
    public Film add(Film film) {
        mpaStorage.findById(film.getMpa().getId());

        String sql = """
                INSERT INTO films (name, description, release_date, duration, mpa_id,director_id)
                VALUES (?, ?, ?, ?, ?,?)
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
            if (film.getDirectors() == null || film.getDirectors().isEmpty()) {
                statement.setNull(6, java.sql.Types.INTEGER);
            } else {
                ArrayList<Director> director = new ArrayList<>(film.getDirectors());
                statement.setInt(6, director.getFirst().getId());
            }
            return statement;
        }, keyHolder);

        film.setId(keyHolder.getKey().intValue());

        saveGenres(film);
        saveLikes(film);

        return getById(film.getId());
    }

    @Override
    public Collection<Film> getByDirector(int idDirector) {
        String sql = """
                SELECT f.id,
                       f.name,
                       f.description,
                       f.release_date,
                       f.duration,
                       m.id AS mpa_id,
                       d.id AS id_director,
                       d.name AS name_director
                FROM films f
                JOIN mpa m ON f.mpa_id = m.id
                LEFT JOIN directors d ON f.director_id = d.id
                WHERE d.id = ?
                """;

        return jdbc.query(sql, this::mapFilm, idDirector);
    }

    @Override
    @Transactional
    public Film update(Film film) {
        mpaStorage.findById(film.getMpa().getId());

        String sql = """
                UPDATE films
                SET name = ?, description = ?, release_date = ?,
                    duration = ?, mpa_id = ?, director_id = ?
                WHERE id = ?
                """;

        Integer idDirector;

        if (film.getDirectors() == null || film.getDirectors().isEmpty()) {
            idDirector = null;
        } else {
            ArrayList<Director> directors = new ArrayList<>(film.getDirectors());
            idDirector = directors.getFirst().getId();
        }

        int updated = jdbc.update(
                sql,
                film.getName(),
                film.getDescription(),
                Date.valueOf(film.getReleaseDate()),
                film.getDuration(),
                film.getMpa().getId(),
                idDirector,
                film.getId()
        );

        if (updated == 0) {
            throw new NotFoundException(
                    "Фильм с ID " + film.getId() + " не найден"
            );
        }

        jdbc.update("DELETE FROM film_genres WHERE film_id = ?", film.getId());
        jdbc.update("DELETE FROM film_likes WHERE film_id = ?", film.getId());

        saveGenres(film);
        saveLikes(film);

        return getById(film.getId());
    }

    @Override
    public Film getById(int id) {
        String sql = """
                SELECT f.id,
                       f.name,
                       f.description,
                       f.release_date,
                       f.duration,
                       m.id AS mpa_id,
                       d.id AS id_director,
                       d.name AS name_director
                FROM films f
                JOIN mpa m ON f.mpa_id = m.id
                LEFT JOIN directors d ON f.director_id = d.id
                WHERE f.id = ?
                """;

        List<Film> films = jdbc.query(sql, this::mapFilm, id);

        if (films.isEmpty()) {
            throw new NotFoundException(
                    "Фильм с ID " + id + " не найден"
            );
        }

        return films.get(0);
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
                       fl.user_id,
                       d.id AS id_director,
                       d.name AS name_director
                FROM films f
                JOIN mpa m ON f.mpa_id = m.id
                LEFT JOIN film_genres fg ON f.id = fg.film_id
                LEFT JOIN genres g ON fg.genre_id = g.id
                LEFT JOIN film_likes fl ON f.id = fl.film_id
                LEFT JOIN directors d ON f.director_id = d.id
                ORDER BY f.id, g.id, fl.user_id
                """;

        Map<Integer, Film> films = new LinkedHashMap<>();

        jdbc.query(sql, rs -> {
            int filmId = rs.getInt("film_id");

            Film film = films.computeIfAbsent(filmId, id -> {
                Film newFilm = new Film();
                newFilm.setId(id);
                try {
                    newFilm.setName(rs.getString("name"));
                    newFilm.setDescription(rs.getString("description"));
                    newFilm.setReleaseDate(
                            rs.getDate("release_date").toLocalDate()
                    );
                    newFilm.setDuration(rs.getInt("duration"));

                    Mpa mpa = new Mpa();
                    mpa.setId(rs.getInt("mpa_id"));
                    mpa.setName(rs.getString("mpa_name));
                    newFilm.setMpa(mpa);

                    newFilm.setDirectors(new LinkedHashSet<>());

                    Director director = new Director();
                    if (rs.getInt("id_director") > 0) {
                        director.setId(rs.getInt("id_director"));
                        director.setName(rs.getString("name_director"));
                        newFilm.getDirectors().add(director);
                    }

                    newFilm.setGenres(new LinkedHashSet<>());
                    newFilm.setLikes(new LinkedHashSet<>());
                } catch (java.sql.SQLException e) {
                    throw new RuntimeException(e);
                }
                return newFilm;
            });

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
        jdbc.update(
                "INSERT INTO film_likes (film_id, user_id) VALUES (?, ?)",
                filmId,
                userId
        );
    }

    @Override
    public void removeLike(int filmId, int userId) {
        jdbc.update(
                "DELETE FROM film_likes WHERE film_id = ? AND user_id = ?",
                filmId,
                userId
        );
    }

    @Override
    public List<Film> getCommonFilms(int userId, int friendId) {
        String sql = """
                SELECT f.id,
                       f.name,
                       f.description,
                       f.release_date,
                       f.duration,
                       m.id AS mpa_id,
                       d.id AS id_director,
                       d.name AS name_director
                FROM films f
                JOIN mpa m ON f.mpa_id = m.id
                LEFT JOIN directors d ON f.director_id = d.id
                JOIN film_likes fl1 ON f.id = fl1.film_id
                JOIN film_likes fl2 ON f.id = fl2.film_id
                WHERE fl1.user_id = ?
                  AND fl2.user_id = ?
                ORDER BY (
                    SELECT COUNT(*)
                    FROM film_likes fl
                    WHERE fl.film_id = f.id
                ) DESC, f.id
                """;

        return jdbc.query(sql, this::mapFilm, userId, friendId);
    }

    @Override
    public List<Film> getRecommendations(int userId) {
        String sql = """
                SELECT f.id,
                       f.name,
                       f.description,
                       f.release_date,
                       f.duration,
                       m.id AS mpa_id,
                       d.id AS id_director,
                       d.name AS name_director
                FROM films f
                JOIN mpa m ON f.mpa_id = m.id
                LEFT JOIN directors d ON f.director_id = d.id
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
                ORDER BY f.id
                """;

        return jdbc.query(sql, this::mapFilm, userId, userId, userId);
    }

    private List<Genre> getGenres(int filmId) {
        String sql = """
                SELECT genre_id
                FROM film_genres
                WHERE film_id = ?
                """;

        List<Integer> genreIds = jdbc.query(
                sql,
                (rs, rowNum) -> rs.getInt("genre_id"),
                filmId
        );

        return genreIds.stream()
                .map(genreStorage::findById)
                .toList();
    }

    private List<Integer> getLikes(int filmId) {
        String sql = """
                SELECT user_id
                FROM film_likes
                WHERE film_id = ?
                """;

        return jdbc.query(
                sql,
                (rs, rowNum) -> rs.getInt("user_id"),
                filmId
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
                SELECT ?, id FROM genres WHERE id IN (%s)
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

    @Override
    public void delete(int id) {
        int deleted = jdbc.update("DELETE FROM films WHERE id = ?", id);

        if (deleted == 0) {
            throw new NotFoundException("Фильм с ID = " + id + " не найден!");
        }
    }
}
```