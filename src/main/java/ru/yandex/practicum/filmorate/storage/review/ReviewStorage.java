package ru.yandex.practicum.filmorate.storage.review;

import ru.yandex.practicum.filmorate.model.Review;

import java.util.Collection;

public interface ReviewStorage {

    Review add(Review review);

    Review update(Review review);

    Review getById(int id);

    Collection<Review> getByFilmId(Integer filmId, int count);

    void delete(int id);

    void addLike(int reviewId, int userId, boolean isLike);

    void removeLike(int reviewId, int userId);
}
