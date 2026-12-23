package ru.yandex.practicum.filmorate.service;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import ru.yandex.practicum.filmorate.exception.ValidationException;
import ru.yandex.practicum.filmorate.model.Review;
import ru.yandex.practicum.filmorate.storage.film.FilmStorage;
import ru.yandex.practicum.filmorate.storage.review.ReviewStorage;
import ru.yandex.practicum.filmorate.storage.user.UserStorage;

import java.util.Collection;

@Slf4j
@Service
public class ReviewService {

    private final ReviewStorage reviewStorage;
    private final UserStorage userStorage;
    private final FilmStorage filmStorage;

    public ReviewService(ReviewStorage reviewStorage, UserStorage userStorage, FilmStorage filmStorage) {
        this.reviewStorage = reviewStorage;
        this.userStorage = userStorage;
        this.filmStorage = filmStorage;
    }

    public Review addReview(Review review) {
        userStorage.getById(review.getUserId());
        filmStorage.getById(review.getFilmId());

        log.info("Добавление отзыва пользователем {} к фильму {}", review.getUserId(), review.getFilmId());
        return reviewStorage.add(review);
    }

    public Review updateReview(Review review) {
        log.info("Обновление отзыва с ID {}", review.getReviewId());
        return reviewStorage.update(review);
    }

    public Review getReviewById(int id) {
        return reviewStorage.getById(id);
    }

    public Collection<Review> getReviews(Integer filmId, Integer count) {
        int resultCount = (count == null) ? 10 : count;

        if (resultCount < 1) {
            throw new ValidationException(
                    "Count должен быть больше 0"
            );
        }
        return reviewStorage.getByFilmId(filmId, resultCount);
    }

    public void deleteReview(int id) {
        log.info("Удаление отзыва с ID {}", id);
        reviewStorage.delete(id);
    }

    public Review addLike(int reviewId, int userId) {
        reviewStorage.getById(reviewId);
        userStorage.getById(userId);
        reviewStorage.addLike(reviewId, userId, true);
        return reviewStorage.getById(reviewId);
    }

    public Review addDislike(int reviewId, int userId) {
        reviewStorage.getById(reviewId);
        userStorage.getById(userId);
        reviewStorage.addLike(reviewId, userId, false);
        return reviewStorage.getById(reviewId);
    }

    public Review removeLike(int reviewId, int userId) {
        reviewStorage.getById(reviewId);
        userStorage.getById(userId);
        reviewStorage.removeLike(reviewId, userId);
        return reviewStorage.getById(reviewId);
    }

    public Review removeDislike(int reviewId, int userId) {
        return removeLike(reviewId, userId);
    }
}
