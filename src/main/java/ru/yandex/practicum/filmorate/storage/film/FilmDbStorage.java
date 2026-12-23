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
import ru.yandex.practicum.filmorate.storage.genre.GenreStorage;
import ru.yandex.practicum.filmorate.storage.mpa.MpaStorage;

import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.Statement;
import java.sql.Types;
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

        Integer directorId = rs.getObject("id_director", Integer.class);

        if (directorId != null) {
            Director director = new Director();
            director.setId(directorId);
            director.setName(rs.getString("name_director"));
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
                INSERT INTO films
                    (name, description, release_date, duration, mpa_id, director_id)
                VALUES (?, ?, ?, ?, ?, ?)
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

            Integer directorId = getDirectorId(film);

            if (directorId == null) {
                ps.setNull(6, Types.INTEGER);
            } else {
                ps.setInt(6, directorId);
            }

            return ps;
        }, keyHolder);

        int id = keyHolder.getKey().intValue();
        film.setId(id);

        updateGenres(film);

        return getById(id);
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
                SET name = ?,
                    description = ?,
                    release_date = ?,
                    duration = ?,
                    mpa_id = ?,
                    director_id = ?
                WHERE id = ?
                """;

        int rowsUpdated = jdbc.update(
                sql,
                film.getName(),
                film.getDescription(),
                Date.valueOf(film.getReleaseDate()),
                film.getDuration(),
                film.getMpa().getId(),
                getDirectorId(film),
                film.getId()
        );

        if (rowsUpdated == 0) {
            throw new NotFoundException(
                    "Фильм с id " + film.getId() + " не найден"
            );
        }

        updateGenres(film);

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

        return jdbc.query(sql, this::mapFilm, id)
                .stream()
                .findFirst()
                .orElseThrow(() -> new NotFoundException(
                        "Фильм с id " + id + " не найден"
                ));
    }

    @Override
    public Collection<Film> getAll() {
        String sql = """
                SELECT f.id,
                       f.name,
                       f.description,
                       f.release_date,
                       f.duration,
                       m.id AS mpa_id,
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
            int filmId = rs.getInt("id");

            Film film = films.computeIfAbsent(filmId, id -> {
                Film newFilm = new Film();
                newFilm.setId(id);
                newFilm.setName(getString(rs, "name"));
                newFilm.setDescription(getString(rs, "description"));
                newFilm.setReleaseDate(
                        getDate(rs, "release_date").toLocalDate()
                );
                newFilm.setDuration(getInt(rs, "duration"));

                int mpaId = getInt(rs, "mpa_id");
                newFilm.setMpa(mpaStorage.findById(mpaId));

                newFilm.setGenres(new LinkedHashSet<>());
                newFilm.setLikes(new LinkedHashSet<>());
                newFilm.setDirectors(new LinkedHashSet<>());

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

            int directorId = rs.getInt("id_director");
            if (!rs.wasNull()) {
                Director director = new Director();
                director.setId(directorId);
                director.setName(rs.getString("name_director"));
                film.getDirectors().add(director);
            }
        });

        return new ArrayList<>(films.values());
    }

    @Override
    public List<Film> searchFilms(String query, String by) {
        String searchType = by == null ? "" : by.trim().toLowerCase();

        String condition;

        switch (searchType) {
            case "title" -> condition = "LOWER(f.name) LIKE LOWER(?)";
            case "director" -> condition = "LOWER(d.name) LIKE LOWER(?)";
            case "director,title", "title,director" ->
                    condition = """
                            (
                                LOWER(f.name) LIKE LOWER(?)
                                OR LOWER(d.name) LIKE LOWER(?)
                            )
                            """;
            default -> throw new IllegalArgumentException(
                    "Параметр by должен быть title, director или title,director"
            );
        }

        String sql = """
                SELECT DISTINCT f.id,
                       f.name,
                       f.description,
                       f.release_date,
                       f.duration,
                       m.id AS mpa_id,
                       d.id AS id_director,
                       d.name AS name_director,
                       (
                           SELECT COUNT(*)
                           FROM film_likes fl
                           WHERE fl.film_id = f.id
                       ) AS likes_count
                FROM films f
                JOIN mpa m ON f.mpa_id = m.id
                LEFT JOIN directors d ON f.director_id = d.id
                WHERE
                """ + condition + "\n" + """
                ORDER BY likes_count DESC, f.id
                """;

        String searchQuery = "%" + query.trim().toLowerCase() + "%";

        if ("director,title".equals(searchType)
                || "title,director".equals(searchType)) {
            return jdbc.query(sql, this::mapFilm, searchQuery, searchQuery);
        }

        return jdbc.query(sql, this::mapFilm, searchQuery);
    }

    @Override
    public List<Film> getFilmsByDirector(int directorId, String sortBy) {
        String orderBy;

        if ("year".equals(sortBy)) {
            orderBy = "f.release_date ASC, f.id";
        } else if ("likes".equals(sortBy)) {
            orderBy = "likes_count DESC, f.id";
        } else {
            throw new IllegalArgumentException(
                    "Параметр sortBy должен быть year или likes"
            );
        }

        String sql = """
                SELECT f.id,
                       f.name,
                       f.description,
                       f.release_date,
                       f.duration,
                       m.id AS mpa_id,
                       d.id AS id_director,
                       d.name AS name_director,
                       (
                           SELECT COUNT(*)
                           FROM film_likes fl
                           WHERE fl.film_id = f.id
                       ) AS likes_count
                FROM films f
                JOIN mpa m ON f.mpa_id = m.id
                LEFT JOIN directors d ON f.director_id = d.id
                WHERE f.director_id = ?
                ORDER BY
                """ + orderBy;

        return jdbc.query(sql, this::mapFilm, directorId);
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

    private Integer getDirectorId(Film film) {
        if (film.getDirectors() == null || film.getDirectors().isEmpty()) {
            return null;
        }

        return film.getDirectors().iterator().next().getId();
    }

    private void updateGenres(Film film) {
        if (film.getGenres() != null) {
            for (Genre genre : film.getGenres()) {
                genreStorage.findById(genre.getId());
            }
        }

        String deleteSql = "DELETE FROM film_genres WHERE film_id = ?";
        jdbc.update(deleteSql, film.getId());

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

    private Collection<Genre> getGenres(int filmId) {
        String sql = """
                SELECT g.id, g.name
                FROM genres g
                JOIN film_genres fg ON g.id = fg.genre_id
                WHERE fg.film_id = ?
                ORDER BY g.id
                """;

        return jdbc.query(sql, (rs, rowNum) -> {
            Genre genre = new Genre();
            genre.setId(rs.getInt("id"));
            genre.setName(rs.getString("name"));
            return genre;
        }, filmId);
    }

    private Collection<Integer> getLikes(int filmId) {
        String sql = """
                SELECT user_id
                FROM film_likes
                WHERE film_id = ?
                """;

        return jdbc.query(sql, (rs, rowNum) -> rs.getInt("user_id"), filmId);
    }

    private String getString(java.sql.ResultSet rs, String column) {
        try {
            return rs.getString(column);
        } catch (java.sql.SQLException e) {
            throw new RuntimeException(e);
        }
    }

    private Date getDate(java.sql.ResultSet rs, String column) {
        try {
            return rs.getDate(column);
        } catch (java.sql.SQLException e) {
            throw new RuntimeException(e);
        }
    }

    private int getInt(java.sql.ResultSet rs, String column) {
        try {
            return rs.getInt(column);
        } catch (java.sql.SQLException e) {
            throw new RuntimeException(e);
        }
    }

    @Override
    public void delete(int id) {
        int deleted = jdbc.update("DELETE FROM films WHERE id = ?", id);

        if (deleted == 0) {
            throw new NotFoundException(
                    "Фильм с ID = " + id + " не найден!"
            );
        }
    }
}