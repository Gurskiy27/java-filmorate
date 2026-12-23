package ru.yandex.practicum.filmorate.storage.review;

import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Primary;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Repository;
import ru.yandex.practicum.filmorate.exception.NotFoundException;
import ru.yandex.practicum.filmorate.model.Review;

import java.sql.PreparedStatement;
import java.sql.Statement;
import java.util.Collection;
import java.util.List;
import java.util.Objects;

@Repository
@Primary
@RequiredArgsConstructor
public class ReviewDbStorage implements ReviewStorage {

    private final JdbcTemplate jdbc;

    private final RowMapper<Review> reviewMapper = (rs, rowNum) -> {
        Review review = new Review();

        review.setReviewId(rs.getInt("id"));
        review.setContent(rs.getString("content"));
        review.setIsPositive(rs.getBoolean("is_positive"));
        review.setUserId(rs.getInt("user_id"));
        review.setFilmId(rs.getInt("film_id"));
        review.setUseful(rs.getInt("useful"));
        return review;
    };

    @Override
    public Review add(Review review) {
        String sql = """
                INSERT INTO reviews (content, is_positive, user_id, film_id, useful) VALUES (?, ?, ?, ?, 0)
                """;

        KeyHolder keyHolder = new GeneratedKeyHolder();

        jdbc.update(connection -> {
            PreparedStatement ps = connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS);
            ps.setString(1, review.getContent());
            ps.setBoolean(2, review.getIsPositive());
            ps.setInt(3, review.getUserId());
            ps.setInt(4, review.getFilmId());
            return ps;
        }, keyHolder);

        review.setReviewId(Objects.requireNonNull(keyHolder.getKey()).intValue());
        review.setUseful(0);
        return getById(review.getReviewId());
    }

    @Override
    public Review update(Review review) {
        String sql = """
                UPDATE reviews SET content = ?, is_positive = ? WHERE id = ?
                """;

        int updated = jdbc.update(sql, review.getContent(), review.getIsPositive(), review.getReviewId());

        if (updated == 0) {
            throw new NotFoundException(
                    "Отзыв с ID " + review.getReviewId() + " не найден"
            );
        }

        return getById(review.getReviewId());
    }

    @Override
    public Review getById(int id) {
        String sql = "SELECT * FROM reviews WHERE id = ?";

        return jdbc.query(sql, reviewMapper, id).stream().findFirst().orElseThrow(()
                -> new NotFoundException(
                        "Отзыв с ID " + id + " не найден"
                ));
    }

    @Override
    public Collection<Review> getByFilmId(Integer filmId, int count) {
        if (filmId == null) {
            String sql = """
                    SELECT * FROM reviews ORDER BY useful DESC, id ASC LIMIT ?
                    """;
            return jdbc.query(sql, reviewMapper, count);
        }

        String sql = """
                SELECT * FROM reviews WHERE film_id = ? ORDER BY useful DESC, id ASC LIMIT ?
                """;
        return jdbc.query(sql, reviewMapper, filmId, count);
    }

    @Override
    public void delete(int id) {
        int deleted = jdbc.update("DELETE FROM reviews WHERE id = ?", id);

        if (deleted == 0) {
            throw new NotFoundException(
                    "Отзыв с ID " + id + " не найден"
            );
        }
    }

    @Override
    public void addLike(int reviewId, int userId, boolean isLike) {
        // Проверка, есть ли уже лайк от этого пользователя
        String selectSql = """
                SELECT is_like FROM review_likes WHERE review_id = ? AND user_id = ?
                """;

        List<Boolean> existing = jdbc.query(selectSql, (rs, rowNum)
                        -> rs.getBoolean("is_like"), reviewId, userId);

        int delta;
        if (existing.isEmpty()) {
            jdbc.update("INSERT INTO review_likes (review_id, user_id, is_like) VALUES (?, ?, ?)",
                    reviewId, userId, isLike);
            delta = isLike ? 1 : -1;
        } else {
            boolean old = existing.getFirst();
            if (old == isLike) {
                return;
            }
            // Удаление старой оценки и простановка новой
            jdbc.update("UPDATE review_likes SET is_like = ? WHERE review_id = ? AND user_id = ?",
                    isLike, reviewId, userId);
            delta = isLike ? 2 : -2;
        }

        jdbc.update("UPDATE reviews SET useful = useful + ? WHERE id = ?", delta, reviewId);
    }

    @Override
    public void removeLike(int reviewId, int userId) {
        String selectSql = """
                SELECT is_like FROM review_likes WHERE review_id = ? AND user_id = ?
                """;

        List<Boolean> existing = jdbc.query(selectSql, (rs, rowNum)
                        -> rs.getBoolean("is_like"), reviewId, userId);

        if (existing.isEmpty()) {
            throw new NotFoundException(
                    "Оценка от пользователя " + userId + " для отзыва " + reviewId + " не найдена"
            );
        }

        boolean wasLike = existing.getFirst();

        jdbc.update("DELETE FROM review_likes WHERE review_id = ? AND user_id = ?", reviewId, userId);

        int delta = wasLike ? -1 : 1;

        jdbc.update("UPDATE reviews SET useful = useful + ? WHERE id = ?", delta, reviewId);
    }
}
