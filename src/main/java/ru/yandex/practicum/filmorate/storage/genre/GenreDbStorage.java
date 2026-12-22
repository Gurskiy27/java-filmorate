
package ru.yandex.practicum.filmorate.storage.genre;

import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import ru.yandex.practicum.filmorate.exception.NotFoundException;
import ru.yandex.practicum.filmorate.model.Genre;

import java.util.List;

@Repository
@RequiredArgsConstructor
public class GenreDbStorage implements GenreStorage {

    private final JdbcTemplate jdbc;

    @Override
    public List<Genre> findAll() {
        String sql = """
                SELECT id, name
                FROM genres
                ORDER BY id
                """;

        return jdbc.query(sql, (rs, rowNum) ->
                new Genre(
                        rs.getInt("id"),
                        rs.getString("name")
                )
        );
    }

    @Override
    public Genre findById(int id) {
        String sql = """
                SELECT id, name
                FROM genres
                WHERE id = ?
                """;

        return jdbc.query(sql, (rs, rowNum) ->
                                new Genre(
                                        rs.getInt("id"),
                                        rs.getString("name")
                                ),
                        id
                )
                .stream()
                .findFirst()
                .orElseThrow(() -> new NotFoundException(
                        "Жанр с ID " + id + " не найден"
                ));
    }
}
