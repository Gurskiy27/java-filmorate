
package ru.yandex.practicum.filmorate.storage.mpa;

import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import ru.yandex.practicum.filmorate.exception.NotFoundException;
import ru.yandex.practicum.filmorate.model.Mpa;

import java.util.List;

@Repository
@RequiredArgsConstructor
public class MpaDbStorage implements MpaStorage {

    private final JdbcTemplate jdbc;

    @Override
    public List<Mpa> findAll() {
        String sql = """
                SELECT id, name
                FROM mpa
                ORDER BY id
                """;

        return jdbc.query(sql, (rs, rowNum) ->
                new Mpa(
                        rs.getInt("id"),
                        rs.getString("name")
                )
        );
    }

    @Override
    public Mpa findById(int id) {
        String sql = """
                SELECT id, name
                FROM mpa
                WHERE id = ?
                """;

        return jdbc.query(sql, (rs, rowNum) ->
                                new Mpa(
                                        rs.getInt("id"),
                                        rs.getString("name")
                                ),
                        id
                )
                .stream()
                .findFirst()
                .orElseThrow(() -> new NotFoundException(
                        "Рейтинг MPA с ID " + id + " не найден"
                ));
    }
}