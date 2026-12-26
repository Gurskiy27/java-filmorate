package ru.yandex.practicum.filmorate.service;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import ru.yandex.practicum.filmorate.exception.ValidationException;
import ru.yandex.practicum.filmorate.model.EventType;
import ru.yandex.practicum.filmorate.model.Operation;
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
    private final EventService eventService;

    public ReviewService(ReviewStorage reviewStorage, UserStorage userStorage, FilmStorage filmStorage,
                         EventService eventService) {
        this.reviewStorage = reviewStorage;
        this.userStorage = userStorage;
        this.filmStorage = filmStorage;
        this.eventService = eventService;
    }

    public Review addReview(Review review) {
        userStorage.getById(review.getUserId());
        filmStorage.getById(review.getFilmId());

        log.info("Добавление отзыва пользователем {} к фильму {}", review.getUserId(), review.getFilmId());
        Review created = reviewStorage.add(review);

        eventService.addEvent(created.getUserId(), EventType.REVIEW, Operation.ADD, created.getReviewId());

        return created;
    }

    public Review updateReview(Review review) {
        log.info("Обновление отзыва с ID {}", review.getReviewId());
        Review updated = reviewStorage.update(review);

        eventService.addEvent(updated.getUserId(), EventType.REVIEW, Operation.UPDATE, updated.getReviewId());

        return updated;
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
        Review review = reviewStorage.getById(id);

        log.info("Удаление отзыва с ID {}", id);
        reviewStorage.delete(id);

        eventService.addEvent(review.getUserId(), EventType.REVIEW, Operation.REMOVE, id);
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
