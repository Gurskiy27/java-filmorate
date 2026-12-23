package ru.yandex.practicum.filmorate.storage.director;

import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Primary;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Repository;
import ru.yandex.practicum.filmorate.exception.NotFoundException;
import ru.yandex.practicum.filmorate.model.Director;

import java.sql.PreparedStatement;
import java.sql.Statement;
import java.util.Collection;
import java.util.List;

@Repository
@Primary
@RequiredArgsConstructor
public class DirectorDbStorage implements DirectorStorage {

    private final JdbcTemplate jdbc;

    private Director mapDirector(java.sql.ResultSet rs, int rowNum) throws java.sql.SQLException {
        Director director = new Director();
        director.setId(rs.getInt("id"));
        director.setName(rs.getString("name"));

        return director;
    }

    @Override
    public Director add(Director director) {
        String sql = """
                INSERT INTO directors (name)
                VALUES (?)
                """;

        KeyHolder keyHolder = new GeneratedKeyHolder();

        jdbc.update(connection -> {
            PreparedStatement statement = connection.prepareStatement(
                    sql, Statement.RETURN_GENERATED_KEYS
            );
            statement.setString(1,director.getName());
            return statement;
        }, keyHolder);

        director.setId(keyHolder.getKey().intValue());

        return director;
    }

    @Override
    public Director update(Director director) {
        String sql = """
                UPDATE directors
                SET name = ?
                WHERE id = ?
                """;

        int updated = jdbc.update(
                sql,
                director.getName(),
                director.getId()
        );

        if (updated == 0) {
            throw new NotFoundException(
                    "Режиссер с ID " + director.getId() + " не найден"
            );
        }

        return director;
    }

    @Override
    public int remove(int id) {
        String sql = """
                DELETE FROM directors
                WHERE id = ?
                """;

        return jdbc.update(sql,id);
    }

    @Override
    public Collection<Director> getAll() {
        String sql = """
                SELECT id,
                       name
                FROM directors
                """;

        return jdbc.query(sql,this::mapDirector);
    }

    @Override
    public Director getById(int id) {
        String sql = """
                SELECT id,
                       name
                FROM directors
                WHERE id = ?
                """;

        List<Director> directors = jdbc.query(sql,this::mapDirector,id);

        if (directors.isEmpty()) {
            throw new NotFoundException(
                    "Режиссер с ID " + id + " не найден"
            );
        }

        return directors.getFirst();
    }
}
