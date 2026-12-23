package ru.yandex.practicum.filmorate.model;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class Review {

    private int reviewId;

    @NotBlank(message = "Отзыв не может быть пустым")
    @Size(max = 2000, message = "Отзыв не может быть длиннее 2000 символов")
    private String content;

    @NotNull(message = "Тип отзыва должен быть указан")
    private Boolean isPositive;

    @NotNull(message = "Пользователь должен быть указан")
    private Integer userId;

    @NotNull(message = "Фильм должен быть указан")
    private Integer filmId;

    private int useful;
}
