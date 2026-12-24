package ru.yandex.practicum.filmorate.storage.film;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.JdbcTest;
import org.springframework.context.annotation.Import;
import ru.yandex.practicum.filmorate.model.Film;
import ru.yandex.practicum.filmorate.model.Mpa;
import ru.yandex.practicum.filmorate.model.User;
import ru.yandex.practicum.filmorate.storage.director.DirectorDbStorage;
import ru.yandex.practicum.filmorate.storage.genre.GenreDbStorage;
import ru.yandex.practicum.filmorate.storage.mpa.MpaDbStorage;
import ru.yandex.practicum.filmorate.storage.user.UserDbStorage;

import java.time.LocalDate;
import java.util.Collection;

import static org.assertj.core.api.Assertions.assertThat;

@JdbcTest
@Import({
        FilmDbStorage.class,
        UserDbStorage.class,
        GenreDbStorage.class,
        MpaDbStorage.class,
        DirectorDbStorage.class
})
class FilmDbStorageTest {

    @Autowired
    private FilmDbStorage filmStorage;

    @Autowired
    private UserDbStorage userStorage;

    private Mpa getTestMpa() {
        Mpa mpa = new Mpa();
        mpa.setId(1);
        mpa.setName("G");
        return mpa;
    }

    private Film createFilm() {
        Film film = new Film();
        film.setName("Тестовый фильм");
        film.setDescription("Описание тестового фильма");
        film.setReleaseDate(LocalDate.of(2020, 1, 1));
        film.setDuration(120);
        film.setMpa(getTestMpa());
        return filmStorage.add(film);
    }

    private User createUser() {
        User user = new User();
        user.setEmail("test@example.com");
        user.setLogin("testlogin");
        user.setName("Тестовый пользователь");
        user.setBirthday(LocalDate.of(1995, 5, 15));
        return userStorage.add(user);
    }

    @Test
    void shouldReturnAllFilms() {
        Film film = createFilm();

        Collection<Film> films = filmStorage.getAll();

        assertThat(films)
                .extracting(Film::getId)
                .contains(film.getId());
    }

    @Test
    void shouldAddLike() {
        Film film = createFilm();
        User user = createUser();

        filmStorage.addLike(film.getId(), user.getId());

        Film foundFilm = filmStorage.getById(film.getId());

        assertThat(foundFilm.getLikes()).contains(user.getId());
    }

    @Test
    void shouldRemoveLike() {
        Film film = createFilm();
        User user = createUser();

        filmStorage.addLike(film.getId(), user.getId());
        filmStorage.removeLike(film.getId(), user.getId());

        Film foundFilm = filmStorage.getById(film.getId());

        assertThat(foundFilm.getLikes()).doesNotContain(user.getId());
    }
}