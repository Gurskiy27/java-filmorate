package ru.yandex.practicum.filmorate.validation;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.JdbcTest;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;

import ru.yandex.practicum.filmorate.model.Film;
import ru.yandex.practicum.filmorate.model.User;
import ru.yandex.practicum.filmorate.model.Mpa;
import ru.yandex.practicum.filmorate.storage.film.FilmDbStorage;
import ru.yandex.practicum.filmorate.storage.film.FilmStorage;
import ru.yandex.practicum.filmorate.storage.user.UserDbStorage;
import ru.yandex.practicum.filmorate.storage.user.UserStorage;
import ru.yandex.practicum.filmorate.storage.genre.GenreDbStorage;
import ru.yandex.practicum.filmorate.storage.mpa.MpaDbStorage;
import ru.yandex.practicum.filmorate.storage.director.DirectorDbStorage;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@JdbcTest
@AutoConfigureTestDatabase
@Import({
		FilmDbStorage.class,
		UserDbStorage.class,
		GenreDbStorage.class,
		MpaDbStorage.class,
		DirectorDbStorage.class
})
class FilmorateApplicationTests {

	@Autowired
	private FilmStorage filmStorage;

	@Autowired
	private UserStorage userStorage;

	@Autowired
	private JdbcTemplate jdbcTemplate;

	private Mpa getTestMpa() {
		Mpa mpa = new Mpa();
		mpa.setId(1);
		mpa.setName("G");
		return mpa;
	}

	@Test
	void shouldAddAndFindFilm() {
		Film film = new Film();
		film.setName("Тестовый фильм");
		film.setDescription("Описание тестового фильма");
		film.setReleaseDate(LocalDate.of(2020, 1, 1));
		film.setDuration(120);
		film.setMpa(getTestMpa());

		Film savedFilm = filmStorage.add(film);

		assertThat(savedFilm.getId()).isNotNull();

		Film foundFilm = filmStorage.getById(savedFilm.getId());

		assertThat(foundFilm.getName()).isEqualTo("Тестовый фильм");
		assertThat(foundFilm.getDescription()).isEqualTo("Описание тестового фильма");
		assertThat(foundFilm.getDuration()).isEqualTo(120);
	}

	@Test
	void shouldUpdateFilm() {
		Film film = new Film();
		film.setName("Старое название");
		film.setDescription("Старое описание");
		film.setReleaseDate(LocalDate.of(2020, 1, 1));
		film.setDuration(100);
		film.setMpa(getTestMpa());

		Film savedFilm = filmStorage.add(film);

		savedFilm.setName("Новое название");
		savedFilm.setDescription("Новое описание");

		filmStorage.update(savedFilm);

		Film updatedFilm = filmStorage.getById(savedFilm.getId());

		assertThat(updatedFilm.getName()).isEqualTo("Новое название");
		assertThat(updatedFilm.getDescription()).isEqualTo("Новое описание");
	}

	@Test
	void shouldAddAndFindUser() {
		User user = new User();
		user.setEmail("test@example.com");
		user.setLogin("testlogin");
		user.setName("Тестовый пользователь");
		user.setBirthday(LocalDate.of(1995, 5, 15));

		User savedUser = userStorage.add(user);

		assertThat(savedUser.getId()).isNotNull();

		User foundUser = userStorage.getById(savedUser.getId());

		assertThat(foundUser.getEmail()).isEqualTo("test@example.com");
		assertThat(foundUser.getLogin()).isEqualTo("testlogin");
		assertThat(foundUser.getName()).isEqualTo("Тестовый пользователь");
	}

	@Test
	void shouldUpdateUser() {
		User user = new User();
		user.setEmail("old@example.com");
		user.setLogin("oldlogin");
		user.setName("Старое имя");
		user.setBirthday(LocalDate.of(1990, 1, 1));

		User savedUser = userStorage.add(user);

		savedUser.setName("Новое имя");
		savedUser.setEmail("new@example.com");

		userStorage.update(savedUser);

		User updatedUser = userStorage.getById(savedUser.getId());

		assertThat(updatedUser.getName()).isEqualTo("Новое имя");
		assertThat(updatedUser.getEmail()).isEqualTo("new@example.com");
	}

	@Test
	void shouldDeleteUser() {
		User user = new User();
		user.setEmail("delete@example.com");
		user.setLogin("deleteuser");
		user.setName("Пользователь для удаления");
		user.setBirthday(LocalDate.of(1992, 2, 2));

		User savedUser = userStorage.add(user);

		userStorage.delete(savedUser.getId());

		assertThatThrownBy(() -> userStorage.getById(savedUser.getId()))
				.isInstanceOf(RuntimeException.class);
	}

	@Test
	void shouldFindGenresAndMpa() {
		Integer genreCount = jdbcTemplate.queryForObject(
				"SELECT COUNT(*) FROM genres",
				Integer.class
		);

		Integer mpaCount = jdbcTemplate.queryForObject(
				"SELECT COUNT(*) FROM mpa",
				Integer.class
		);

		assertThat(genreCount).isGreaterThan(0);
		assertThat(mpaCount).isGreaterThan(0);
	}
}
